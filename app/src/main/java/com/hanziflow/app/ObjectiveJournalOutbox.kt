package com.hanziflow.app

import android.content.Context
import android.content.SharedPreferences
import com.hanziflow.core.ErrorJournalSource
import com.hanziflow.core.ObjectiveMistake
import org.json.JSONException
import org.json.JSONObject
import java.time.DateTimeException
import java.time.LocalDate

internal data class QueuedObjectiveMistake(val mistake: ObjectiveMistake, val day: LocalDate)

private const val journalPrefix = "objective-journal-v1/"
private const val maxJournalJsonLength = 48_000
private val journalPreferences = listOf("grammar_learning_v1", "structured_lessons_v1")

private fun journalKey(mistake: ObjectiveMistake): String =
    "$journalPrefix${mistake.source.name}/${mistake.itemId}/${mistake.attemptId}"

/** Stage with the same editor that saves the answer. The caller owns applying that editor. */
internal fun stageObjectiveMistakes(editor: SharedPreferences.Editor, mistakes: List<QueuedObjectiveMistake>) {
    for ((mistake, day) in mistakes) {
        val encoded = JSONObject()
            .put("source", mistake.source.name)
            .put("item", mistake.itemId)
            .put("attempt", mistake.attemptId)
            .put("context", mistake.context)
            .put("selected", mistake.selectedAnswer)
            .put("correct", mistake.correctAnswer)
            .put("explanation", mistake.explanation)
            .put("day", day.toString())
            .toString()
        editor.putString(journalKey(mistake), encoded)
    }
}

private data class StagedPreference(
    val preferences: SharedPreferences,
    val key: String,
    val original: String,
    val value: QueuedObjectiveMistake,
)

private fun JSONObject.requiredString(field: String): String =
    get(field) as? String ?: throw JSONException("Invalid journal field $field")

private fun decodeStagedMistake(raw: String): QueuedObjectiveMistake? {
    if (raw.length > maxJournalJsonLength) return null
    return try {
        val value = JSONObject(raw)
        QueuedObjectiveMistake(
            ObjectiveMistake(
                source = ErrorJournalSource.valueOf(value.requiredString("source")),
                itemId = value.requiredString("item"),
                attemptId = value.requiredString("attempt"),
                context = value.requiredString("context"),
                selectedAnswer = value.requiredString("selected"),
                correctAnswer = value.requiredString("correct"),
                explanation = value.requiredString("explanation"),
            ),
            LocalDate.parse(value.requiredString("day")),
        )
    } catch (_: JSONException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: DateTimeException) {
        null
    }
}

/** Drain only answer outboxes. Committed records can be replayed safely after an interrupted acknowledgment. */
internal fun flushObjectiveMistakes(context: Context, store: Store): Int {
    val staged = journalPreferences.flatMap { name ->
        val preferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)
        preferences.all.mapNotNull { (key, raw) ->
            if (!key.startsWith(journalPrefix) || raw !is String) return@mapNotNull null
            val value = decodeStagedMistake(raw) ?: return@mapNotNull null
            if (key != journalKey(value.mistake)) return@mapNotNull null
            StagedPreference(preferences, key, raw, value)
        }
    }
    var recorded = 0
    for ((day, batch) in staged.groupBy { it.value.day }.toSortedMap()) {
        recorded += store.recordMistakes(batch.map { it.value.mistake }, day)
        for ((preferences, entries) in batch.groupBy { it.preferences }) {
            val current = preferences.all
            val editor = preferences.edit()
            for (entry in entries) {
                if (current[entry.key] == entry.original) editor.remove(entry.key)
            }
            editor.apply()
        }
    }
    return recorded
}
