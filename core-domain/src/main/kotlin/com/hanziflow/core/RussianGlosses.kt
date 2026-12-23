package com.hanziflow.core

import java.text.Normalizer

/** Labels include sense numbers. Matching only the displayed Hanzi merges homographs. */
fun russianGlosses(expected: Map<Int, String>, rows: List<List<String>>): Map<Int, String> {
    require(expected.isNotEmpty()) { "Unknown HSK band" }
    val result = HashMap<Int, String>(expected.size)
    for (row in rows) {
        require(row.size == 3) { "Expected serial, label and translation" }
        val serial = requireNotNull(row[0].toIntOrNull()) { "Invalid word serial" }
        require(expected[serial] == row[1]) { "Wrong band or label for $serial" }
        val gloss = row[2].trim()
        require(gloss.any { it in 'а'..'я' || it in 'А'..'Я' || it == 'ё' || it == 'Ё' }) {
            "Missing Russian gloss for $serial"
        }
        require(result.put(serial, gloss) == null) { "Duplicate Russian gloss for $serial" }
    }
    require(result.size == expected.size) { "Missing Russian glosses: ${expected.keys - result.keys}" }
    return result
}

// Preserve the spelling on the card. Normalizing all diacritics would also merge й and и.
fun String.russianSearchKey(): String = Normalizer.normalize(this, Normalizer.Form.NFC).lowercase().replace('ё', 'е')
