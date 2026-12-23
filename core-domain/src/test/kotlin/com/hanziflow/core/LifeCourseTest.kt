package com.hanziflow.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class LifeCourseTest {
    private val header = "situation_id\tcategory_ru\tsituation_title_ru\tlevel\ttext_id\tkind\ttext_title_ru\tline_order\tspeaker\thanzi\tpinyin\trussian"

    @Test fun bundledCourseHasAlignedPinyinAndToneSlots() {
        val asset = sequenceOf(
            File("../app/src/main/assets/life_course.tsv"),
            File("app/src/main/assets/life_course.tsv"),
        ).first { it.isFile }
        val course = parseLifeCourse(asset.readText(Charsets.UTF_8))
        assertTrue(course.size >= 27)
        assertEquals((1..7).toSet(), course.map { it.level }.toSet())
        assertEquals(course.size * 2, course.sumOf { it.texts.size })
        for (situation in course) {
            for (text in situation.texts) {
                assertTrue(text.lines.size >= (if (text.kind == LifeTextKind.DIALOGUE) 4 else 2), text.id)
                for (line in text.lines) {
                    val context = "${text.id}:${line.order} — ${line.hanzi}"
                    val guide = phraseToneGuide(line.pinyin)
                    val hanziCount = line.hanzi.count { it in '\u3400'..'\u9FFF' }
                    val erhua = guide.slots.count { it.syllable.plain.endsWith('r') && it.syllable.plain != "er" }
                    assertEquals(hanziCount - erhua, guide.slots.size, context)
                    assertTrue(guide.slots.all { it.syllable.plain.isNotBlank() && it.syllable.tone in 1..5 }, context)
                    assertTrue(guide.slots.all { (it.syllable.tone == 5) == it.contour.isEmpty() }, context)
                }
            }
        }
    }

    @Test fun parsesDialogueAndStory() {
        val course = parseLifeCourse(
            listOf(
                header,
                "cafe\tЕда\tВ кафе\t1\tcafe_dialogue\tDIALOGUE\tЗаказ\t1\tГость\t我要茶。\tWǒ yào chá.\tЯ хочу чай.",
                "cafe\tЕда\tВ кафе\t1\tcafe_dialogue\tDIALOGUE\tЗаказ\t2\tОфициант\t好的。\tHǎo de.\tХорошо.",
                "cafe\tЕда\tВ кафе\t1\tcafe_story\tSTORY\tОбед\t1\tРассказчик\t小王去吃饭。\tXiǎo Wáng qù chīfàn.\tСяо Ван пошёл поесть.",
                "cafe\tЕда\tВ кафе\t1\tcafe_story\tSTORY\tОбед\t2\tРассказчик\t他点了茶。\tTā diǎn le chá.\tОн заказал чай.",
            ).joinToString("\n")
        )
        assertEquals(1, course.size)
        assertEquals("В кафе", course.single().titleRu)
        assertEquals(setOf(LifeTextKind.DIALOGUE, LifeTextKind.STORY), course.single().texts.map { it.kind }.toSet())
        assertEquals("Wǒ yào chá.", course.single().texts.first().lines.first().pinyin)
    }

    @Test fun rejectsMissingStoryAndBrokenOrder() {
        val onlyDialogue = listOf(
            header,
            "cafe\tЕда\tВ кафе\t1\tcafe_dialogue\tDIALOGUE\tЗаказ\t1\tГость\t我要茶。\tWǒ yào chá.\tЯ хочу чай.",
            "cafe\tЕда\tВ кафе\t1\tcafe_dialogue\tDIALOGUE\tЗаказ\t2\tОфициант\t好的。\tHǎo de.\tХорошо.",
        ).joinToString("\n")
        assertFailsWith<IllegalArgumentException> { parseLifeCourse(onlyDialogue) }

        val brokenOrder = listOf(
            header,
            "cafe\tЕда\tВ кафе\t1\tcafe_dialogue\tDIALOGUE\tЗаказ\t2\tГость\t我要茶。\tWǒ yào chá.\tЯ хочу чай.",
            "cafe\tЕда\tВ кафе\t1\tcafe_dialogue\tDIALOGUE\tЗаказ\t3\tОфициант\t好的。\tHǎo de.\tХорошо.",
            "cafe\tЕда\tВ кафе\t1\tcafe_story\tSTORY\tОбед\t1\tРассказчик\t小王去吃饭。\tXiǎo Wáng qù chīfàn.\tСяо Ван пошёл поесть.",
            "cafe\tЕда\tВ кафе\t1\tcafe_story\tSTORY\tОбед\t2\tРассказчик\t他点了茶。\tTā diǎn le chá.\tОн заказал чай.",
        ).joinToString("\n")
        assertFailsWith<IllegalArgumentException> { parseLifeCourse(brokenOrder) }
    }

    @Test fun rejectsExtraDialogueAndTextIdReusedAcrossSituations() {
        val extraDialogue = listOf(
            header,
            "cafe\tЕда\tВ кафе\t1\tcafe_dialogue\tDIALOGUE\tЗаказ\t1\tГость\t我要茶。\tWǒ yào chá.\tЯ хочу чай.",
            "cafe\tЕда\tВ кафе\t1\tcafe_dialogue\tDIALOGUE\tЗаказ\t2\tОфициант\t好的。\tHǎo de.\tХорошо.",
            "cafe\tЕда\tВ кафе\t1\tcafe_dialogue_two\tDIALOGUE\tОплата\t1\tГость\t买单。\tMǎidān.\tСчёт, пожалуйста.",
            "cafe\tЕда\tВ кафе\t1\tcafe_dialogue_two\tDIALOGUE\tОплата\t2\tОфициант\t好的。\tHǎo de.\tХорошо.",
            "cafe\tЕда\tВ кафе\t1\tcafe_story\tSTORY\tОбед\t1\tРассказчик\t小王去吃饭。\tXiǎo Wáng qù chīfàn.\tСяо Ван пошёл поесть.",
            "cafe\tЕда\tВ кафе\t1\tcafe_story\tSTORY\tОбед\t2\tРассказчик\t他点了茶。\tTā diǎn le chá.\tОн заказал чай.",
        ).joinToString("\n")
        assertFailsWith<IllegalArgumentException> { parseLifeCourse(extraDialogue) }

        val reusedTextId = listOf(
            header,
            "cafe\tЕда\tВ кафе\t1\tshared_dialogue\tDIALOGUE\tЗаказ\t1\tГость\t我要茶。\tWǒ yào chá.\tЯ хочу чай.",
            "cafe\tЕда\tВ кафе\t1\tshared_dialogue\tDIALOGUE\tЗаказ\t2\tОфициант\t好的。\tHǎo de.\tХорошо.",
            "cafe\tЕда\tВ кафе\t1\tcafe_story\tSTORY\tОбед\t1\tРассказчик\t小王去吃饭。\tXiǎo Wáng qù chīfàn.\tСяо Ван пошёл поесть.",
            "cafe\tЕда\tВ кафе\t1\tcafe_story\tSTORY\tОбед\t2\tРассказчик\t他点了茶。\tTā diǎn le chá.\tОн заказал чай.",
            "shop\tПокупки\tВ магазине\t1\tshared_dialogue\tDIALOGUE\tПокупка\t1\tПокупатель\t多少钱？\tDuōshao qián?\tСколько стоит?",
            "shop\tПокупки\tВ магазине\t1\tshared_dialogue\tDIALOGUE\tПокупка\t2\tПродавец\t十块。\tShí kuài.\tДесять юаней.",
            "shop\tПокупки\tВ магазине\t1\tshop_story\tSTORY\tПокупка\t1\tРассказчик\t小李买水果。\tXiǎo Lǐ mǎi shuǐguǒ.\tСяо Ли покупает фрукты.",
            "shop\tПокупки\tВ магазине\t1\tshop_story\tSTORY\tПокупка\t2\tРассказчик\t他付了钱。\tTā fù le qián.\tОн заплатил.",
        ).joinToString("\n")
        assertFailsWith<IllegalArgumentException> { parseLifeCourse(reusedTextId) }
    }
}
