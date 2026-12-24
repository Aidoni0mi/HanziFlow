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
        val expectedSizes = listOf(300,200,500,1000,1600,1800,5600)
        for (level in 1..7) {
            val labels = vocabulary.filter { it[1] == level.toString() }.associate { it[0].toInt() to it[2] }
            val glosses = russianGlosses(labels, read("ru-hsk$level"))
            assertEquals(expectedSizes[level-1], glosses.size)
            val query = mapOf(1 to "учиться", 4 to "качество", 5 to "подпис")[level] ?: continue
            val matches = glosses.filterValues { query in it.russianSearchKey() }.keys.map { labels[it] }
            assertTrue(mapOf(1 to "学习", 4 to "质量", 5 to "签字").getValue(level) in matches, matches.toString())
        }
    }
}
