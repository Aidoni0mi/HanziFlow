package com.hanziflow.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class DailyPlanActivity {
    WORD_REVIEW, HANZI_REVIEW, GRAMMAR_REVIEW,
    GRAMMAR_PRACTICE, STRUCTURED_LESSON, LISTENING, SPEAKING, READING, WRITING,
}

data class DailyPlanInput(
    val minutes: Int,
    val hskBand: Int,
    val today: LocalDate,
    val examDate: LocalDate? = null,
    /** Number of due cards, including overdue cards, in each available review queue. */
    val due: Map<DailyPlanActivity, Int> = emptyMap(),
    /** Count of recently observed unresolved errors, grouped by a usable corrective activity. */
    val recentUnresolved: Map<DailyPlanActivity, Int> = emptyMap(),
    val available: Set<DailyPlanActivity> = emptySet(),
)

data class DailyPlanTask(
    val activity: DailyPlanActivity,
    val minutes: Int,
    val dueCards: Int = 0,
    val suggestedCards: Int = 0,
    val recentUnresolvedErrors: Int = 0,
)

data class DailyPlan(
    val budgetMinutes: Int,
    val hskBand: Int,
    /** Zero means the exam is today. A past or absent date does not affect the plan. */
    val daysUntilExam: Long?,
    val tasks: List<DailyPlanTask>,
    val remainingDueCards: Long,
) {
    val scheduledMinutes: Int get() = tasks.sumOf { it.minutes }
}

private data class ReviewRate(val activity: DailyPlanActivity, val cardsPerMinute: Int)

// Deliberately rough planning rates. These are time estimates, not learner measurements.
private val reviewRates = listOf(
    ReviewRate(DailyPlanActivity.WORD_REVIEW, 4),
    ReviewRate(DailyPlanActivity.HANZI_REVIEW, 3),
    ReviewRate(DailyPlanActivity.GRAMMAR_REVIEW, 2),
)

private data class PracticeLimit(val activity: DailyPlanActivity, val maxMinutes: Int)

private val practiceLimits = listOf(
    PracticeLimit(DailyPlanActivity.STRUCTURED_LESSON, 30),
    PracticeLimit(DailyPlanActivity.GRAMMAR_PRACTICE, 25),
    PracticeLimit(DailyPlanActivity.LISTENING, 25),
    PracticeLimit(DailyPlanActivity.READING, 25),
    PracticeLimit(DailyPlanActivity.SPEAKING, 20),
    PracticeLimit(DailyPlanActivity.WRITING, 25),
)

private const val MIN_PRACTICE_MINUTES = 5

/** Build an explainable offline recommendation from available activities and observed evidence. */
fun buildDailyPlan(input: DailyPlanInput): DailyPlan {
    val budget = input.minutes.coerceIn(15, 120)
    val level = input.hskBand.coerceIn(1, 7)
    val examDays = input.examDate?.let { ChronoUnit.DAYS.between(input.today, it) }?.takeIf { it >= 0 }
    val nearExam = examDays != null && examDays <= 14
    val activeReview = reviewRates.filter { it.activity in input.available && input.due.getOrDefault(it.activity, 0) > 0 }
    val availablePractice = practiceLimits.filter { it.activity in input.available }
    // Preserve practice time when any practice is available, even with a large review queue.
    val maxReviewMinutes = if (availablePractice.isEmpty()) budget else minOf(budget * 3 / 5, budget - MIN_PRACTICE_MINUTES)
    val reviewMinutes = allocateReviewMinutes(activeReview, input.due, maxReviewMinutes)
    val reviewTasks = activeReview.mapNotNull { rate ->
        val minutes = reviewMinutes[rate.activity] ?: return@mapNotNull null
        val due = input.due.getValue(rate.activity)
        DailyPlanTask(rate.activity, minutes, dueCards = due, suggestedCards = minOf(due, rate.cardsPerMinute * minutes))
    }

    val practiceBudget = budget - reviewTasks.sumOf { it.minutes }
    val rankedPractice = availablePractice.sortedWith(
        compareByDescending<PracticeLimit> { input.recentUnresolved.getOrDefault(it.activity, 0).coerceAtLeast(0) }
            .thenByDescending { practicePriority(it.activity, level, nearExam) },
    )
    val practiceTasks = allocatePractice(rankedPractice, input.recentUnresolved, practiceBudget)
    val dueTotal = activeReview.sumOf { input.due.getValue(it.activity).toLong() }
    val remainingDue = dueTotal - reviewTasks.sumOf { it.suggestedCards }.toLong()
    return DailyPlan(budget, level, examDays, reviewTasks + practiceTasks, remainingDue)
}

private fun allocateReviewMinutes(
    queues: List<ReviewRate>,
    due: Map<DailyPlanActivity, Int>,
    minutes: Int,
): Map<DailyPlanActivity, Int> {
    val allocated = mutableMapOf<DailyPlanActivity, Int>()
    fun remainingMinutes(rate: ReviewRate): Long {
        val cards = due.getValue(rate.activity).toLong() - allocated.getOrDefault(rate.activity, 0) * rate.cardsPerMinute
        return (cards.coerceAtLeast(0) + rate.cardsPerMinute - 1) / rate.cardsPerMinute
    }
    // Give every due queue an initial slot, then tackle the longest projected queue first.
    for (rate in queues.take(minutes)) allocated[rate.activity] = 1
    repeat(minutes - allocated.size) {
        val next = queues.maxByOrNull(::remainingMinutes)?.takeIf { remainingMinutes(it) > 0 } ?: return allocated
        allocated[next.activity] = allocated.getOrDefault(next.activity, 0) + 1
    }
    return allocated
}

private fun practicePriority(activity: DailyPlanActivity, hskBand: Int, nearExam: Boolean): Int = when (activity) {
    DailyPlanActivity.STRUCTURED_LESSON -> if (nearExam) 5 else 9
    DailyPlanActivity.GRAMMAR_PRACTICE -> if (nearExam) 8 else 5
    DailyPlanActivity.LISTENING -> if (nearExam) 9 else 7
    DailyPlanActivity.READING -> if (nearExam || hskBand >= 3) 7 else 4
    DailyPlanActivity.SPEAKING -> if (hskBand <= 2) 6 else 4
    DailyPlanActivity.WRITING -> 3
    else -> 0
}

private fun allocatePractice(
    ranked: List<PracticeLimit>,
    errors: Map<DailyPlanActivity, Int>,
    minutes: Int,
): List<DailyPlanTask> {
    val taskLimit = when {
        minutes >= 55 -> 4
        minutes >= 25 -> 3
        else -> 2
    }
    val chosen = ranked.take(minOf(taskLimit, minutes / MIN_PRACTICE_MINUTES))
    val allocations = MutableList(chosen.size) { MIN_PRACTICE_MINUTES }
    var remaining = minutes - allocations.sum()
    while (remaining > 0) {
        var added = false
        for ((i, task) in chosen.withIndex()) {
            if (allocations[i] >= task.maxMinutes) continue
            // Reinforce the highest priority evidence without using all time on a single task.
            val weight = if (i == 0) 2 else 1
            val chunk = minOf(remaining, weight, task.maxMinutes - allocations[i])
            allocations[i] += chunk
            remaining -= chunk
            added = true
            if (remaining == 0) break
        }
        if (!added) break
    }
    return chosen.mapIndexed { i, task ->
        DailyPlanTask(task.activity, allocations[i], recentUnresolvedErrors = errors.getOrDefault(task.activity, 0).coerceAtLeast(0))
    }
}
