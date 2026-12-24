package com.hanziflow.core

enum class GrammarExampleKind { POSITIVE, NEGATIVE, QUESTION, SPOKEN, WRITTEN }
enum class GrammarQuestionKind { PRACTICE, TEST }
enum class GrammarReviewStatus { DRAFT, AI_REVIEWED, EXPERT_REVIEWED }

data class GrammarExample(val id: String, val kind: GrammarExampleKind, val text: LessonTriple) {
    val hanzi get() = text.hanzi
    val pinyin get() = text.pinyin
    val russian get() = text.russian
}

data class GrammarQuestion(
    val id: String,
    val kind: GrammarQuestionKind,
    val prompt: LessonTriple,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
)

data class GrammarTopic(
    val serial: Int,
    val band: Int,
    val chineseTitle: String,
    val pinyin: String,
    val russianTitle: String,
    val explanation: String,
    val rule: String,
    val formula: String,
    val components: String,
    val usage: String,
    val limitations: String,
    val contrast: String,
    val commonErrors: String,
    val sources: String,
    val reviewStatus: GrammarReviewStatus,
    val relatedSerials: List<Int>,
    val examples: List<GrammarExample>,
    val questions: List<GrammarQuestion>,
)

data class GrammarScore(val correct: Int, val answered: Int, val total: Int) {
    val complete: Boolean get() = total > 0 && answered == total
    /** All objective questions in the selected section were correct; not a mastery claim. */
    val passed: Boolean get() = complete && correct == total
}

fun grammarTopicScore(
    topic: GrammarTopic,
    answers: Map<String, Int>,
    kind: GrammarQuestionKind? = null,
): GrammarScore {
    val questions = topic.questions.filter { kind == null || it.kind == kind }
    val answered = questions.filter { answers[it.id]?.let { index -> index in it.options.indices } == true }
    return GrammarScore(answered.count { answers[it.id] == it.correctIndex }, answered.size, questions.size)
}

/** A stable mapping to one official syllabus index row; categories remain in the syllabus data. */
data class GrammarSyllabusReference(val serial: Int, val band: Int, val chineseTitle: String)

/** Each row covers NEW topics for that band, not cumulative topic counts. */
data class GrammarBandCoverage(
    val band: Int,
    val required: Int,
    val authored: Int,
    val aiReviewed: Int,
    val expertReviewed: Int,
) {
    val draft: Int get() = authored - aiReviewed - expertReviewed
    val missing: Int get() = required - authored
    val reviewed: Int get() = aiReviewed + expertReviewed
}

data class GrammarCoverageAudit(
    val bands: List<GrammarBandCoverage>,
    val missingSerials: List<Int>,
    val invalidTopicSerials: List<Int>,
    val invalidRelatedSerials: Map<Int, List<Int>>,
) {
    val valid: Boolean get() = invalidTopicSerials.isEmpty() && invalidRelatedSerials.isEmpty()
    /** Coverage and exact syllabus mapping only: never equates AI review with expert validation. */
    val fullyAuthored: Boolean get() = valid && bands.sumOf { it.required } > 0 && missingSerials.isEmpty()
}

/** Audit the authored subset against the exact official title, ID and level of every index row. */
fun grammarCoverageAudit(
    syllabus: List<GrammarSyllabusReference>,
    topics: List<GrammarTopic>,
): GrammarCoverageAudit {
    require(syllabus.all { it.serial > 0 && it.band in 1..7 && it.chineseTitle.isNotBlank() }) {
        "Invalid grammar syllabus reference"
    }
    val index = syllabus.associateBy { it.serial }
    require(index.size == syllabus.size) { "Duplicate grammar syllabus serial" }
    val authored = topics.associateBy { it.serial }
    require(authored.size == topics.size) { "Duplicate authored grammar serial" }

    val validTopics = topics.filter { topic ->
        val official = index[topic.serial]
        official != null && official.band == topic.band && official.chineseTitle == topic.chineseTitle
    }
    val validSerials = validTopics.mapTo(mutableSetOf()) { it.serial }
    val invalidTopicSerials = topics.map { it.serial }.filterNot { it in validSerials }.sorted()
    val missingSerials = index.keys.filterNot { it in validSerials }.sorted()
    val invalidRelatedSerials = topics.mapNotNull { topic ->
        val invalid = topic.relatedSerials.filter { it == topic.serial || it !in index }.distinct().sorted()
        if (invalid.isNotEmpty()) topic.serial to invalid else null
    }.sortedBy { it.first }.toMap()
    val bands = (1..7).map { band ->
        val selected = validTopics.filter { it.band == band }
        GrammarBandCoverage(
            band,
            syllabus.count { it.band == band },
            selected.size,
            selected.count { it.reviewStatus == GrammarReviewStatus.AI_REVIEWED },
            selected.count { it.reviewStatus == GrammarReviewStatus.EXPERT_REVIEWED },
        )
    }
    return GrammarCoverageAudit(bands, missingSerials, invalidTopicSerials, invalidRelatedSerials)
}

