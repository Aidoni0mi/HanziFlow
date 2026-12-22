package com.hanziflow.core

import kotlin.random.Random

data class PracticeClock(
    val startWallMs: Long,
    val startElapsedMs: Long,
    val durationMs: Long,
    val bootCount: Int,
) {
    fun remainingMs(wallNow: Long, elapsedNow: Long, currentBoot: Int): Long {
        if (startWallMs <= 0 || startElapsedMs < 0 || elapsedNow < 0 || durationMs <= 0 ||
            bootCount < -1 || currentBoot < -1) return 0
        val known = bootCount >= 0 && currentBoot >= 0
        val spent = when {
            known && currentBoot < bootCount -> return 0
            known && currentBoot == bootCount -> {
                if (elapsedNow < startElapsedMs) return 0
                elapsedNow - startElapsedMs
            }
            wallNow < startWallMs -> return 0
            known || elapsedNow < startElapsedMs -> maxOf(wallNow - startWallMs, elapsedNow)
            else -> maxOf(wallNow - startWallMs, elapsedNow - startElapsedMs)
        }
        return (durationMs - spent).coerceAtLeast(0)
    }
}

data class ListeningScore(val total: Int, val correct: Int, val skipped: Int) {
    val wrong: Int get() = total - correct - skipped
}

/** Question IDs are local to passages. Persist the original indices even when choices are shuffled. */
fun ListeningPassage.keyOf(question: ListeningQuestion) = "$id/${question.id}"

data class TimedListening(
    val clock: PracticeClock,
    val passages: List<ListeningPassage>,
    val index: Int = 0,
    val choices: Map<String, Int> = emptyMap(),
) {
    val current get() = passages[index]
    val total get() = passages.sumOf { it.questions.size }

    fun choose(passageId: String, questionId: String, choice: Int, heard: Boolean, remainingMs: Long): TimedListening {
        if (!heard || remainingMs <= 0 || current.id != passageId) return this
        val question = current.questions.firstOrNull { it.id == questionId } ?: return this
        if (choice !in question.options.indices) return this
        return copy(choices = choices + (current.keyOf(question) to choice))
    }

    fun optionOrder(question: ListeningQuestion): List<Int> =
        question.options.indices.shuffled(Random(clock.startWallMs xor current.keyOf(question).hashCode().toLong()))

    fun score(kind: ListeningPassageKind? = null): ListeningScore {
        var total = 0
        var correct = 0
        var skipped = 0
        for (passage in passages) {
            if (kind != null && kind != passage.kind) continue
            for (question in passage.questions) {
                total++
                val choice = choices[passage.keyOf(question)]
                if (choice == null) skipped++ else if (choice == question.correctIndex) correct++
            }
        }
        return ListeningScore(total, correct, skipped)
    }

    // IDs in the bundled bank exclude delimiters. Refuse to regrade a changed key or transcript.
    fun encode(): String = listOf(
        clock.startWallMs, clock.startElapsedMs, clock.durationMs, clock.bootCount, index,
        passages.joinToString(",") { it.id },
        passages.joinToString(",") { it.toString().hashCode().toString() },
        choices.entries.joinToString(",") { "${it.key}=${it.value}" },
    ).joinToString("|")

    companion object {
        fun restore(value: String, bank: List<ListeningPassage>): TimedListening? = runCatching {
            val parts = value.split('|')
            require(parts.size == 8)
            val clock = PracticeClock(parts[0].toLong(), parts[1].toLong(), parts[2].toLong(), parts[3].toInt())
            require(clock.startWallMs > 0 && clock.startElapsedMs >= 0 && clock.bootCount >= -1)
            require(clock.durationMs in 1..86_400_000L)
            val index = parts[4].toInt()
            val byId = bank.associateBy { it.id }
            val passages = parts[5].split(',').map { byId.getValue(it) }
            require(index in passages.indices && passages.distinctBy { it.id }.size == passages.size)
            require(passages.all { it.band == passages.first().band })
            require(parts[6] == passages.joinToString(",") { it.toString().hashCode().toString() })
            val valid = passages.flatMap { p -> p.questions.map { p.keyOf(it) to it.options.indices } }.toMap()
            val answers = mutableMapOf<String, Int>()
            if (parts[7].isNotEmpty()) for (entry in parts[7].split(',')) {
                val key = entry.substringBefore('=')
                val option = entry.substringAfter('=').toInt()
                require(option in valid.getValue(key) && answers.put(key, option) == null)
            }
            TimedListening(clock, passages, index, answers)
        }.getOrNull()
    }
}
