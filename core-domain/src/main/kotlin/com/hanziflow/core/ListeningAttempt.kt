package com.hanziflow.core

enum class ListeningFeedbackPolicy { IMMEDIATE, AFTER_PASSAGE }

/** Immutable drill state. Only an acknowledged playback or a deliberate reading aid unlocks answers. */
data class ListeningAttempt(
    val answers: Map<String, Int> = emptyMap(),
    val playbackConfirmed: Boolean = false,
    val assisted: Boolean = false,
) {
    val canAnswer: Boolean get() = playbackConfirmed || assisted

    fun confirmPlayback(): ListeningAttempt = if (playbackConfirmed) this else copy(playbackConfirmed = true)

    fun enterReadAlongFallback(policy: ListeningFeedbackPolicy): ListeningAttempt =
        if (assisted || policy != ListeningFeedbackPolicy.IMMEDIATE) this else copy(assisted = true)

    fun answer(questionId: String, choice: Int, optionCount: Int): ListeningAttempt {
        if (!canAnswer || questionId.isBlank() || questionId != questionId.trim() ||
            choice !in 0 until optionCount || questionId in answers) return this
        return copy(answers = answers + (questionId to choice))
    }

    private fun validAnswers(optionCounts: Map<String, Int>): Map<String, Int> = answers.filter { (id, choice) ->
        id.isNotBlank() && id == id.trim() && choice in 0 until (optionCounts[id] ?: 0)
    }

    fun visibleAnswers(optionCounts: Map<String, Int>, policy: ListeningFeedbackPolicy): Map<String, Int> {
        val scoped = validAnswers(optionCounts)
        return when (policy) {
            ListeningFeedbackPolicy.IMMEDIATE -> scoped
            ListeningFeedbackPolicy.AFTER_PASSAGE -> if (scoped.size == optionCounts.size) scoped else emptyMap()
        }
    }

    fun revealTranscript(optionCounts: Map<String, Int>, policy: ListeningFeedbackPolicy): Boolean =
        optionCounts.isNotEmpty() && (visibleAnswers(optionCounts, policy).isNotEmpty() ||
            assisted && policy == ListeningFeedbackPolicy.IMMEDIATE)
}
