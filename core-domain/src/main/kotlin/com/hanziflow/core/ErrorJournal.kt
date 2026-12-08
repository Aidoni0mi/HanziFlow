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

data class ObjectiveExerciseKey(val source: ErrorJournalSource, val itemId: String)

/** Keys for exercises that still exist in the supplied content and can inform a new plan. */
fun activeObjectiveExerciseKeys(
    grammar: Collection<GrammarTopic>,
    lessons: Collection<StructuredLesson>,
): Set<ObjectiveExerciseKey> = buildSet {
    for (topic in grammar) {
        for (question in topic.questions) {
            val source = when (question.kind) {
                GrammarQuestionKind.PRACTICE -> ErrorJournalSource.GRAMMAR_PRACTICE
                GrammarQuestionKind.TEST -> ErrorJournalSource.GRAMMAR_TEST
            }
            add(ObjectiveExerciseKey(source, "${topic.serial}:${question.id}"))
        }
    }
    for (lesson in lessons) {
        for (question in lesson.questions) {
            val itemId = "${lesson.id}:${question.id}"
            val source = when (question.kind) {
                LessonQuestionKind.VOCABULARY -> ErrorJournalSource.LESSON_VOCABULARY
                LessonQuestionKind.GRAMMAR -> ErrorJournalSource.LESSON_GRAMMAR
                LessonQuestionKind.READING -> ErrorJournalSource.LESSON_READING
                LessonQuestionKind.LISTENING -> ErrorJournalSource.LESSON_LISTENING
            }
            add(ObjectiveExerciseKey(source, itemId))
            if (question.kind == LessonQuestionKind.LISTENING) {
                add(ObjectiveExerciseKey(ErrorJournalSource.LESSON_LISTENING_ASSISTED, itemId))
            }
        }
    }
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
    val exerciseKey: ObjectiveExerciseKey
        get() = ObjectiveExerciseKey(source, itemId)
    val grammarSerial: Int?
        get() = if (source.isGrammarTopic) itemId.substringBefore(':').toIntOrNull() else null
    val lessonId: String?
        get() = if (source.isGrammarTopic) null else itemId.substringBefore(':')
}