private val grammarIdPattern = Regex("[a-z0-9][a-z0-9_-]{0,63}")
private val positiveIntegerPattern = Regex("[1-9][0-9]*")

private class GrammarRow(val number: Int, val fields: List<String>) {
    fun fail(message: String): Nothing = throw IllegalArgumentException("Grammar pack row $number: $message")

    fun size(expected: Int) {
        if (fields.size != expected) fail("expected $expected columns, found ${fields.size}")
    }

    fun text(index: Int): String = fields[index].also {
        if (it.isBlank() || it != it.trim() || it == "-" || it.any(Char::isISOControl)) {
            fail("invalid text in column ${index + 1}")
        }
    }

    fun positiveInt(index: Int): Int = text(index).let { value ->
        if (!positiveIntegerPattern.matches(value)) fail("invalid positive integer in column ${index + 1}")
        value.toIntOrNull() ?: fail("invalid positive integer in column ${index + 1}")
    }

    fun id(index: Int): String = text(index).also {
        if (!grammarIdPattern.matches(it)) fail("invalid ID in column ${index + 1}")
    }

    inline fun <reified E : Enum<E>> enum(index: Int): E = enumValues<E>().firstOrNull { it.name == text(index) }
        ?: fail("invalid ${E::class.simpleName} in column ${index + 1}")

    fun triple(start: Int): LessonTriple = LessonTriple(text(start), text(start + 1), text(start + 2))

    fun questionPrompt(start: Int): LessonTriple {
        val noHanzi = fields[start] == "-"
        val noPinyin = fields[start + 1] == "-"
        if (noHanzi != noPinyin) fail("question Hanzi and pinyin must both be present or both be '-'")
        return if (noHanzi) LessonTriple("", "", text(start + 2)) else triple(start)
    }

    fun relatedSerials(index: Int, self: Int): List<Int> {
        if (fields[index] == "-") return emptyList()
        val result = text(index).split(',').map { value ->
            if (!positiveIntegerPattern.matches(value)) fail("invalid related syllabus serial '$value'")
            value.toIntOrNull() ?: fail("invalid related syllabus serial '$value'")
        }
        if (result.distinct().size != result.size) fail("duplicate related syllabus serial")
        if (self in result) fail("topic cannot be related to itself")
        return result
    }
}

private class GrammarTopicBuilder(private val topic: GrammarTopic, private val headerRow: GrammarRow) {
    private val examples = linkedMapOf<String, GrammarExample>()
    private val questions = linkedMapOf<String, GrammarQuestion>()

    fun example(example: GrammarExample, row: GrammarRow) {
        if (example.id in examples) row.fail("duplicate example ID ${example.id}")
        if (examples.values.any { it.hanzi == example.hanzi }) row.fail("duplicate example text")
        examples[example.id] = example
    }

    fun question(question: GrammarQuestion, row: GrammarRow) {
        if (question.id in questions) row.fail("duplicate question ID ${question.id}")
        if (questions.values.any { it.prompt == question.prompt && it.options.toSet() == question.options.toSet() }) {
            row.fail("duplicate question")
        }
        questions[question.id] = question
    }

