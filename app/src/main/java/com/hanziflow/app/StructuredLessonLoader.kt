package com.hanziflow.app

import android.content.Context
import com.hanziflow.core.LessonVocabulary
import com.hanziflow.core.StructuredLesson
import com.hanziflow.core.parseStructuredLessons
import com.hanziflow.core.pinyinToneSyllables

fun readStructuredLessons(context: Context): List<StructuredLesson> =
    context.assets.open("structured_lessons.tsv").bufferedReader(Charsets.UTF_8).use {
        parseStructuredLessons(it.readText())
    }

internal fun matchingLessonVocabulary(vocabulary: LessonVocabulary, entry: SyllabusWord): Boolean {
    fun reading(text: String) = pinyinToneSyllables(text).map { it.plain to it.tone }
    val expected = reading(entry.word.pinyin)
    return vocabulary.serial == entry.serial && vocabulary.expression.hanzi == entry.word.simplified &&
        expected.isNotEmpty() && reading(vocabulary.expression.pinyin) == expected
}

fun invalidLessonReferences(lesson: StructuredLesson, curriculum: Curriculum): List<String> = buildList {
    for (vocabulary in lesson.vocabulary) {
        val entry = curriculum.byId["hsk25-${vocabulary.serial}"]
        if (entry == null || entry.band > lesson.band || !matchingLessonVocabulary(vocabulary, entry)) {
            add("Слово №${vocabulary.serial}: ${vocabulary.expression.hanzi}")
        }
    }
    for (grammar in lesson.grammar) {
        if (curriculum.grammar.none { it.serial == grammar.serial && it.band <= lesson.band && it.content == grammar.pattern.hanzi }) {
            add("Грамматика №${grammar.serial}")
        }
    }
}
