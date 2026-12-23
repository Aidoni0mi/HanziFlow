package com.hanziflow.core

import kotlin.test.Test
import kotlin.test.assertTrue

class IsolatedToneTest {
    @Test fun sentenceFeedbackKeepsInsertionsAndOmissionsSeparate() {
        assertTrue(speechDifference("我学习汉语。","我学汉语") == ("习" to ""))
        assertTrue(speechDifference("我想去","我也想去") == ("" to "也"))
        assertTrue(speechDifference("请给我水","请给我茶") == ("水" to "茶"))
        assertTrue(speechDifference("你好","你好！") == null)
    }
    private val voice = (0..25).map { PitchFrame(it / 100.0, 120.0 + it, .95) }
    private val rise = voice.mapIndexed { i, f -> ContourPoint(f.seconds, i / 4.0) }
    private val result = PitchResult(voice, rise, .85, "")

    @Test fun selectedToneChangesAdvice() {
        assertTrue("подъём" in Pitch.isolatedFeedback(result, 2))
        assertTrue("снижение" in Pitch.isolatedFeedback(result, 4))
        assertTrue("нейтрального" in Pitch.isolatedFeedback(result, 5))
    }

    @Test fun noAssessmentAcrossSilenceOrOnWeakSignal() {
        assertTrue("мало" in Pitch.isolatedFeedback(result.copy(contour = emptyList()), 1))
        val two = voice + voice.map { it.copy(seconds = it.seconds + .6) }
        assertTrue("несколько" in Pitch.isolatedFeedback(result.copy(frames = two), 2))
    }
}