    fun build(): GrammarTopic {
        if (examples.size < 3) headerRow.fail("topic ${topic.serial} needs at least three distinct examples")
        val kinds = examples.values.mapTo(mutableSetOf()) { it.kind }
        if (GrammarExampleKind.POSITIVE !in kinds && GrammarExampleKind.SPOKEN !in kinds) {
            headerRow.fail("topic ${topic.serial} needs a positive or spoken example")
        }
        if (GrammarExampleKind.SPOKEN !in kinds && GrammarExampleKind.WRITTEN !in kinds) {
            headerRow.fail("topic ${topic.serial} needs a spoken or written example")
        }
        for (kind in GrammarQuestionKind.entries) {
            if (questions.values.count { it.kind == kind } < 2) {
                headerRow.fail("topic ${topic.serial} needs at least two $kind questions")
            }
        }
        return topic.copy(examples = examples.values.toList(), questions = questions.values.toList())
    }
}

/**
 * Strict, deterministic parser for one grammar content pack. All child records must immediately
 * follow their topic. No structurally incomplete topic is returned and no missing text is invented.
 * This validates data integrity, not the linguistic correctness of an explanation or translation.
 */
fun parseGrammarPack(tsv: String): List<GrammarTopic> {
    val lines = tsv.trimEnd('\r', '\n').lineSequence().iterator()
    require(lines.hasNext() && lines.next().removePrefix("\uFEFF") == "HANZIFLOW_GRAMMAR_V1") {
        "Grammar pack header must be HANZIFLOW_GRAMMAR_V1"
    }
    val topics = mutableListOf<GrammarTopic>()
    val seenSerials = mutableSetOf<Int>()
    var current: GrammarTopicBuilder? = null
    var currentSerial: Int? = null
    var lineNumber = 1
    while (lines.hasNext()) {
        val row = GrammarRow(++lineNumber, lines.next().split('\t'))
        when (row.fields.firstOrNull()) {
            "TOPIC" -> {
                row.size(17)
                current?.let { topics += it.build() }
                val serial = row.positiveInt(1)
                if (!seenSerials.add(serial)) row.fail("duplicate topic serial $serial")
                val band = row.positiveInt(2)
                if (band !in 1..7) row.fail("band must be 1..7")
                current = GrammarTopicBuilder(
                    GrammarTopic(
                        serial, band, row.text(3), row.text(4), row.text(5), row.text(6), row.text(7),
                        row.text(8), row.text(9), row.text(10), row.text(11), row.text(12), row.text(13),
                        row.text(14), row.enum<GrammarReviewStatus>(15), row.relatedSerials(16, serial),
                        emptyList(), emptyList(),
                    ), row,
                )
                currentSerial = serial
            }
            "EXAMPLE" -> {
                row.size(7)
                val serial = row.positiveInt(1)
                if (serial != currentSerial) row.fail("example must immediately follow its topic $serial")
                val builder = current ?: row.fail("example has no topic")
                builder.example(GrammarExample(row.id(2), row.enum<GrammarExampleKind>(3), row.triple(4)), row)
            }
            "QUESTION" -> {
                row.size(13)
                val serial = row.positiveInt(1)
                if (serial != currentSerial) row.fail("question must immediately follow its topic $serial")
                val builder = current ?: row.fail("question has no topic")
                val options = (7..10).map(row::text)
                if (options.distinct().size != 4) row.fail("question options must be distinct")
                val correctIndex = row.fields[11].takeIf { it.length == 1 && it[0] in '0'..'3' }?.toInt()
                    ?: row.fail("correct index must be 0..3")
                builder.question(
                    GrammarQuestion(row.id(2), row.enum<GrammarQuestionKind>(3), row.questionPrompt(4), options, correctIndex, row.text(12)),
                    row,
                )
            }
            else -> row.fail("unknown or empty record type")
        }
    }
    current?.let { topics += it.build() }
    require(topics.isNotEmpty()) { "Grammar pack must contain at least one topic" }
    return topics
}

fun mergeGrammarPacks(packs: List<List<GrammarTopic>>): List<GrammarTopic> {
    val topics = packs.flatten()
    val seen = mutableSetOf<Int>()
    for (topic in topics) require(seen.add(topic.serial)) { "Duplicate grammar serial ${topic.serial} across packs" }
    return topics.sortedBy { it.serial }
}
