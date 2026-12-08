package com.hanziflow.app

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hanziflow.core.DailyPlanActivity
import com.hanziflow.core.DailyPlanInput
import com.hanziflow.core.ErrorJournalEntry
import com.hanziflow.core.ErrorJournalSource
import java.time.LocalDate

@Composable private fun StudyDataStatus(vm: HanziViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (vm.studyDataError) {
            Text("Не удалось прочитать учебный прогресс.")
            OutlinedButton(vm::retryStudyData) { Text("Повторить") }
        } else {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text("Загрузка прогресса…")
        }
    }
}

@Composable internal fun LearningJournalRoute(vm: HanziViewModel, open: (String) -> Unit) {
    if (!vm.studyDataLoaded) {
        StudyDataStatus(vm)
        return
    }
    ErrorJournalScreen(
        entries = vm.errorJournal,
        onResolve = vm::resolveObjectiveMistake,
        onOpenGrammar = { open("Грамматика/$it") },
        onOpenLesson = { open("Уроки HSK/$it") },
    )
}

@Composable internal fun LearningPlanRoute(vm: HanziViewModel, open: (String) -> Unit) {
    val syllabus = vm.curriculum
    if (!vm.studyDataLoaded) {
        StudyDataStatus(vm)
        return
    }
    if (syllabus == null) {
        CurriculumLoading(vm)
        return
    }
    val today = LocalDate.now()
    val target = vm.level
    val topics = vm.grammarContent?.topics.orEmpty()
    val eligibleTopics = remember(topics, target) { topics.filterValues { it.band <= target } }
    val lessons = remember(vm.structuredLessons, syllabus, target) {
        vm.structuredLessons.filter { it.band <= target && invalidLessonReferences(it, syllabus).isEmpty() }
    }
    val eligibleLessons = remember(lessons) { lessons.associateBy { it.id } }
    val dueCounts = remember(syllabus, topics, vm.reviews, today) {
        val dueIds = vm.reviews.filterValues { !it.due.isAfter(today) }.keys
        mapOf(
            DailyPlanActivity.WORD_REVIEW to syllabus.reviewWords.count { it.id in dueIds },
            DailyPlanActivity.HANZI_REVIEW to syllabus.hanzi.count { hanziReviewId(it.hanzi) in dueIds },
            DailyPlanActivity.GRAMMAR_REVIEW to topics.keys.count { grammarReviewId(it) in dueIds },
        )
    }
    val recent = remember(vm.errorJournal, eligibleTopics, eligibleLessons, today) {
        vm.errorJournal.filter { entry ->
            val withinWindow = !entry.resolved && entry.lastSeen in today.minusDays(13)..today
            val available = if (entry.source.isGrammarTopic) entry.grammarSerial?.let { it in eligibleTopics } == true
            else entry.lessonId?.let { it in eligibleLessons } == true
            withinWindow && available
        }.sortedWith(compareByDescending<ErrorJournalEntry> { it.lastSeen }.thenByDescending { it.occurrences })
    }
    val practiceSignals = recent.groupingBy { entry ->
        when (entry.source) {
            ErrorJournalSource.GRAMMAR_PRACTICE, ErrorJournalSource.GRAMMAR_TEST -> DailyPlanActivity.GRAMMAR_PRACTICE
            ErrorJournalSource.LESSON_VOCABULARY, ErrorJournalSource.LESSON_GRAMMAR -> DailyPlanActivity.STRUCTURED_LESSON
            ErrorJournalSource.LESSON_READING, ErrorJournalSource.LESSON_LISTENING_ASSISTED -> DailyPlanActivity.READING
            ErrorJournalSource.LESSON_LISTENING -> DailyPlanActivity.LISTENING
        }
    }.eachCount()
    val available = buildSet {
        add(DailyPlanActivity.WORD_REVIEW)
        add(DailyPlanActivity.HANZI_REVIEW)
        add(DailyPlanActivity.LISTENING)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(DailyPlanActivity.SPEAKING)
        add(DailyPlanActivity.READING)
        if (topics.isNotEmpty()) add(DailyPlanActivity.GRAMMAR_REVIEW)
        if (eligibleTopics.isNotEmpty()) add(DailyPlanActivity.GRAMMAR_PRACTICE)
        if (lessons.isNotEmpty()) add(DailyPlanActivity.STRUCTURED_LESSON)
    }
    val grammarId = recent.firstOrNull { it.source.isGrammarTopic }?.grammarSerial
    val lessonId = recent.firstOrNull { it.source == ErrorJournalSource.LESSON_GRAMMAR || it.source == ErrorJournalSource.LESSON_VOCABULARY }
        ?.lessonId ?: lessons.firstOrNull()?.id.orEmpty()
    val input = DailyPlanInput(
        minutes = vm.minutes,
        hskBand = target,
        today = today,
        examDate = runCatching { LocalDate.parse(vm.date) }.getOrNull(),
        due = dueCounts,
        recentUnresolved = practiceSignals,
        available = available,
    )
    AdaptivePlanScreen(input) { activity ->
        open(when (activity) {
            DailyPlanActivity.WORD_REVIEW -> "Повторение/Слова"
            DailyPlanActivity.HANZI_REVIEW -> "Повторение/Иероглифы"
            DailyPlanActivity.GRAMMAR_REVIEW -> "Повторение/Грамматика"
            DailyPlanActivity.GRAMMAR_PRACTICE -> "Грамматика/${grammarId?.toString() ?: "lessons"}"
            DailyPlanActivity.STRUCTURED_LESSON -> "Уроки HSK/$lessonId"
            DailyPlanActivity.LISTENING -> "Аудирование"
            DailyPlanActivity.SPEAKING -> "Речевая практика"
            DailyPlanActivity.READING -> "Чтение"
            DailyPlanActivity.WRITING -> "Уроки HSK/$lessonId"
        })
    }
}
