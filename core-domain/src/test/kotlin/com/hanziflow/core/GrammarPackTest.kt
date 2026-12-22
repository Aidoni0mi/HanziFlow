package com.hanziflow.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GrammarPackTest {
    private val header = "HANZIFLOW_GRAMMAR_V1"

    private fun fixture(serial: Int = 16, band: Int = 1, title: String = "都1", related: String = "17"): List<String> = listOf(
        "TOPIC\t$serial\t$band\t$title\tdōu\tВсе\t都 обобщает участников события.\t都 стоит перед сказуемым.\tПодлежащее + 都 + сказуемое\tПодлежащее задаёт множество.\tПри общем свойстве участников.\tПозиция отрицания влияет на охват.\t也 добавляет участника, 都 обобщает.\tНе ставить 都 после сказуемого.\tHSK scope; original explanation\tAI_REVIEWED\t$related",
        "EXAMPLE\t$serial\te1\tPOSITIVE\t他们都来了。\tTāmen dōu lái le.\tОни все пришли.",
        "EXAMPLE\t$serial\te2\tNEGATIVE\t我们都不去。\tWǒmen dōu bú qù.\tМы все не идём.",
        "EXAMPLE\t$serial\te3\tQUESTION\t你们都去吗？\tNǐmen dōu qù ma?\tВы все идёте?",
        "EXAMPLE\t$serial\te4\tSPOKEN\t都到了！\tDōu dào le!\tВсе уже на месте!",
        "EXAMPLE\t$serial\te5\tWRITTEN\t大家都同意。\tDàjiā dōu tóngyì.\tВсе согласны.",
        "QUESTION\t$serial\tp1\tPRACTICE\t他们……来。\tTāmen……lái.\tВыбери слово «все».\t都\t很\t了\t吗\t0\t都 обобщает подлежащее.",
        "QUESTION\t$serial\tp2\tPRACTICE\t-\t-\tГде ставится 都?\tВ конце\tПеред сказуемым\tПосле сказуемого\tПосле 吗\t1\t都 относится к сказуемому.",
        "QUESTION\t$serial\tt1\tTEST\t我们都不去。\tWǒmen dōu bú qù.\tКто идёт?\tВсе\tБольшинство\tНикто из нас\tТолько один\t2\t都不 отрицательно характеризует всех.",
        "QUESTION\t$serial\tt2\tTEST\t-\t-\tКакое слово обобщает множество?\t他\t很\t去\t都\t3\t都 указывает на охват множества.",
    )

    private fun parse(rows: List<String> = fixture()) = parseGrammarPack((listOf(header) + rows).joinToString("\n"))

    private fun update(rows: List<String>, row: Int, column: Int, value: String) = rows.mapIndexed { index, line ->
        if (index == row) line.split('\t').toMutableList().apply { this[column] = value }.joinToString("\t") else line
    }

    @Test fun parsesFullTopicAndAllExamplesAndExercises() {
        val topic = parse().single()
        assertEquals(16, topic.serial)
        assertEquals(1, topic.band)
        assertEquals("都1", topic.chineseTitle)
        assertEquals("dōu", topic.pinyin)
        assertEquals("Все", topic.russianTitle)
        assertEquals("都 стоит перед сказуемым.", topic.rule)
        assertEquals(GrammarReviewStatus.AI_REVIEWED, topic.reviewStatus)
        assertEquals(listOf(17), topic.relatedSerials)
        assertEquals(GrammarExampleKind.entries, topic.examples.map { it.kind })
        assertEquals("他们都来了。", topic.examples.first().hanzi)
        assertEquals(listOf("p1", "p2", "t1", "t2"), topic.questions.map { it.id })
        assertEquals(LessonTriple("他们……来。", "Tāmen……lái.", "Выбери слово «все»."), topic.questions.first().prompt)
        assertEquals(LessonTriple("", "", "Где ставится 都?"), topic.questions[1].prompt)
        assertEquals(1, topic.questions[1].correctIndex)
        val windowsText = (listOf(header) + fixture()).joinToString("\r\n", prefix = "\uFEFF", postfix = "\r\n")
        assertEquals(topic, parseGrammarPack(windowsText).single())
    }

    @Test fun acceptsMultipleTopicsAndMergesInStableSyllabusOrder() {
        val first = parse(fixture())
        val second = parse(fixture(272, 4, "来得及/来不及", "16"))
        assertEquals(listOf(16, 272), mergeGrammarPacks(listOf(second, first)).map { it.serial })
        assertEquals(listOf(16, 272), parse(fixture() + fixture(272, 4, "来得及/来不及", "16")).map { it.serial })
        assertFailsWith<IllegalArgumentException> { mergeGrammarPacks(listOf(first, first)) }
        assertFailsWith<IllegalArgumentException> { parse(fixture() + fixture()) }
    }

    @Test fun rejectsMalformedOrIncompleteFieldsAndBrokenChildOwnership() {
        val rows = fixture()
        assertFailsWith<IllegalArgumentException> { parseGrammarPack("wrong\n${rows.joinToString("\n")}") }
        assertFailsWith<IllegalArgumentException> { parseGrammarPack(header) }
        assertFailsWith<IllegalArgumentException> { parse(rows + "UNKNOWN\t16") }
        assertFailsWith<IllegalArgumentException> { parse(rows.take(3) + "" + rows.drop(3)) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 0, 1, "0")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 0, 2, "8")) }
        for (column in 3..14) assertFailsWith<IllegalArgumentException>("empty TOPIC column $column") {
            parse(update(rows, 0, column, ""))
        }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 0, 15, "VERIFIED")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 0, 13, "text\u0000")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 0, 16, "16")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 0, 16, "17,17")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 0, 16, "17, 18")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 1, 1, "272")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 1, 2, "bad/id")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 1, 3, "WRONG")) }
        assertFailsWith<IllegalArgumentException> { parse(rows.drop(1) + rows.take(1)) }
        assertFailsWith<IllegalArgumentException> { parse(rows + fixture(272, 4) + rows[1]) }
    }

    @Test fun rejectsDuplicateExamplesQuestionsOptionsAndInvalidAnswerIndexes() {
        val rows = fixture()
        assertFailsWith<IllegalArgumentException> { parse(rows + rows[1]) }
        assertFailsWith<IllegalArgumentException> { parse(rows + rows[1].replace("\te1\t", "\te6\t")) }
        assertFailsWith<IllegalArgumentException> { parse(rows + rows[6]) }
        assertFailsWith<IllegalArgumentException> { parse(rows + rows[6].replace("\tp1\t", "\tp3\t")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 6, 8, "都")) }
        for (index in listOf("-1", "4", "00", "x")) assertFailsWith<IllegalArgumentException> {
            parse(update(rows, 6, 11, index))
        }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 6, 4, "-")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 7, 5, "dōu")) }
        assertFailsWith<IllegalArgumentException> { parse(update(rows, 6, 12, "-")) }
    }

    @Test fun rejectsTopicsWithoutEnoughQuestionsAndExampleKinds() {
        val rows = fixture()
        assertFailsWith<IllegalArgumentException> { parse(rows.filterNot { it.startsWith("EXAMPLE\t") }) }
        assertFailsWith<IllegalArgumentException> { parse(rows.filterNot { "\tSPOKEN\t" in it || "\tWRITTEN\t" in it }) }
        assertFailsWith<IllegalArgumentException> { parse(rows.filterNot { "\tPOSITIVE\t" in it || "\tSPOKEN\t" in it }) }
        assertFailsWith<IllegalArgumentException> { parse(rows.filterNot { "\tp2\t" in it }) }
        assertFailsWith<IllegalArgumentException> { parse(rows.filterNot { "\tt1\t" in it }) }
    }

    @Test fun scoringUsesOnlySubmittedValidOptionsAndCanSeparatePracticeFromTest() {
        val topic = parse().single()
        assertEquals(GrammarScore(0, 0, 4), grammarTopicScore(topic, emptyMap()))
        val answers = mapOf("p1" to 0, "p2" to 1, "t1" to 4, "t2" to 2, "obsolete" to 0)
        assertEquals(GrammarScore(2, 3, 4), grammarTopicScore(topic, answers))
        assertEquals(GrammarScore(2, 2, 2), grammarTopicScore(topic, answers, GrammarQuestionKind.PRACTICE))
        assertEquals(GrammarScore(0, 1, 2), grammarTopicScore(topic, answers, GrammarQuestionKind.TEST))
        assertTrue(grammarTopicScore(topic, answers, GrammarQuestionKind.PRACTICE).passed)
        assertFalse(grammarTopicScore(topic, answers).complete)
        val completed = answers + ("t1" to 2)
        assertTrue(grammarTopicScore(topic, completed).complete)
        assertFalse(grammarTopicScore(topic, completed).passed)
        assertTrue(grammarTopicScore(topic, completed + ("t2" to 3)).passed)
    }

    @Test fun coverageAuditDoesNotCountUnmappedTitlesOrLevelsAndReportsUnknownRelations() {
        val index = listOf(GrammarSyllabusReference(16, 1, "都1"), GrammarSyllabusReference(17, 1, "在、正在"), GrammarSyllabusReference(272, 4, "来得及/来不及"))
        val first = parse().single()
        val other = parse(fixture(272, 4, "来得及/来不及", "16")).single().copy(reviewStatus = GrammarReviewStatus.DRAFT)
        val audit = grammarCoverageAudit(index, listOf(first, other))
        assertTrue(audit.valid)
        assertFalse(audit.fullyAuthored)
        assertEquals(listOf(17), audit.missingSerials)
        assertEquals(GrammarBandCoverage(1, 2, 1, 1, 0), audit.bands[0])
        assertEquals(GrammarBandCoverage(4, 1, 1, 0, 0), audit.bands[3])
        val wrongTitle = first.copy(chineseTitle = "都")
        val wrongBand = other.copy(band = 3, relatedSerials = listOf(16, 999))
        val bad = grammarCoverageAudit(index, listOf(wrongTitle, wrongBand))
        assertFalse(bad.valid)
        assertEquals(listOf(16, 272), bad.invalidTopicSerials)
        assertEquals(listOf(16, 17, 272), bad.missingSerials)
        assertEquals(mapOf(272 to listOf(999)), bad.invalidRelatedSerials)
        assertEquals(0, bad.bands.sumOf { it.authored })
        assertFailsWith<IllegalArgumentException> { grammarCoverageAudit(index, listOf(first, first)) }
        assertFailsWith<IllegalArgumentException> { grammarCoverageAudit(index + index[0], listOf(first)) }
    }

    @Test fun bundledPacksMapExactlyToTheFullSyllabusAndValidateTrilingualExamples() {
        val assetRoot = sequenceOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        val packs = requireNotNull(assetRoot.listFiles { file -> file.isFile && file.name.startsWith("grammar-lessons-") && file.extension == "tsv" })
        assertTrue(packs.any { it.name == "grammar-lessons-hsk1.tsv" })
        assertTrue(packs.any { it.name == "grammar-lessons-hsk4.tsv" })
        assertTrue(packs.any { it.name == "grammar-lessons-hsk5.tsv" })
        val topics = mergeGrammarPacks(packs.map { parseGrammarPack(it.readText(Charsets.UTF_8)) })
        val index = File(assetRoot, "hsk2025/grammar.tsv").readLines(Charsets.UTF_8).drop(1).map { line ->
            val row = line.split('\t')
            GrammarSyllabusReference(row[0].toInt(), row[1].toInt(), row[2].ifBlank { row[5].ifBlank { row[4].ifBlank { row[3] } } })
        }
        val audit = grammarCoverageAudit(index, topics)
        assertEquals(listOf(70, 78, 96, 95, 70, 50, 134), audit.bands.map { it.required })
        assertTrue(audit.valid, "Invalid topic IDs: ${audit.invalidTopicSerials}, related: ${audit.invalidRelatedSerials}")
        assertEquals(topics.size, audit.bands.sumOf { it.authored })
        assertEquals(593 - topics.size, audit.missingSerials.size)
        assertTrue(audit.bands[0].authored > 0)
        assertTrue(audit.bands[3].authored > 0)

        fun aligned(triple: LessonTriple, context: String) {
            if (triple.hanzi.isBlank()) return
            val syllables = pinyinToneSyllables(triple.pinyin)
            // Pinyin is not semantically validated by syllable counts. Latin letters and Arabic
            // numerals may represent grammatical variables or transcription conventions, so only
            // assert the count for examples/prompts with wholly Chinese lexical content.
            if (triple.hanzi.any { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' }) return
            val hanziCount = triple.hanzi.count { it in '\u3400'..'\u9FFF' }
            val erhuaCount = syllables.count { it.plain.endsWith('r') && it.plain != "er" }
            assertEquals(hanziCount - erhuaCount, syllables.size, "$context: ${triple.hanzi} / ${triple.pinyin}")
            assertTrue(syllables.all { it.tone in 1..5 }, context)
        }
        topics.forEach { topic ->
            topic.examples.forEach { aligned(it.text, "Grammar ${topic.serial}, example ${it.id}") }
            topic.questions.forEach { aligned(it.prompt, "Grammar ${topic.serial}, question ${it.id}") }
        }
    }
}
