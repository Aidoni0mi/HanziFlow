package com.hanziflow.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PinyinToneTest {
    @Test fun prefersConsonantOnsetsButKeepsExplicitVowelBoundaries() {
        val words = "kěnéng fāng’àn píng'ān yuányīn yǒudiǎnr liánxì"
        assertEquals(
            listOf("kě", "néng", "fāng", "àn", "píng", "ān", "yuán", "yīn", "yǒu", "diǎnr", "lián", "xì"),
            pinyinToneSyllables(words).map { it.display }
        )
    }

    @Test fun parsesToneMarksAndPreservesUmlaut() {
        val syllables = pinyinToneSyllables("Nǐ hǎo! Wǒ jiào Lǜ.")
        assertEquals(listOf("ni", "hao", "wo", "jiao", "lü"), syllables.map { it.plain })
        assertEquals(listOf(3, 3, 3, 4, 4), syllables.map { it.tone })
        assertEquals("Nǐ", syllables.first().display)
    }

    @Test fun parsesNumericPinyinAndUmlautAliases() {
        val syllables = pinyinToneSyllables("nu:3 lv4 nüe4 ma0 de5 ni3hao3")
        assertEquals(
            listOf("nü", "lü", "nüe", "ma", "de", "ni", "hao"),
            syllables.map { it.plain },
        )
        assertEquals(listOf(3, 4, 4, 5, 5, 3, 3), syllables.map { it.tone })
    }

    @Test fun handlesCaseApostrophesHyphensAndPunctuation() {
        val syllables = pinyinToneSyllables("XI1'AN1, NÜ3-ER2; ma?")
        assertEquals(listOf("xi", "an", "nü", "er", "ma"), syllables.map { it.plain })
        assertEquals(listOf(1, 1, 3, 2, 5), syllables.map { it.tone })
    }

    @Test fun splitsSyllablesJoinedInsidePinyinWords() {
        val syllables = pinyinToneSyllables("shénme gāoxìng yìdiǎnr Xiǎoyǔ xué")
        assertEquals(
            listOf("shen", "me", "gao", "xing", "yi", "dianr", "xiao", "yu", "xue"),
            syllables.map { it.plain },
        )
        assertEquals(listOf(2, 5, 1, 4, 4, 3, 3, 3, 2), syllables.map { it.tone })
    }

    @Test fun keepsRAsTheNextInitialUnlessErhuaEndsTheWord() {
        val syllables = pinyinToneSyllables("lùrén fùzérén shōukuǎnrén shōujiànrén yìdiǎnr")
        assertEquals(
            listOf("lu", "ren", "fu", "ze", "ren", "shou", "kuan", "ren", "shou", "jian", "ren", "yi", "dianr"),
            syllables.map { it.plain },
        )
        assertEquals(listOf(4, 2, 4, 2, 2, 1, 3, 2, 1, 4, 2, 4, 3), syllables.map { it.tone })
    }

    @Test fun handlesSyllabicConsonantsAndCombiningMarks() {
        val syllables = pinyinToneSyllables("m̄ ḿ m̌ m̀, ń ň ǹ")
        assertEquals(List(7) { if (it < 4) "m" else "n" }, syllables.map { it.plain })
        assertEquals(listOf(1, 2, 3, 4, 2, 3, 4), syllables.map { it.tone })
    }

    @Test fun explicitSpellingControlsToneWithoutHiddenSandhi() {
        val syllables = pinyinToneSyllables("nǐ2 nǐ hǎo ní hǎo")
        assertEquals(listOf(2, 3, 3, 2, 3), syllables.map { it.tone })
    }

    @Test fun buildsDisplayOnlyReferenceWithNoNeutralToneHeight() {
        val guide = phraseToneGuide("shì shénme hǎo")
        val slots = guide.slots
        assertEquals(listOf(4, 2, 5, 3), slots.map { it.syllable.tone })
        assertEquals(0.0, slots.first().start, 0.0001)
        assertEquals(1.0, slots.last().end, 0.0001)
        assertTrue(slots.zipWithNext().all { (a, b) -> a.end == b.start })
        assertTrue(slots[0].contour.first().relativeSemitones > slots[0].contour.last().relativeSemitones)
        assertTrue(slots[1].contour.first().relativeSemitones < slots[1].contour.last().relativeSemitones)
        assertEquals(0.5, slots[2].start, 0.0001)
        assertEquals(0.75, slots[2].end, 0.0001)
        assertTrue(slots[2].contour.isEmpty())
        assertEquals(0.75, slots[3].contour.first().time, 0.0001)

        val neutral = phraseToneGuide("ma5").slots.single()
        assertEquals(5, neutral.syllable.tone)
        assertTrue(neutral.contour.isEmpty())
        assertTrue(phraseToneGuide("？！").slots.isEmpty())
    }

    @Test fun warnsAboutThirdToneRunsWithoutRetoningTheText() {
        val pair = phraseToneGuide("nǐ hǎo")
        assertEquals(listOf(3, 3), pair.slots.map { it.syllable.tone })
        assertEquals(2, pair.longestThirdToneRun)
        assertEquals(3, phraseToneGuide("hěn xiǎng mǎi").longestThirdToneRun)
        assertEquals(1, phraseToneGuide("nǐ, hǎo！wǒ").longestThirdToneRun)
        assertEquals(1, phraseToneGuide("ní hǎo").longestThirdToneRun)
        assertEquals(listOf(4, 3, 2, 4), phraseToneGuide("yìqǐ bú duì").slots.map { it.syllable.tone })
        assertEquals(listOf(3, 3), phraseToneGuide("nu:3 ni3").slots.map { it.syllable.tone })
    }
}
