package com.hanziflow.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hanziflow.core.*

internal fun grammarReviewId(serial: Int): String = "grammar25-$serial"

internal data class GrammarContent(
    val topics: Map<Int, GrammarTopic>,
    val coverage: GrammarCoverageAudit,
)

/** Validate every bundled authored topic against the same attributed syllabus used by the index. */
internal fun readGrammarContent(context: Context): GrammarContent {
    val files = context.assets.list("").orEmpty().filter { it.startsWith("grammar-lessons-") && it.endsWith(".tsv") }.sorted()
    require(files.isNotEmpty()) { "Не найден учебный пакет грамматики" }
    val topics = mergeGrammarPacks(files.map { path ->
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { parseGrammarPack(it.readText()) }
    })
    val syllabus = context.assets.open("hsk2025/grammar.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
        lines.drop(1).filter { it.isNotBlank() }.map { line ->
            val f = line.split('\t')
            require(f.size == 6)
            val title = f[2].ifBlank { f[5].ifBlank { f[4].ifBlank { f[3] } } }
            GrammarSyllabusReference(f[0].toInt(), f[1].toInt(), title)
        }.toList()
    }
    require(syllabus.size == 593)
    val coverage = grammarCoverageAudit(syllabus, topics)
    require(coverage.valid) { "Несогласованные ссылки учебного пакета грамматики" }
    return GrammarContent(topics.associateBy { it.serial }, coverage)
}

internal data class GrammarStudyProgress(
    val favorite: Boolean = false,
    val readExplanation: Boolean = false,
    val answers: Map<String, Int> = emptyMap(),
    val submitted: Boolean = false,
    val bestTestCorrect: Int = 0,
    val attempts: Int = 0,
    val practiceAttempt: Long = 0,
)

/** Device-private state only. Stable topic/question identifiers survive app upgrades. */
internal class GrammarProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("grammar_learning_v1", Context.MODE_PRIVATE)
    var state by mutableStateOf<Map<Int, GrammarStudyProgress>>(emptyMap())
        private set

    private fun key(serial: Int, suffix: String) = "$serial.$suffix"
    fun restore(topics: Collection<GrammarTopic>) {
        state = topics.associate { topic ->
            val s = topic.serial
            val answers = topic.questions.mapNotNull { q ->
                val answer = runCatching { prefs.getInt(key(s, "answer.${q.id}"), -1) }.getOrDefault(-1)
                if (answer in q.options.indices) q.id to answer else null
            }.toMap()
            val test = grammarTopicScore(topic, answers, GrammarQuestionKind.TEST)
            s to GrammarStudyProgress(
                favorite = runCatching { prefs.getBoolean(key(s,"favorite"), false) }.getOrDefault(false),
                readExplanation = runCatching { prefs.getBoolean(key(s,"read"), false) }.getOrDefault(false),
                answers = answers,
                submitted = test.complete && runCatching { prefs.getBoolean(key(s,"submitted"), false) }.getOrDefault(false),
                bestTestCorrect = runCatching { prefs.getInt(key(s,"best"), 0) }.getOrDefault(0).coerceIn(0, test.total),
                attempts = runCatching { prefs.getInt(key(s,"attempts"), 0) }.getOrDefault(0).coerceAtLeast(0),
                practiceAttempt = runCatching { prefs.getLong(key(s,"practiceAttempt"), 0L) }.getOrDefault(0L).coerceAtLeast(0L),
            )
        }
    }

    fun get(serial: Int): GrammarStudyProgress = state[serial] ?: GrammarStudyProgress()

    fun save(topic: GrammarTopic, progress: GrammarStudyProgress, journal: List<QueuedObjectiveMistake> = emptyList()) {
        val s = topic.serial
        val editor = prefs.edit()
        topic.questions.forEach { q ->
            val value = progress.answers[q.id]
            if (value != null && value in q.options.indices) editor.putInt(key(s,"answer.${q.id}"), value)
            else editor.remove(key(s,"answer.${q.id}"))
        }
        stageObjectiveMistakes(editor, journal)
        editor.putBoolean(key(s,"favorite"), progress.favorite)
            .putBoolean(key(s,"read"), progress.readExplanation)
            .putBoolean(key(s,"submitted"), progress.submitted)
            .putInt(key(s,"best"), progress.bestTestCorrect)
            .putInt(key(s,"attempts"), progress.attempts)
            .putLong(key(s,"practiceAttempt"), progress.practiceAttempt).apply()
        state = state + (s to progress)
    }
}
