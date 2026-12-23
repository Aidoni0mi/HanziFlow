package com.hanziflow.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class RussianGlossesTest {
    @Test fun rejectsBadOrMissingRowsEvenWhenTheTotalLooksRight() {
        val labels = mapOf(1 to "生1", 2 to "生2")
        val first = listOf("1", "生1", "рождаться")
        val second = listOf("2", "生2", "сырой")
        assertEquals("сырой", russianGlosses(labels, listOf(second, first))[2])
        for (bad in listOf(first, listOf("2","生1","сырой"), listOf("3","生2","сырой"),
                listOf("2","生2"," "), listOf("2","生2","raw"), listOf("2","生2"))) {
            assertFailsWith<IllegalArgumentException> { russianGlosses(labels, listOf(first, bad)) }
        }
        assertFailsWith<IllegalArgumentException> { russianGlosses(labels, listOf(first)) }
    }

    @Test fun normalizesYoWithoutChangingShortI() {
        assertEquals("СЧЁТ".russianSearchKey(), "счет".russianSearchKey())
        assertEquals("счет", "сче\u0308т".russianSearchKey())
        assertNotEquals("мой".russianSearchKey(), "мои".russianSearchKey())
    }

    @Test fun findsRussianWordsAtAllFullyTranslatedLevels() {
        val assets = sequenceOf(File("../app/src/main/assets"), File("app/src/main/assets")).first { it.isDirectory }
        fun read(name: String) = File(assets,"hsk2025/$name.tsv").readLines().drop(1).map { it.split('\t') }
        val vocabulary = read("vocabulary")
        for ((level, size, query) in listOf(Triple(1,300,"учиться"), Triple(4,1000,"качество"), Triple(5,1600,"подпис"))) {
            val labels = vocabulary.filter { it[1] == level.toString() }.associate { it[0].toInt() to it[2] }
            val glosses = russianGlosses(labels, read("ru-hsk$level"))
            assertEquals(size, glosses.size)
            val matches = glosses.filterValues { query in it.russianSearchKey() }.keys.map { labels[it] }
            assertTrue(mapOf(1 to "学习", 4 to "质量", 5 to "签字").getValue(level) in matches, matches.toString())
        }
    }
}
