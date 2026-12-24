package com.hanziflow.core

data class LessonTriple(val hanzi: String, val pinyin: String, val russian: String)

data class LessonVocabulary(
    val serial: Int,
    val expression: LessonTriple,
    val english: String,
    val context: String,
    val components: String,
    val example: LessonTriple,
)

data class LessonGrammar(
    val serial: Int,
    val pattern: LessonTriple,
    val formula: String,
    val explanation: String,
    val contrast: String,
    val mistake: String,
    val examples: List<LessonTriple>,
)

enum class LessonPassageKind { DIALOGUE, MONOLOGUE }

data class LessonLine(val speaker: String, val text: LessonTriple)

data class LessonPassage(
    val id: String,
    val kind: LessonPassageKind,
    val title: String,
    val lines: List<LessonLine>,
)

enum class LessonQuestionKind { VOCABULARY, GRAMMAR, READING, LISTENING }

data class LessonQuestion(
    val id: String,
    val kind: LessonQuestionKind,
    val passageId: String?,
    val prompt: LessonTriple,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val reviewSerial: Int? = null,
)

enum class LessonTaskKind { SPEAKING, WRITING }

data class LessonTask(
    val kind: LessonTaskKind,
    val prompt: LessonTriple,
    val criteria: String,
    val sample: LessonTriple,
)

data class StructuredLesson(
    val id: String,
    val band: Int,
    val title: LessonTriple,
    val minutes: Int,
    val goal: String,
    val prerequisites: String,
    val warmup: LessonTriple,
    val vocabulary: List<LessonVocabulary>,
    val grammar: List<LessonGrammar>,
    val passages: List<LessonPassage>,
    val questions: List<LessonQuestion>,
    val tasks: List<LessonTask>,
)

data class LessonProgress(
    val answers: Map<String, Int> = emptyMap(),
    val speakingDone: Boolean = false,
    val writingDone: Boolean = false,
    val assistedListeningPassageIds: Set<String> = emptySet(),
)

/** Questions belonging to a passage whose transcript was opened are all treated as assisted. */
data class LessonListeningScore(
    val total: Int,
    val answeredWithoutText: Int,
    val correctWithoutText: Int,
    val answeredWithText: Int,
    val correctWithText: Int,
)

fun lessonListeningScore(lesson: StructuredLesson, progress: LessonProgress): LessonListeningScore {
    val listening = lesson.questions.filter { it.kind == LessonQuestionKind.LISTENING }
    val answered = listening.filter { question ->
        progress.answers[question.id]?.let { it in question.options.indices } == true
    }
    val (assisted, unassisted) = answered.partition { question ->
        question.passageId?.let { it in progress.assistedListeningPassageIds } == true
    }
    return LessonListeningScore(
        listening.size,
        unassisted.size,
        unassisted.count { progress.answers[it.id] == it.correctIndex },
        assisted.size,
        assisted.count { progress.answers[it.id] == it.correctIndex },
    )
}

/** Correct objective answers / all objective questions, including unanswered ones. */
fun lessonScore(lesson: StructuredLesson, progress: LessonProgress): Pair<Int, Int> =
    lesson.questions.count { question ->
        val answer = progress.answers[question.id]
        answer != null && answer in question.options.indices && answer == question.correctIndex
    } to lesson.questions.size

/** Completion means every question was answered and both productive tasks self-checked, not mastery. */
fun lessonComplete(lesson: StructuredLesson, progress: LessonProgress): Boolean =
    progress.speakingDone && progress.writingDone && lesson.questions.all { question ->
        val answer = progress.answers[question.id]
        answer != null && answer in question.options.indices
    }

private val structuredLessonIdPattern = Regex("[a-z0-9][a-z0-9_-]*")
private val structuredLessonPositiveInteger = Regex("[1-9][0-9]*")

private class StructuredLessonRow(val number: Int, val fields: List<String>) {
    fun fail(message: String): Nothing = throw IllegalArgumentException("Structured lessons row $number: $message")

    fun size(expected: Int) {
        if (fields.size != expected) fail("expected $expected columns, found ${fields.size}")
    }

    fun text(index: Int): String = fields[index].also {
        if (it.isBlank() || it != it.trim() || it == "-") fail("invalid text in column ${index + 1}")
    }

    fun id(index: Int): String = text(index).also {
        if (!structuredLessonIdPattern.matches(it)) fail("invalid ID in column ${index + 1}")
    }

    fun positiveInt(index: Int): Int {
        val value = text(index)
        return value.toIntOrNull()?.takeIf { structuredLessonPositiveInteger.matches(value) }
            ?: fail("invalid positive integer in column ${index + 1}")
    }

