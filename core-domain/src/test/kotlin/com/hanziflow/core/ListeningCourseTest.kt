package com.hanziflow.core

import java.io.File
import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ListeningCourseTest {
    private val header = "HANZIFLOW_LISTENING_V1"

    private fun sentence(id: String = "cafe") = listOf(
        "PASSAGE\t$id\t1\tSENTENCE\tВ кафе",
        "LINE\t$id\tРассказчик\t我想喝茶。\tWǒ xiǎng hē chá.\tЯ хочу выпить чаю.",
        "WORD\t$id\t喝茶\thē chá\tпить чай",
        "QUESTION\t$id\tq1\tЧто хочет выпить говорящий?\tВоду\tКофе\tЧай\tСок\t2\tГоворящий хочет чай.",
    )

    private fun dialogue(id: String = "shop") = listOf(
        "PASSAGE\t$id\t2\tDIALOGUE\tВ магазине",
        "LINE\t$id\tПокупатель\t多少钱？\tDuōshao qián?\tСколько стоит?",
        "LINE\t$id\tПродавец\t十块。\tShí kuài.\tДесять юаней.",
        "WORD\t$id\t多少\tduōshao\tсколько",
        "WORD\t$id\t块\tkuài\tюань в разговорной речи",
        "NOTE\t$id\t多少 обозначает вопрос о количестве.",
        "QUESTION\t$id\tq1\tО чём спрашивает покупатель?\tО цене\tО времени\tО месте\tО размере\t0\tПокупатель спрашивает цену.",
        "QUESTION\t$id\tq2\tСколько нужно заплатить?\tПять юаней\tСемь юаней\tВосемь юаней\tДесять юаней\t3\tПродавец называет цену десять юаней.",
    )

    private fun parse(rows: List<String>) = parseListeningCourse((listOf(header) + rows).joinToString("\n"))

    private fun List<String>.replaceColumn(prefix: String, column: Int, value: String): List<String> = map { row ->
        if (row.startsWith(prefix)) row.split('\t').toMutableList().apply { this[column] = value }.joinToString("\t") else row
    }

    @Test fun parsesBothPassageKindsAndPreservesOrder() {
        val course = parse(sentence() + dialogue())
        assertEquals(listOf("cafe", "shop"), course.map { it.id })
        assertEquals(ListeningPassageKind.SENTENCE, course[0].kind)
        assertEquals(1, course[0].band)
        assertEquals("В кафе", course[0].title)
        assertNull(course[0].grammar)
        assertEquals("喝茶", course[0].words.single().hanzi)
        assertEquals("Чай", course[0].questions.single().options[2])
        assertEquals(2, course[0].questions.single().correctIndex)
        assertEquals(ListeningPassageKind.DIALOGUE, course[1].kind)
        assertEquals(listOf("Покупатель", "Продавец"), course[1].lines.map { it.speaker })
        assertEquals(listOf("q1", "q2"), course[1].questions.map { it.id })
        assertEquals(LessonTriple("十块。", "Shí kuài.", "Десять юаней."), course[1].lines.last().text)
        assertEquals("多少 обозначает вопрос о количестве.", course[1].grammar)
        assertEquals("Продавец называет цену десять юаней.", course[1].questions.last().explanation)
        assertEquals(course, parseListeningCourse((listOf(header) + sentence() + dialogue()).joinToString("\r\n", "\uFEFF", "\r\n")))
    }

    @Test fun rejectsInvalidHeaderRowsAndEmptyFields() {
        assertFailsWith<IllegalArgumentException> { parseListeningCourse("") }
        assertFailsWith<IllegalArgumentException> { parseListeningCourse("WRONG\n" + sentence().joinToString("\n")) }
        assertFailsWith<IllegalArgumentException> { parseListeningCourse(header) }
        assertFailsWith<IllegalArgumentException> { parse(sentence() + "UNKNOWN\tcafe") }
        assertFailsWith<IllegalArgumentException> { parse(sentence() + "LINE\tcafe\tРассказчик\t过了。") }
        assertFailsWith<IllegalArgumentException> { parse(sentence().toMutableList().apply { add(2, "") }) }
        for (id in listOf("", "bad id", "bad/id", "UPPER")) {
            assertFailsWith<IllegalArgumentException>(id) { parse(sentence(id)) }
        }
        for (band in listOf("0", "8", "-1", "01", " 4")) {
            assertFailsWith<IllegalArgumentException>(band) { parse(sentence().replaceColumn("PASSAGE\t", 2, band)) }
        }
        assertFailsWith<IllegalArgumentException> { parse(sentence().replaceColumn("PASSAGE\t", 3, "STORY")) }
        assertFailsWith<IllegalArgumentException> { parse(sentence().replaceColumn("LINE\t", 4, " ")) }
        assertFailsWith<IllegalArgumentException> { parse(sentence().replaceColumn("LINE\t", 5, "-")) }
        assertFailsWith<IllegalArgumentException> { parse(sentence().replaceColumn("LINE\t", 5, "Replacement \uFFFD")) }
        assertFailsWith<IllegalArgumentException> { parse(sentence().replaceColumn("WORD\t", 3, "喝茶")) }
    }

    @Test fun rejectsNoncontiguousAndDuplicatePassages() {
        assertFailsWith<IllegalArgumentException> { parse(sentence().drop(1)) }
        assertFailsWith<IllegalArgumentException> { parse(sentence() + dialogue() + "NOTE\tcafe\tЗаметка.") }
        assertFailsWith<IllegalArgumentException> { parse(sentence() + dialogue("cafe")) }

        val duplicate = sentence("duplicate").replaceColumn("LINE\t", 3, "我 想喝茶！")
        assertFailsWith<IllegalArgumentException> { parse(sentence() + duplicate) }
    }

    @Test fun rejectsIncompletePassagesAndUnrelatedGlossary() {
        for (prefix in listOf("LINE\t", "WORD\t", "QUESTION\t")) {
            assertFailsWith<IllegalArgumentException>(prefix) { parse(sentence().filterNot { it.startsWith(prefix) }) }
        }
        assertFailsWith<IllegalArgumentException> {
            parse(sentence() + "LINE\tcafe\tРассказчик\t我想喝水。\tWǒ xiǎng hē shuǐ.\tЯ хочу пить воду.")
        }
        assertFailsWith<IllegalArgumentException> { parse(dialogue().replaceColumn("LINE\tshop\tПродавец", 2, "Покупатель")) }
        assertFailsWith<IllegalArgumentException> { parse(dialogue().dropLast(1)) }
        assertFailsWith<IllegalArgumentException> { parse(sentence().replaceColumn("WORD\t", 2, "咖啡").replaceColumn("WORD\t", 3, "kāfēi")) }
        assertFailsWith<IllegalArgumentException> { parse(sentence() + sentence().first { it.startsWith("WORD\t") }) }
        assertFailsWith<IllegalArgumentException> { parse(dialogue() + "NOTE\tshop\tПовторная заметка.") }
    }

    @Test fun rejectsSpoilersDuplicateQuestionsAndInvalidOptions() {
        assertFailsWith<IllegalArgumentException> { parse(sentence().replaceColumn("QUESTION\t", 4, "茶")) }
        assertFailsWith<IllegalArgumentException> { parse(sentence().replaceColumn("QUESTION\t", 3, "Что означает 喝茶?")) }
        assertFailsWith<IllegalArgumentException> { parse(sentence().replaceColumn("QUESTION\t", 5, "воду")) }
        for (index in listOf("-1", "4", "02", "второй")) {
            assertFailsWith<IllegalArgumentException>(index) { parse(sentence().replaceColumn("QUESTION\t", 8, index)) }
        }
        assertFailsWith<IllegalArgumentException> { parse(dialogue().replaceColumn("QUESTION\tshop\tq2", 2, "q1")) }
        assertFailsWith<IllegalArgumentException> {
            parse(dialogue().replaceColumn("QUESTION\tshop\tq2", 3, "о чём спрашивает покупатель?"))
        }
    }

    @Test fun bundledCourseContainsBothKindsAndAlignedTranscripts() {
        val asset = sequenceOf(
            File("../app/src/main/assets/listening_course.tsv"),
            File("app/src/main/assets/listening_course.tsv"),
        ).first { it.isFile }
        val course = parseListeningCourse(asset.readText(Charsets.UTF_8))
        assertEquals((1..7).toSet(), course.map { it.band }.toSet())
        assertEquals(ListeningPassageKind.entries.toSet(), course.map { it.kind }.toSet())
        assertTrue(listOf(4, 5).all { band -> course.any { it.band == band && it.kind == ListeningPassageKind.DIALOGUE } })
        assertTrue(course.any { it.grammar != null }, "No grammar notes in bundled listening bank")
        for (passage in course) {
            val answers = passage.questions.map { q ->
                requireNotNull(q.answer).also { assertEquals(q.options[q.correctIndex], it.russian) }
            }
            for (triple in passage.lines.map { it.text } + passage.words + answers) {
                val context = "${passage.id}: ${triple.hanzi} / ${triple.pinyin}"
                val syllables = pinyinToneSyllables(triple.pinyin)
                val hanzi = triple.hanzi.codePoints().filter { Character.UnicodeScript.of(it) == Character.UnicodeScript.HAN }.count().toInt()
                val erhua = syllables.count { it.plain.endsWith('r') && it.plain != "er" }
                assertEquals(hanzi - erhua, syllables.size, context)
                assertTrue(syllables.all { it.tone in 1..5 }, context)
                assertTrue(erhua <= triple.hanzi.count { it == '儿' || it == '兒' }, context)
                val normalized = Normalizer.normalize(triple.pinyin, Normalizer.Form.NFD)
                assertTrue(normalized.codePoints().noneMatch { Character.UnicodeScript.of(it) == Character.UnicodeScript.CYRILLIC }, context)
            }
        }
    }
}
