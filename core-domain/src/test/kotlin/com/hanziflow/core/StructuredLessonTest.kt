package com.hanziflow.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StructuredLessonTest {
    private val header = "HANZIFLOW_LESSONS_V1"

    private fun fixture(id: String = "hsk4_test"): List<String> = buildList {
        add("LESSON\t$id\t4\t时间\tShíjiān\tВремя\t30\tПланировать время\tБазовые числа")
        add("WARMUP\t$id\t几点见面？\tJǐ diǎn jiànmiàn?\tВо сколько встретимся?")
        val words = listOf(
            Triple("安排", "ānpái", "планировать"), Triple("按时", "ànshí", "вовремя"),
            Triple("报名", "bàomíng", "записываться"), Triple("提前", "tíqián", "заранее"),
            Triple("通知", "tōngzhī", "уведомлять"), Triple("来得及", "láidejí", "успевать"),
        )
        words.forEachIndexed { index, (hanzi, pinyin, russian) ->
            add("VOCAB\t$id\t${index + 101}\t$hanzi\t$pinyin\t$russian\tEnglish gloss\tКонтекст\tСостав слова\t我来。\tWǒ lái.\tЯ приду.")
        }
        add("GRAMMAR\t$id\t272\t来得及/来不及\tláidejí/láibují\tуспевать / не успевать\t来得及 + действие\tОбъяснение\tСравнение\tТипичная ошибка")
        add("GEXAMPLE\t$id\t272\t还来得及。\tHái láidejí.\tЕщё можно успеть.")
        add("GRAMMAR\t$id\t283\t为了……而……\twèile… ér…\tчтобы\t为了 + цель + 而 + действие\tОбъяснение\tСравнение\tТипичная ошибка")
        add("GEXAMPLE\t$id\t283\t为了考试而学习。\tWèile kǎoshì ér xuéxí.\tУчиться ради экзамена.")
        add("PASSAGE\t$id\tdialogue\tDIALOGUE\tВстреча")
        add("LINE\t$id\tdialogue\tЛинь\t几点见面？\tJǐ diǎn jiànmiàn?\tВо сколько встретимся?")
        add("LINE\t$id\tdialogue\tЧжоу\t三点。\tSān diǎn.\tВ три часа.")
        add("PASSAGE\t$id\tmonologue\tMONOLOGUE\tПлан")
        add("LINE\t$id\tmonologue\tРассказчик\t我提前到了。\tWǒ tíqián dào le.\tЯ пришёл заранее.")
        add("LINE\t$id\tmonologue\tРассказчик\t大家都来了。\tDàjiā dōu lái le.\tВсе пришли.")
        add("QUESTION\t$id\tvocabulary\tVOCABULARY\t-\t安排\tānpái\tЧто означает слово?\tПланировать\tУходить\tЧитать\tПить\t0\tОбъяснение\t101")
        add("QUESTION\t$id\tgrammar\tGRAMMAR\t-\t-\t-\tКакой вариант подходит?\tA\tB\tC\tD\t1\tОбъяснение\t106")
        add("QUESTION\t$id\treading\tREADING\tdialogue\t几点？\tJǐ diǎn?\tВо сколько?\tДва\tПять\tТри\tЧетыре\t2\tОбъяснение\t-")
        add("QUESTION\t$id\tlistening\tLISTENING\tmonologue\t-\t-\tЧто произошло?\tA\tB\tC\tD\t3\tОбъяснение\t-")
        add("TASK\t$id\tSPEAKING\t说一说。\tShuō yì shuō.\tРасскажи.\tНазови время\t我三点到。\tWǒ sān diǎn dào.\tЯ приду в три.")
        add("TASK\t$id\tWRITING\t写一写。\tXiě yì xiě.\tНапиши.\tНазови время\t我三点到。\tWǒ sān diǎn dào.\tЯ приду в три.")
    }

    private fun parse(rows: List<String> = fixture()): List<StructuredLesson> =
        parseStructuredLessons((listOf(header) + rows).joinToString("\n"))

    private fun replaceColumn(rows: List<String>, prefix: String, column: Int, value: String): List<String> =
        rows.map { row -> if (row.startsWith(prefix)) row.split('\t').toMutableList().apply { this[column] = value }.joinToString("\t") else row }

    @Test fun parsesCompleteLessonAndPreservesReferencesAndOrder() {
        val lesson = parse().single()
        assertEquals("hsk4_test", lesson.id)
        assertEquals(4, lesson.band)
        assertEquals("Время", lesson.title.russian)
        assertEquals((101..106).toList(), lesson.vocabulary.map { it.serial })
        assertEquals(listOf(272, 283), lesson.grammar.map { it.serial })
        assertEquals(1, lesson.grammar.first().examples.size)
        assertEquals(listOf("Линь", "Чжоу"), lesson.passages.first().lines.map { it.speaker })
        assertEquals(LessonPassageKind.MONOLOGUE, lesson.passages.last().kind)
        assertNull(lesson.questions[0].passageId)
        assertEquals(101, lesson.questions[0].reviewSerial)
        assertEquals(106, lesson.questions[1].reviewSerial)
        assertEquals(LessonTriple("", "", "Какой вариант подходит?"), lesson.questions[1].prompt)
        assertEquals("dialogue", lesson.questions[2].passageId)
        assertEquals("monologue", lesson.questions[3].passageId)
        assertEquals(LessonTaskKind.entries, lesson.tasks.map { it.kind })
    }

    @Test fun supportsMultipleLessonsWithLocallyScopedPassageAndQuestionIds() {
        val lessons = parse(fixture() + fixture("hsk4_other"))
        assertEquals(listOf("hsk4_test", "hsk4_other"), lessons.map { it.id })
        assertEquals(lessons.first().questions, lessons.last().questions)
        val crlf = (listOf(header) + fixture()).joinToString("\r\n", prefix = "\uFEFF", postfix = "\r\n")
        assertEquals(lessons.first(), parseStructuredLessons(crlf).single())
    }

    @Test fun rejectsMalformedRowsAndValues() {
        val rows = fixture()
        assertFailsWith<IllegalArgumentException> { parseStructuredLessons("WRONG_HEADER\n" + rows.joinToString("\n")) }
        assertFailsWith<IllegalArgumentException> { parseStructuredLessons(header) }
        assertFailsWith<IllegalArgumentException> { parse(rows + "UNKNOWN\thsk4_test") }
        assertFailsWith<IllegalArgumentException> { parse(rows + "WARMUP\thsk4_test\t一句") }
        assertFailsWith<IllegalArgumentException> { parse(rows.toMutableList().apply { add(2, "") }) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "LESSON\t", 1, "bad/id")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "LESSON\t", 2, "8")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "LESSON\t", 6, "0")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "VOCAB\t", 2, "-2")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "WARMUP\t", 3, "")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "PASSAGE\thsk4_test\tdialogue", 3, "STORY")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\tvocabulary", 12, "4")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\tgrammar", 5, "来得及")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\tgrammar", 9, "A")) }
    }

    @Test fun rejectsDuplicateRecordsAndOrphanChildren() {
        val rows = fixture()
        for (kind in listOf("LESSON", "WARMUP", "VOCAB", "GRAMMAR", "GEXAMPLE", "PASSAGE", "LINE", "QUESTION", "TASK")) {
            val duplicate = rows.first { it.startsWith("$kind\t") }
            assertFailsWith<IllegalArgumentException>(kind) { parse(rows + duplicate) }
        }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "WARMUP\t", 1, "unknown")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "GEXAMPLE\t", 2, "999")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "LINE\t", 2, "unknown_passage")) }
    }

    @Test fun rejectsMissingLessonSectionsAndBrokenQuestionReferences() {
        val rows = fixture()
        for (prefix in listOf("WARMUP\t", "VOCAB\thsk4_test\t101", "GRAMMAR\thsk4_test\t272", "GEXAMPLE\thsk4_test\t283", "PASSAGE\thsk4_test\tmonologue", "QUESTION\thsk4_test\tgrammar", "TASK\thsk4_test\tWRITING")) {
            assertFailsWith<IllegalArgumentException>(prefix) { parse(rows.filterNot { it.startsWith(prefix) }) }
        }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "LINE\thsk4_test\tdialogue\tЧжоу", 3, "Линь")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\treading", 4, "-")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\tlistening", 4, "missing")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\tlistening", 4, "dialogue")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\tvocabulary", 14, "-")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\tvocabulary", 14, "999")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\tgrammar", 14, "999")) }
        assertFailsWith<IllegalArgumentException> { parse(replaceColumn(rows, "QUESTION\thsk4_test\tgrammar", 14, "0")) }
    }

    @Test fun objectiveScoreAndCompletionIgnoreUnansweredInvalidAndStaleEntries() {
        val lesson = parse().single()
        assertEquals(0 to 4, lessonScore(lesson, LessonProgress()))
        assertFalse(lessonComplete(lesson, LessonProgress(speakingDone = true, writingDone = true)))
        val partial = LessonProgress(mapOf("vocabulary" to 0, "grammar" to 1, "listening" to 4, "stale" to 1), true, true)
        assertEquals(2 to 4, lessonScore(lesson, partial))
        assertFalse(lessonComplete(lesson, partial))
        val allAnswered = LessonProgress(mapOf("vocabulary" to 0, "grammar" to 2, "reading" to 2, "listening" to 0, "stale" to 1), true, true)
        assertEquals(2 to 4, lessonScore(lesson, allAnswered))
        assertTrue(lessonComplete(lesson, allAnswered))
        assertFalse(lessonComplete(lesson, allAnswered.copy(writingDone = false)))
        assertFalse(lessonComplete(lesson, allAnswered.copy(speakingDone = false)))
        assertFalse(lessonComplete(lesson, allAnswered.copy(answers = allAnswered.answers + ("reading" to -1))))
    }

    @Test fun listeningScoreSeparatesTranscriptAssistedPassagesFromOtherAnswers() {
        val lesson = parse(fixture() + listOf(
            "PASSAGE\thsk4_test\textra\tDIALOGUE\tДругая встреча",
            "LINE\thsk4_test\textra\tЛинь\t什么时候到？\tShénme shíhou dào?\tКогда придёшь?",
            "LINE\thsk4_test\textra\tЧжоу\t四点。\tSì diǎn.\tВ четыре.",
            "QUESTION\thsk4_test\tlisten_again\tLISTENING\tmonologue\t-\t-\tЗачем?\tA\tB\tC\tD\t0\tОбъяснение\t-",
            "QUESTION\thsk4_test\tlisten_extra\tLISTENING\textra\t-\t-\tКогда?\tA\tB\tC\tD\t1\tОбъяснение\t-",
        )).single()
        assertEquals(LessonListeningScore(3, 0, 0, 0, 0), lessonListeningScore(lesson, LessonProgress()))
        val progress = LessonProgress(
            answers = mapOf("listening" to 3, "listen_again" to 1, "listen_extra" to 1, "reading" to 2),
            assistedListeningPassageIds = setOf("monologue", "stale"),
        )
        // Opening a transcript marks every answer to that passage as assisted, not just later answers.
        assertEquals(LessonListeningScore(3, 1, 1, 2, 1), lessonListeningScore(lesson, progress))
        assertEquals(LessonListeningScore(3, 1, 1, 1, 1), lessonListeningScore(lesson, progress.copy(answers = progress.answers + ("listen_again" to -1))))
        assertEquals(LessonListeningScore(3, 3, 2, 0, 0), lessonListeningScore(lesson, progress.copy(assistedListeningPassageIds = emptySet())))
        // Assistance doesn't silently change the objective total or lesson completion semantics.
        assertEquals(lessonScore(lesson, progress.copy(assistedListeningPassageIds = emptySet())), lessonScore(lesson, progress))
    }

    @Test fun bundledLessonsLinkToSyllabusAndHaveAlignedPinyin() {
        val assetRoot = sequenceOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        val lessons = parseStructuredLessons(File(assetRoot, "structured_lessons.tsv").readText(Charsets.UTF_8))
        val vocabulary = File(assetRoot, "hsk2025/vocabulary.tsv").readLines(Charsets.UTF_8).drop(1)
            .map { it.split('\t') }.associateBy { it[0].toInt() }
        val grammar = File(assetRoot, "hsk2025/grammar.tsv").readLines(Charsets.UTF_8).drop(1)
            .map { it.split('\t') }.associateBy { it[0].toInt() }
        assertTrue(lessons.any { it.band == 4 })
        fun aligned(triple: LessonTriple, context: String) {
            val syllables = pinyinToneSyllables(triple.pinyin)
            val hanziCount = triple.hanzi.count { it in '\u3400'..'\u9FFF' }
            val erhuaCount = syllables.count { it.plain.endsWith('r') && it.plain != "er" }
            assertEquals(hanziCount - erhuaCount, syllables.size, "$context: ${triple.hanzi} / ${triple.pinyin}")
            assertTrue(syllables.all { it.tone in 1..5 }, context)
        }
        for (lesson in lessons) {
            aligned(lesson.title, lesson.id)
            aligned(lesson.warmup, lesson.id)
            for (word in lesson.vocabulary) {
                val entry = requireNotNull(vocabulary[word.serial]) { "Missing syllabus vocabulary ${word.serial}" }
                assertEquals(lesson.band, entry[1].toInt(), word.serial.toString())
                assertEquals(entry[3], word.expression.hanzi, word.serial.toString())
                assertEquals(entry[4], word.expression.pinyin, word.serial.toString())
                aligned(word.expression, word.serial.toString())
                aligned(word.example, word.serial.toString())
            }
            for (topic in lesson.grammar) {
                val entry = requireNotNull(grammar[topic.serial]) { "Missing syllabus grammar ${topic.serial}" }
                assertEquals(lesson.band, entry[1].toInt(), topic.serial.toString())
                assertEquals(entry[2], topic.pattern.hanzi, topic.serial.toString())
                aligned(topic.pattern, topic.serial.toString())
                topic.examples.forEach { aligned(it, topic.serial.toString()) }
            }
            lesson.passages.forEach { passage -> passage.lines.forEach { aligned(it.text, passage.id) } }
            lesson.questions.forEach { question -> aligned(question.prompt, question.id) }
            lesson.tasks.forEach { task -> aligned(task.prompt, task.kind.name); aligned(task.sample, task.kind.name) }
        }
    }
}