    inline fun <reified E : Enum<E>> enum(index: Int): E =
        enumValues<E>().firstOrNull { it.name == text(index) }
            ?: fail("invalid ${E::class.simpleName} in column ${index + 1}")

    fun triple(start: Int): LessonTriple = LessonTriple(text(start), text(start + 1), text(start + 2))

    fun questionPrompt(start: Int): LessonTriple {
        val noHanzi = fields[start] == "-"
        val noPinyin = fields[start + 1] == "-"
        if (noHanzi != noPinyin) fail("question Hanzi and pinyin must both be present or both be '-'")
        return if (noHanzi) LessonTriple("", "", text(start + 2)) else triple(start)
    }
}

private class StructuredLessonBuilder(
    val id: String,
    val band: Int,
    val title: LessonTriple,
    val minutes: Int,
    val goal: String,
    val prerequisites: String,
) {
    var warmup: LessonTriple? = null
    val vocabulary = linkedMapOf<Int, LessonVocabulary>()
    val grammar = linkedMapOf<Int, LessonGrammar>()
    val passages = linkedMapOf<String, LessonPassage>()
    val questions = linkedMapOf<String, LessonQuestion>()
    val tasks = linkedMapOf<LessonTaskKind, LessonTask>()

    private fun checkLesson(condition: Boolean, message: String) {
        require(condition) { "Structured lesson $id: $message" }
    }

    fun build(): StructuredLesson {
        val warmupText = requireNotNull(warmup) { "Structured lesson $id: WARMUP is required" }
        checkLesson(vocabulary.size >= 6, "at least six vocabulary entries are required")
        checkLesson(grammar.size >= 2, "at least two grammar entries are required")
        grammar.values.forEach {
            checkLesson(it.examples.isNotEmpty(), "grammar ${it.serial} requires at least one example")
        }
        checkLesson(passages.values.map { it.kind }.toSet() == LessonPassageKind.entries.toSet(), "both dialogue and monologue are required")
        passages.values.forEach {
            checkLesson(it.lines.size >= 2, "passage ${it.id} requires at least two lines")
            if (it.kind == LessonPassageKind.DIALOGUE) {
                checkLesson(it.lines.map { line -> line.speaker }.distinct().size >= 2, "dialogue ${it.id} requires at least two speakers")
            }
        }
        checkLesson(questions.values.map { it.kind }.toSet() == LessonQuestionKind.entries.toSet(), "all four question kinds are required")
        questions.values.forEach { question ->
            if (question.kind == LessonQuestionKind.READING || question.kind == LessonQuestionKind.LISTENING) {
                checkLesson(question.passageId != null, "question ${question.id} requires a passage")
            }
            if (question.passageId != null) {
                checkLesson(question.passageId in passages, "unknown passage ${question.passageId} in question ${question.id}")
            }
            if (question.kind == LessonQuestionKind.VOCABULARY) {
                checkLesson(question.reviewSerial != null, "vocabulary question ${question.id} requires a review serial")
            }
            if (question.reviewSerial != null) {
                checkLesson(question.reviewSerial in vocabulary, "unknown vocabulary serial ${question.reviewSerial} in question ${question.id}")
            }
        }
        val readingPassages = questions.values.filter { it.kind == LessonQuestionKind.READING }.mapNotNull { it.passageId }.toSet()
        val listeningPassages = questions.values.filter { it.kind == LessonQuestionKind.LISTENING }.mapNotNull { it.passageId }.toSet()
        checkLesson(readingPassages.intersect(listeningPassages).isEmpty(), "reading and listening must use different passages")
        checkLesson(tasks.keys == LessonTaskKind.entries.toSet(), "both speaking and writing tasks are required")
        return StructuredLesson(id, band, title, minutes, goal, prerequisites, warmupText,
            vocabulary.values.toList(), grammar.values.toList(), passages.values.toList(),
            questions.values.toList(), tasks.values.toList())
    }
}

/**
 * Parse the versioned, bundled lesson format. Parent records must precede child records.
 * Stable IDs and syllabus serials are validated locally; the app separately resolves serials
 * against the loaded curriculum. A malformed file is rejected as a whole instead of silently
 * rendering an incomplete lesson. Passage and question IDs are scoped to their lesson.
 */
