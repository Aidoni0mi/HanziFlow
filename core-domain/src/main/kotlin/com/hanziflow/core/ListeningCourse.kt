package com.hanziflow.core

import java.text.Normalizer
import java.util.Locale

enum class ListeningPassageKind { SENTENCE, DIALOGUE }

data class ListeningLine(val speaker: String, val text: LessonTriple)

data class ListeningQuestion(
    val id: String,
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val answer: LessonTriple? = null,
)

data class ListeningPassage(
    val id: String,
    val band: Int,
    val kind: ListeningPassageKind,
    val title: String,
    val lines: List<ListeningLine>,
    val words: List<LessonTriple>,
    val grammar: String?,
    val questions: List<ListeningQuestion>,
)

private const val listeningHeader = "HANZIFLOW_LISTENING_V2"
private val listeningId = Regex("[a-z0-9][a-z0-9_-]{0,63}")
private val successiveWhitespace = Regex("\\s+")

private fun foldedListeningText(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFKC)
    .lowercase(Locale.ROOT).replace(successiveWhitespace, " ").trim()

private fun String.containsHan(): Boolean = codePoints().anyMatch { Character.UnicodeScript.of(it) == Character.UnicodeScript.HAN }

private class ListeningRow(val number: Int, val fields: List<String>) {
    fun fail(message: String): Nothing = throw IllegalArgumentException("Listening course row $number: $message")

    fun size(expected: Int) {
        if (fields.size != expected) fail("expected $expected columns, found ${fields.size}")
    }

    fun text(index: Int): String = fields[index].also {
        if (it.isBlank() || it != it.trim() || it == "-" || it.any(Char::isISOControl) || '\uFFFD' in it) {
            fail("invalid text in column ${index + 1}")
        }
    }

    fun id(index: Int): String = text(index).also {
        if (!listeningId.matches(it)) fail("invalid stable ID in column ${index + 1}")
    }

    fun answerText(index: Int): String = text(index).also {
        if (it.containsHan()) fail("question and options must not reveal Hanzi in column ${index + 1}")
    }

    fun triple(index: Int, russianIndex: Int = index + 2): LessonTriple {
        val hanzi = text(index)
        val pinyin = text(index + 1)
        val russian = text(russianIndex)
        if (!hanzi.containsHan()) fail("Chinese text is missing in column ${index + 1}")
        if (pinyin.containsHan() || pinyinToneSyllables(pinyin).isEmpty()) fail("pinyin is missing in column ${index + 2}")
        if (!russian.codePoints().anyMatch { Character.UnicodeScript.of(it) == Character.UnicodeScript.CYRILLIC }) {
            fail("Russian translation is missing in column ${russianIndex + 1}")
        }
        return LessonTriple(hanzi, pinyin, russian)
    }
}

private class ListeningPassageBuilder(
    private val header: ListeningRow,
    val id: String,
    private val band: Int,
    private val kind: ListeningPassageKind,
    private val title: String,
) {
    val lines = mutableListOf<ListeningLine>()
    val words = linkedMapOf<String, LessonTriple>()
    var grammar: String? = null
    val questions = linkedMapOf<String, ListeningQuestion>()
    val questionPrompts = mutableSetOf<String>()

    fun build(): ListeningPassage {
        when (kind) {
            ListeningPassageKind.SENTENCE -> if (lines.size != 1) header.fail("sentence $id requires one LINE")
            ListeningPassageKind.DIALOGUE -> {
                if (lines.size < 2 || lines.map { it.speaker }.distinct().size < 2) {
                    header.fail("dialogue $id requires at least two LINE records with distinct speakers")
                }
                if (questions.size < 2) header.fail("dialogue $id requires at least two questions")
            }
        }
        if (words.isEmpty()) header.fail("passage $id requires glossary words")
        if (questions.isEmpty()) header.fail("passage $id requires questions")
        for (word in words.values) {
            if (lines.none { word.hanzi in it.text.hanzi }) header.fail("glossary word ${word.hanzi} is missing from $id")
        }
        return ListeningPassage(id, band, kind, title, lines.toList(), words.values.toList(), grammar, questions.values.toList())
    }
}

/** Parses the bundled listening bank. Each passage's children immediately follow its header. */
fun parseListeningCourse(tsv: String): List<ListeningPassage> {
    val rows = tsv.trimEnd('\r', '\n').lineSequence().iterator()
    val header = if (rows.hasNext()) rows.next().removePrefix("\uFEFF") else ""
    require(header == listeningHeader || header == "HANZIFLOW_LISTENING_V1") { "Invalid listening course header" }
    val passages = mutableListOf<ListeningPassage>()
    val passageIds = mutableSetOf<String>()
    val transcripts = mutableSetOf<String>()
    var current: ListeningPassageBuilder? = null

    fun finishCurrent() {
        val passage = current?.build() ?: return
        val transcriptKey = buildString {
            for (line in passage.lines) {
                foldedListeningText(line.text.hanzi).codePoints()
                    .filter { Character.isLetterOrDigit(it) }.forEach { appendCodePoint(it) }
            }
        }
        require(transcripts.add(transcriptKey)) { "Listening course duplicate transcript for ${passage.id}" }
        passages += passage
    }

    var number = 1
    while (rows.hasNext()) {
        val row = ListeningRow(++number, rows.next().split('\t'))
        val type = row.fields[0]
        row.size(when (type) {
            "PASSAGE", "WORD" -> 5
            "LINE" -> 6
            "NOTE" -> 3
            "QUESTION" -> if (header == listeningHeader) 12 else 10
            else -> row.fail("unknown record type '$type'")
        })
        val id = row.id(1)
        if (type == "PASSAGE") {
            finishCurrent()
            if (!passageIds.add(id)) row.fail("duplicate passage ID $id")
            val band = row.text(2).singleOrNull()?.takeIf { it in '1'..'7' }?.digitToInt()
                ?: row.fail("band must be 1..7")
            val kind = ListeningPassageKind.entries.firstOrNull { it.name == row.text(3) }
                ?: row.fail("invalid passage kind")
            current = ListeningPassageBuilder(row, id, band, kind, row.text(4))
            continue
        }

        val passage = current?.takeIf { it.id == id }
            ?: row.fail("passage $id must be declared immediately before its records")
        when (type) {
            "LINE" -> passage.lines += ListeningLine(row.text(2), row.triple(3))
            "WORD" -> {
                val word = row.triple(2)
                if (passage.words.put(word.hanzi, word) != null) row.fail("duplicate glossary word ${word.hanzi}")
            }
            "NOTE" -> {
                if (passage.grammar != null) row.fail("duplicate grammar note for $id")
                passage.grammar = row.text(2)
            }
            "QUESTION" -> {
                val questionId = row.id(2)
                if (questionId in passage.questions) row.fail("duplicate question ID $questionId")
                val prompt = row.answerText(3)
                if (!passage.questionPrompts.add(foldedListeningText(prompt))) row.fail("duplicate question prompt")
                val options = (4..7).map(row::answerText)
                if (options.map(::foldedListeningText).toSet().size != 4) row.fail("question requires four distinct options")
                val correctIndex = row.text(8).singleOrNull()?.takeIf { it in '0'..'3' }?.digitToInt()
                    ?: row.fail("correctIndex must be 0..3")
                val answer = if (header == listeningHeader) {
                    row.triple(10, russianIndex = 4 + correctIndex)
                } else null
                passage.questions[questionId] = ListeningQuestion(questionId, prompt, options, correctIndex, row.text(9), answer)
            }
        }
    }
    finishCurrent()
    require(passages.isNotEmpty()) { "Listening course has no passages" }
    return passages
}
