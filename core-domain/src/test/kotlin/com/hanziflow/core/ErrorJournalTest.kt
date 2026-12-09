package com.hanziflow.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ErrorJournalTest {
    private val mistake = ObjectiveMistake(
        ErrorJournalSource.GRAMMAR_TEST, "299:t2", "attempt-3",
        "Выберите подходящую конструкцию", "B. 没有", "A. 不", "Здесь требуется 不.",
    )

    @Test
    fun `only distinct valid objective options and stable identifiers are accepted`() {
        assertFailsWith<IllegalArgumentException> { mistake.copy(itemId = "with spaces") }
        assertFailsWith<IllegalArgumentException> { mistake.copy(attemptId = "../other") }
        assertFailsWith<IllegalArgumentException> { mistake.copy(attemptId = "x".repeat(161)) }
        assertFailsWith<IllegalArgumentException> { mistake.copy(selectedAnswer = mistake.correctAnswer) }
        assertFailsWith<IllegalArgumentException> { mistake.copy(explanation = " ") }
        assertFailsWith<IllegalArgumentException> { mistake.copy(context = "x".repeat(2_001)) }
    }

    @Test
    fun `question links retain grammar serials and lesson ids`() {
        val grammar = originalEntry()
        assertEquals(299, grammar.grammarSerial)
        assertNull(grammar.lessonId)
        val listening = grammar.copy(source = ErrorJournalSource.LESSON_LISTENING_ASSISTED, itemId = "hsk4_time_01:q_listen_1")
        assertEquals("hsk4_time_01", listening.lessonId)
        assertNull(listening.grammarSerial)
        assertNotEquals(ErrorJournalSource.LESSON_LISTENING, listening.source)
    }

    @Test
    fun `retired question and changed source cannot bias a new plan`() {
        val entry = originalEntry()
        val question = GrammarQuestion("t2", GrammarQuestionKind.TEST, prompt, listOf("不", "没有"), 0, "Здесь требуется 不.")
        val topic = grammarTopic(question)
        assertTrue(entry.exerciseKey in activeObjectiveExerciseKeys(listOf(topic), emptyList()))

        val revised = topic.copy(questions = listOf(question.copy(id = "t3")))
        assertFalse(entry.exerciseKey in activeObjectiveExerciseKeys(listOf(revised), emptyList()))

        val repurposed = topic.copy(questions = listOf(question.copy(kind = GrammarQuestionKind.PRACTICE)))
        val active = activeObjectiveExerciseKeys(listOf(repurposed), emptyList())
        assertFalse(entry.exerciseKey in active)
        assertEquals(setOf(ObjectiveExerciseKey(ErrorJournalSource.GRAMMAR_PRACTICE, "299:t2")), active)
        assertEquals("299:t2", entry.itemId)
    }

    @Test
    fun `listening modes remain separate and both disappear when question changes kind`() {
        val listening = LessonQuestion("q1", LessonQuestionKind.LISTENING, "audio", prompt, listOf("不", "没有"), 0, "Здесь требуется 不.")
        val lesson = StructuredLesson(
            id = "hsk4_time_01", band = 4, title = prompt, minutes = 15,
            goal = "Цель", prerequisites = "Требования", warmup = prompt,
            vocabulary = emptyList(), grammar = emptyList(), passages = emptyList(),
            questions = listOf(listening), tasks = emptyList(),
        )
        val assisted = originalEntry().copy(source = ErrorJournalSource.LESSON_LISTENING_ASSISTED, itemId = "hsk4_time_01:q1").exerciseKey
        val unassisted = assisted.copy(source = ErrorJournalSource.LESSON_LISTENING)
        assertNotEquals(assisted, unassisted)
        assertEquals(setOf(assisted, unassisted), activeObjectiveExerciseKeys(emptyList(), listOf(lesson)))

        val repurposed = lesson.copy(questions = listOf(listening.copy(kind = LessonQuestionKind.READING)))
        assertEquals(
            setOf(assisted.copy(source = ErrorJournalSource.LESSON_READING)),
            activeObjectiveExerciseKeys(emptyList(), listOf(repurposed)),
        )
    }

    private val prompt = LessonTriple("不", "bù", "Нет")

    private fun originalEntry(): ErrorJournalEntry {
        val day = LocalDate.of(2026, 12, 8)
        return ErrorJournalEntry(
            mistake.source, mistake.itemId, mistake.context, mistake.selectedAnswer,
            mistake.correctAnswer, mistake.explanation, day, day, 1L, resolved = false,
        )
    }

    private fun grammarTopic(question: GrammarQuestion) = GrammarTopic(
        serial = 299, band = 4, chineseTitle = "不", pinyin = "bù", russianTitle = "Отрицание",
        explanation = "Пояснение", rule = "Правило", formula = "Формула", components = "Компоненты",
        usage = "Употребление", limitations = "Ограничения", contrast = "Сравнение", commonErrors = "Ошибки",
        sources = "Тест", reviewStatus = GrammarReviewStatus.DRAFT, relatedSerials = emptyList(),
        examples = emptyList(), questions = listOf(question),
    )
}
