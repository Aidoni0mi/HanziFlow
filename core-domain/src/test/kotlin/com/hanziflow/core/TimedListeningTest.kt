package com.hanziflow.core

import java.io.File
import kotlin.test.*

class TimedListeningTest {
    private val clock = PracticeClock(1_700_000_000_000L, 50_000, 300_000, 4)
    private val bank by lazy {
        val path = "app/src/main/assets/listening_course.tsv"
        parseListeningCourse(listOf(File(path), File("../$path")).first { it.isFile }.readText())
    }

    @Test fun sameBootUsesElapsedTimeEvenIfTheWallClockRollsBack() {
        assertEquals(210_000L, clock.remainingMs(clock.startWallMs - 300_000, 140_000, 4))
        assertEquals(1L, clock.remainingMs(clock.startWallMs, 349_999, 4))
        assertEquals(0L, clock.remainingMs(clock.startWallMs, 350_000, 4))
    }

    @Test fun rebootUsesWallTimeWithUptimeAsLowerBound() {
        assertEquals(120_000L, clock.remainingMs(clock.startWallMs + 180_000, 30_000, 5))
        assertEquals(180_000L, clock.remainingMs(clock.startWallMs + 20_000, 120_000, 5))
        assertEquals(0L, clock.remainingMs(clock.startWallMs - 1, 120_000, 5))
    }

    @Test fun unknownBootAndImpossibleSavedValuesCannotExtendTheClock() {
        val unknown = clock.copy(bootCount = -1)
        assertEquals(200_000L, unknown.remainingMs(clock.startWallMs + 10_000, 150_000, -1))
        assertEquals(0L, unknown.remainingMs(clock.startWallMs - 1, 10_000, -1))
        assertEquals(0L, clock.copy(startElapsedMs = -1).remainingMs(clock.startWallMs, 500, 4))
        assertEquals(0L, clock.remainingMs(clock.startWallMs + 1, 49_999, 4))
    }

    @Test fun localQuestionIdsAreScopedAndChangesReplaceOneChoice() {
        val test = TimedListening(clock, bank.filter { it.band == 4 })
        val first = test.current
        val question = first.questions.first()
        assertSame(test, test.choose(first.id, question.id, 0, false, 100))
        assertSame(test, test.choose(first.id, question.id, 0, true, 0))
        assertSame(test, test.choose(first.id, question.id, 12, true, 1))
        val picked = test.choose(first.id, question.id, (question.correctIndex + 1) % 4, true, 20)
        assertEquals(1, picked.score().wrong)
        val next = picked.choose(first.id, question.id, question.correctIndex, true, 1).copy(index = 1)
        assertSame(next, next.choose(first.id, question.id, 0, true, 10))
        val other = next.current.questions.first()
        val answered = next.choose(next.current.id, other.id, other.correctIndex, true, 1)
        assertEquals(2, answered.score().correct)
        assertEquals(test.total - 2, answered.score().skipped)
        assertEquals(test.total, ListeningPassageKind.entries.sumOf { answered.score(it).total })
    }

    @Test fun allLevelsRoundTripWithStableOptionOrderAndScores() {
        for (level in 1..7) {
            val test = TimedListening(clock, bank.filter { it.band == level }.reversed())
            assertEquals(test, TimedListening.restore(test.encode(), bank))
            var completed = test
            for ((i, passage) in test.passages.withIndex()) {
                completed = completed.copy(index = i)
                for (question in passage.questions) {
                    completed = completed.choose(passage.id, question.id, question.correctIndex, true, 100)
                    val restored = assertNotNull(TimedListening.restore(completed.encode(), bank))
                    assertEquals(completed, restored)
                    assertEquals(question.options.indices.toSet(), restored.optionOrder(question).toSet())
                    assertEquals(completed.optionOrder(question), restored.optionOrder(question))
                }
            }
            assertEquals(ListeningScore(test.total, test.total, 0), completed.score())
        }
    }

    @Test fun damagedOrChangedMaterialIsNeverSilentlyRegraded() {
        val test = TimedListening(clock, bank.filter { it.band == 5 })
        assertNull(TimedListening.restore(test.encode(), bank - test.current))
        assertNull(TimedListening.restore(test.encode(), bank.map { it.copy(title = "Изменено") }))
        assertNull(TimedListening.restore(test.encode() + "bad/q1=12", bank))
        assertNull(TimedListening.restore(test.copy(index = -1).encode(), bank))
        assertNull(TimedListening.restore("bad", bank))
    }

    @Test fun versionTwoRequiresBothChineseAnswerAndReading() {
        val path = "app/src/main/assets/listening_course.tsv"
        val source = listOf(File(path), File("../$path")).first { it.isFile }.readText()
        val row = source.lineSequence().first { it.startsWith("QUESTION\t") }
        assertFailsWith<IllegalArgumentException> { parseListeningCourse(source.replace(row, row.substringBeforeLast('\t'))) }
        assertFailsWith<IllegalArgumentException> { parseListeningCourse(source.replace(row, row.substringBeforeLast('\t') + "\t中文")) }
    }
}
