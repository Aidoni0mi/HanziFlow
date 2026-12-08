package com.hanziflow.core

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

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
        val day = LocalDate.of(2026, 12, 8)
        val grammar = ErrorJournalEntry(
            mistake.source, mistake.itemId, mistake.context, mistake.selectedAnswer,
            mistake.correctAnswer, mistake.explanation, day, day, 1L, resolved = false,
        )
        assertEquals(299, grammar.grammarSerial)
        assertNull(grammar.lessonId)
        val listening = grammar.copy(source = ErrorJournalSource.LESSON_LISTENING_ASSISTED, itemId = "hsk4_time_01:q_listen_1")
        assertEquals("hsk4_time_01", listening.lessonId)
        assertNull(listening.grammarSerial)
        assertNotEquals(ErrorJournalSource.LESSON_LISTENING, listening.source)
    }
}