fun parseStructuredLessons(tsv: String): List<StructuredLesson> {
    val rows = tsv.trimEnd('\r', '\n').lineSequence().toList()
    require(rows.firstOrNull()?.removePrefix("\uFEFF") == "HANZIFLOW_LESSONS_V1") { "Invalid structured lessons header" }
    val lessons = linkedMapOf<String, StructuredLessonBuilder>()
    for ((index, raw) in rows.drop(1).withIndex()) {
        val row = StructuredLessonRow(index + 2, raw.split('\t'))
        val type = row.fields[0]
        val expected = when (type) {
            "LESSON" -> 9
            "WARMUP" -> 5
            "VOCAB" -> 12
            "GRAMMAR" -> 10
            "GEXAMPLE" -> 6
            "PASSAGE" -> 5
            "LINE" -> 7
            "QUESTION" -> 15
            "TASK" -> 10
            else -> row.fail("unknown record type '$type'")
        }
        row.size(expected)
        val lessonId = row.id(1)
        if (type == "LESSON") {
            if (lessonId in lessons) row.fail("duplicate lesson ID $lessonId")
            val band = row.positiveInt(2)
            val minutes = row.positiveInt(6)
            if (band !in 1..7) row.fail("band must be 1..7")
            if (minutes !in 1..180) row.fail("minutes must be 1..180")
            lessons[lessonId] = StructuredLessonBuilder(lessonId, band, row.triple(3), minutes, row.text(7), row.text(8))
            continue
        }
        val lesson = lessons[lessonId] ?: row.fail("unknown lesson $lessonId; declare LESSON first")
        when (type) {
            "WARMUP" -> {
                if (lesson.warmup != null) row.fail("duplicate WARMUP for $lessonId")
                lesson.warmup = row.triple(2)
            }
            "VOCAB" -> {
                val serial = row.positiveInt(2)
                if (serial in lesson.vocabulary) row.fail("duplicate vocabulary serial $serial")
                lesson.vocabulary[serial] = LessonVocabulary(serial, row.triple(3), row.text(6), row.text(7), row.text(8), row.triple(9))
            }
            "GRAMMAR" -> {
                val serial = row.positiveInt(2)
                if (serial in lesson.grammar) row.fail("duplicate grammar serial $serial")
                lesson.grammar[serial] = LessonGrammar(serial, row.triple(3), row.text(6), row.text(7), row.text(8), row.text(9), emptyList())
            }
            "GEXAMPLE" -> {
                val serial = row.positiveInt(2)
                val grammar = lesson.grammar[serial] ?: row.fail("unknown grammar $serial; declare GRAMMAR first")
                val example = row.triple(3)
                if (example in grammar.examples) row.fail("duplicate grammar example for $serial")
                lesson.grammar[serial] = grammar.copy(examples = grammar.examples + example)
            }
            "PASSAGE" -> {
                val passageId = row.id(2)
                if (passageId in lesson.passages) row.fail("duplicate passage ID $passageId")
                lesson.passages[passageId] = LessonPassage(passageId, row.enum(3), row.text(4), emptyList())
            }
            "LINE" -> {
                val passageId = row.id(2)
                val passage = lesson.passages[passageId] ?: row.fail("unknown passage $passageId; declare PASSAGE first")
                val line = LessonLine(row.text(3), row.triple(4))
                if (line in passage.lines) row.fail("duplicate line in passage $passageId")
                lesson.passages[passageId] = passage.copy(lines = passage.lines + line)
            }
            "QUESTION" -> {
                val questionId = row.id(2)
                if (questionId in lesson.questions) row.fail("duplicate question ID $questionId")
                val kind = row.enum<LessonQuestionKind>(3)
                val passageId = if (row.fields[4] == "-") null else row.id(4)
                val prompt = row.questionPrompt(5)
                val options = (8..11).map(row::text)
                if (options.toSet().size != 4) row.fail("question $questionId requires four distinct options")
                val answerIndex = row.text(12).takeIf { it.length == 1 && it[0] in '0'..'3' }?.toInt()
                    ?: row.fail("correctIndex must be 0..3")
                val reviewSerial = if (row.fields[14] == "-") null else row.positiveInt(14)
                lesson.questions[questionId] = LessonQuestion(questionId, kind, passageId, prompt, options, answerIndex, row.text(13), reviewSerial)
            }
            "TASK" -> {
                val kind = row.enum<LessonTaskKind>(2)
                if (kind in lesson.tasks) row.fail("duplicate task $kind")
                lesson.tasks[kind] = LessonTask(kind, row.triple(3), row.text(6), row.triple(7))
            }
        }
    }
    require(lessons.isNotEmpty()) { "Structured lessons file has no lessons" }
    return lessons.values.map { it.build() }
}
