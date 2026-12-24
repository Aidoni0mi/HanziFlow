package com.hanziflow.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DailyPlanTest {
    private val today = LocalDate.of(2026, 12, 8)

    @Test fun emptyOrUnavailableSectionsDoNotCreateTasks() {
        val plan = buildDailyPlan(DailyPlanInput(
            30, 4, today,
            due = mapOf(DailyPlanActivity.WORD_REVIEW to 10),
            recentUnresolved = mapOf(DailyPlanActivity.LISTENING to 3),
        ))
        assertTrue(plan.tasks.isEmpty())
        assertEquals(0, plan.scheduledMinutes)
        assertEquals(0L, plan.remainingDueCards)
    }

    @Test fun dueCountsNeverPromiseExtraCards() {
        val queues = mapOf(DailyPlanActivity.WORD_REVIEW to 3, DailyPlanActivity.HANZI_REVIEW to 2, DailyPlanActivity.GRAMMAR_REVIEW to 1)
        val plan = buildDailyPlan(DailyPlanInput(15, 4, today, due = queues, available = queues.keys))
        assertEquals(3, plan.scheduledMinutes)
        assertEquals(queues, plan.tasks.associate { it.activity to it.suggestedCards })
        assertTrue(plan.tasks.all { it.suggestedCards <= it.dueCards })
        assertEquals(0L, plan.remainingDueCards)
    }

    @Test fun largeBacklogPreservesPracticeTimeAndBalancesQueues() {
        val queues = mapOf(DailyPlanActivity.WORD_REVIEW to 300, DailyPlanActivity.HANZI_REVIEW to 50, DailyPlanActivity.GRAMMAR_REVIEW to 30)
        val plan = buildDailyPlan(DailyPlanInput(15, 4, today, due = queues, available = queues.keys + DailyPlanActivity.LISTENING))
        assertEquals(15, plan.scheduledMinutes)
        assertEquals(queues.keys, plan.tasks.filter { it.dueCards > 0 }.map { it.activity }.toSet())
        assertTrue(plan.tasks.single { it.activity == DailyPlanActivity.LISTENING }.minutes >= 5)
        assertEquals(380L - plan.tasks.sumOf { it.suggestedCards }, plan.remainingDueCards)
        assertTrue(plan.remainingDueCards > 0)
    }

    @Test fun recentObservedErrorsChangePriorityAndAllocation() {
        val activities = setOf(DailyPlanActivity.LISTENING, DailyPlanActivity.READING, DailyPlanActivity.GRAMMAR_PRACTICE)
        val input = DailyPlanInput(15, 4, today, available = activities)
        val baseline = buildDailyPlan(input)
        assertEquals(DailyPlanActivity.LISTENING, baseline.tasks.first().activity)
        val adapted = buildDailyPlan(input.copy(recentUnresolved = mapOf(
            DailyPlanActivity.GRAMMAR_PRACTICE to 4,
            DailyPlanActivity.READING to -2,
            DailyPlanActivity.WRITING to 12,
        )))
        assertEquals(DailyPlanActivity.GRAMMAR_PRACTICE, adapted.tasks.first().activity)
        assertEquals(4, adapted.tasks.first().recentUnresolvedErrors)
        assertTrue(adapted.tasks.first().minutes >= adapted.tasks.last().minutes)
        assertFalse(adapted.tasks.any { it.activity == DailyPlanActivity.WRITING })
    }

    @Test fun nearExamBreaksTiesButPastDatesDoNot() {
        val activities = setOf(DailyPlanActivity.LISTENING, DailyPlanActivity.STRUCTURED_LESSON, DailyPlanActivity.GRAMMAR_PRACTICE)
        val input = DailyPlanInput(15, 4, today, available = activities)
        val tomorrow = buildDailyPlan(input.copy(examDate = today.plusDays(1)))
        assertEquals(1L, tomorrow.daysUntilExam)
        assertEquals(DailyPlanActivity.LISTENING, tomorrow.tasks.first().activity)
        val expired = buildDailyPlan(input.copy(examDate = today.minusDays(1)))
        assertNull(expired.daysUntilExam)
        assertEquals(DailyPlanActivity.STRUCTURED_LESSON, expired.tasks.first().activity)
        val targeted = buildDailyPlan(input.copy(examDate = today, recentUnresolved = mapOf(DailyPlanActivity.GRAMMAR_PRACTICE to 2)))
        assertEquals(0L, targeted.daysUntilExam)
        assertEquals(DailyPlanActivity.GRAMMAR_PRACTICE, targeted.tasks.first().activity)
    }

    @Test fun levelAndAvailableTimeChangePracticeWithoutExceedingBudget() {
        val activities = setOf(DailyPlanActivity.GRAMMAR_PRACTICE, DailyPlanActivity.SPEAKING, DailyPlanActivity.READING)
        assertEquals(DailyPlanActivity.SPEAKING, buildDailyPlan(DailyPlanInput(15, 1, today, available = activities)).tasks.first().activity)
        assertEquals(DailyPlanActivity.READING, buildDailyPlan(DailyPlanInput(15, 7, today, available = activities)).tasks.first().activity)
        val huge = buildDailyPlan(DailyPlanInput(180, 99, today, available = setOf(DailyPlanActivity.SPEAKING)))
        assertEquals(7, huge.hskBand)
        assertEquals(120, huge.budgetMinutes)
        assertEquals(20, huge.scheduledMinutes)
        val queues = mapOf(DailyPlanActivity.WORD_REVIEW to Int.MAX_VALUE, DailyPlanActivity.HANZI_REVIEW to Int.MAX_VALUE)
        for (budget in listOf(15, 30, 60, 90, 120)) {
            val input = DailyPlanInput(budget, 4, today, due = queues,
                available = setOf(DailyPlanActivity.WORD_REVIEW, DailyPlanActivity.HANZI_REVIEW) + activities)
            val plan = buildDailyPlan(input)
            assertTrue(plan.scheduledMinutes in 1..budget)
            assertTrue(plan.remainingDueCards > Int.MAX_VALUE)
            assertEquals(plan, buildDailyPlan(input))
        }
    }
}
