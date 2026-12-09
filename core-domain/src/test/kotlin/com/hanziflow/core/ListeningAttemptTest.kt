package com.hanziflow.core

import org.junit.Assert.*
import org.junit.Test

class ListeningAttemptTest {
    private val counts = mapOf("q1" to 4, "q2" to 4)
    private val immediate = ListeningFeedbackPolicy.IMMEDIATE
    private val deferred = ListeningFeedbackPolicy.AFTER_PASSAGE

    @Test fun unreplayedQuestionIsLockedAndDoesNotRevealTheTranscript() {
        val start = ListeningAttempt()
        assertSame(start, start.answer("q1", 1, 4))
        assertFalse(start.revealTranscript(counts, immediate))
        assertFalse(start.revealTranscript(counts, deferred))
        assertEquals(mapOf("q1" to 1), start.confirmPlayback().answer("q1", 1, 4).answers)
    }

    @Test fun invalidAndDuplicateChoicesDoNotChangeState() {
        val start = ListeningAttempt().confirmPlayback()
        assertSame(start, start.answer(" ", 0, 4))
        assertSame(start, start.answer("q1 ", 0, 4))
        assertSame(start, start.answer("q1", -1, 4))
        assertSame(start, start.answer("q1", 4, 4))
        val answered = start.answer("q1", 2, 4)
        assertSame(answered, answered.answer("q1", 3, 4))
        assertTrue(start.answers.isEmpty())
    }

    @Test fun readingHelpIsDeliberateAndUnavailableInDeferredMode() {
        val start = ListeningAttempt()
        assertSame(start, start.enterReadAlongFallback(deferred))
        val assisted = start.enterReadAlongFallback(immediate)
        assertTrue(assisted.revealTranscript(counts, immediate))
        assertFalse(assisted.revealTranscript(counts, deferred))
        assertTrue(assisted.visibleAnswers(counts, immediate).isEmpty())
        assertEquals(2, assisted.answer("q1", 2, 4).answers.getValue("q1"))
    }

    @Test fun deferredModeWithholdsAnswerKeyAndTranscriptUntilPassageCompletion() {
        val part = ListeningAttempt().confirmPlayback().answer("q1", 1, 4)
        assertEquals(mapOf("q1" to 1), part.visibleAnswers(counts, immediate))
        assertTrue(part.revealTranscript(counts, immediate))
        assertTrue(part.visibleAnswers(counts, deferred).isEmpty())
        assertFalse(part.revealTranscript(counts, deferred))
        val done = part.answer("q2", 3, 4)
        assertEquals(mapOf("q1" to 1, "q2" to 3), done.visibleAnswers(counts, deferred))
        assertTrue(done.revealTranscript(counts, deferred))
    }

    @Test fun obsoleteIdsAndCorruptedRestoredChoicesCannotUnlockDeferredReview() {
        val restored = ListeningAttempt(mapOf("q1" to 1, "q2" to -1, "retired" to 2))
        assertEquals(mapOf("q1" to 1), restored.visibleAnswers(counts, immediate))
        assertTrue(restored.visibleAnswers(counts, deferred).isEmpty())
        assertFalse(restored.revealTranscript(counts, deferred))
        assertFalse(ListeningAttempt(assisted = true).revealTranscript(emptyMap(), immediate))
    }
}
