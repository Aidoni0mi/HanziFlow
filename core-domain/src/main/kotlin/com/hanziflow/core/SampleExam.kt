package com.hanziflow.core

enum class SampleForm(val asset: String, val label: String) {
    A("sample_exam.tsv", "Вариант А"),
    B("sample_exam_b.tsv", "Вариант Б");

    // A must retain the preference key used in 0.10, including for active timers.
    fun storageKey(level: Int): String {
        require(level in 1..7)
        return when (this) {
            A -> "band$level"
            B -> "band${level}_b"
        }
    }
}

data class SampleItem(
    val level: Int, val id: String, val listening: Boolean, val text: String,
    val question: String, val choices: List<String>, val answer: Int, val explanation: String
)

fun parseSampleBank(data: String): Map<Int, List<SampleItem>> {
    val lines = data.lineSequence().filter { it.isNotBlank() }.iterator()
    require(lines.hasNext() && lines.next() == "HANZIFLOW_SAMPLE_1")
    val items = lines.asSequence().map { line ->
        val r = line.split('\t')
        require(r.size == 8 && r.none { it.isBlank() }) { "Invalid sample row: ${r.first()}" }
        val choices = r[5].split('|')
        require(choices.size in 2..4 && choices.distinct().size == choices.size && choices.none { it.isBlank() })
        require(r[2] in setOf("L","R") && r[6].toInt() in choices.indices)
        require(r[7].any { it in 'а'..'я' })
        SampleItem(r[0].toInt(), r[1], r[2]=="L", r[3], r[4], choices, r[6].toInt(), r[7])
    }.toList()
    require(items.distinctBy { it.id }.size == items.size)
    return items.groupBy { it.level }.also { bank ->
        require(bank.keys == (1..7).toSet())
        require(bank.values.all { it.size == 8 && it.count { q -> q.listening } == 2 })
    }
}

data class SampleAttempt(
    val level: Int, val clock: PracticeClock, val choices: Map<String,Int> = emptyMap(),
    val index: Int = 0, val submitted: Boolean = false
) {
    fun choose(item: SampleItem, choice: Int, remainingMs: Long): SampleAttempt {
        if (submitted || remainingMs <= 0 || item.level != level || choice !in item.choices.indices) return this
        return copy(choices = choices + (item.id to choice))
    }
    fun score(items: List<SampleItem>) = items.count { it.level == level && choices[it.id] == it.answer }

    /** No answer key can be inferred from this list until the timed form is closed. */
    fun reviewItems(items: List<SampleItem>): List<SampleItem> =
        if (!submitted) emptyList()
        else items.filter { it.level == level && choices[it.id] != it.answer }

    fun encode() = listOf(level,clock.startWallMs,clock.startElapsedMs,clock.durationMs,clock.bootCount,index,
        submitted,choices.entries.joinToString(",") { "${it.key}:${it.value}" }).joinToString("|")

    companion object {
        fun restore(raw: String?, bank: Map<Int,List<SampleItem>>): SampleAttempt? = runCatching {
            val p = requireNotNull(raw).split('|')
            require(p.size == 8)
            val level = p[0].toInt()
            val items = bank.getValue(level)
            val clock = PracticeClock(p[1].toLong(),p[2].toLong(),p[3].toLong(),p[4].toInt())
            require(clock.durationMs in 1..3_600_000L && p[5].toInt() in items.indices)
            val choices = mutableMapOf<String,Int>()
            if (p[7].isNotEmpty()) for (pair in p[7].split(',')) {
                val id = pair.substringBefore(':')
                val choice = pair.substringAfter(':').toInt()
                require(choice in items.single { it.id == id }.choices.indices && choices.put(id,choice)==null)
            }
            SampleAttempt(level,clock,choices,p[5].toInt(),p[6].toBooleanStrict())
        }.getOrNull()
    }
}
