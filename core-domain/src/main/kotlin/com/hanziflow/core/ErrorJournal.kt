package com.hanziflow.core

import java.time.LocalDate

enum class ErrorJournalSource {
    GRAMMAR_PRACTICE,
    GRAMMAR_TEST,
    LESSON_VOCABULARY,
    LESSON_GRAMMAR,
    LESSON_READING,
    LESSON_LISTENING,
    LESSON_LISTENING_ASSISTED;

    val isGrammarTopic: Boolean
        get() = this == GRAMMAR_PRACTICE || this == GRAMMAR_TEST
}

private val journalIdentifier = Regex("[A-Za-z0-9][A-Za-z0-9_.:-]{0,159}")

/** One checked mistake in a bundled objective question. Reuse the attempt ID when replaying it. */
data class ObjectiveMistake(
    val source: ErrorJournalSource,
    val itemId: String,
    val attemptId: String,
    val context: String,
    val selectedAnswer: String,
    val correctAnswer: String,
    val explanation: String,
) {
    init {
        require(journalIdentifier.matches(itemId) && journalIdentifier.matches(attemptId))
        require(context.isNotBlank() && context.length <= 2_000)
        require(selectedAnswer.isNotBlank() && selectedAnswer.length <= 600)
        require(correctAnswer.isNotBlank() && correctAnswer.length <= 600)
        require(selectedAnswer != correctAnswer)
        require(explanation.isNotBlank() && explanation.length <= 3_000)
    }
}

data class ErrorJournalEntry(
    val source: ErrorJournalSource,
    val itemId: String,
    val context: String,
    val selectedAnswer: String,
    val correctAnswer: String,
    val explanation: String,
    val firstSeen: LocalDate,
    val lastSeen: LocalDate,
    val occurrences: Long,
    val resolved: Boolean,
) {
    val grammarSerial: Int?
        get() = if (source.isGrammarTopic) itemId.substringBefore(':').toIntOrNull() else null
    val lessonId: String?
        get() = if (source.isGrammarTopic) null else itemId.substringBefore(':')
}
