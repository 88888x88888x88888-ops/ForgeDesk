package com.dimsotis.forgedesk.core.apps

import com.dimsotis.forgedesk.data.InstalledApp

/**
 * In-memory instant app search with:
 * - Prefix & substring matching
 * - RU <-> EN keyboard-layout swap (e.g. "ntktuhfv" finds "Телеграм")
 * - Cyrillic -> Latin phonetic transliteration (e.g. "ютуб" <-> "youtube")
 */
object AppSearchIndex {
    private val enToRuKeys = mapOf(
        'q' to 'й', 'w' to 'ц', 'e' to 'у', 'r' to 'к', 't' to 'е', 'y' to 'н',
        'u' to 'г', 'i' to 'ш', 'o' to 'щ', 'p' to 'з', '[' to 'х', ']' to 'ъ',
        'a' to 'ф', 's' to 'ы', 'd' to 'в', 'f' to 'а', 'g' to 'п', 'h' to 'р',
        'j' to 'о', 'k' to 'л', 'l' to 'д', ';' to 'ж', '\'' to 'э', 'z' to 'я',
        'x' to 'ч', 'c' to 'с', 'v' to 'м', 'b' to 'и', 'n' to 'т', 'm' to 'ь',
        ',' to 'б', '.' to 'ю',
    )
    private val ruToEnKeys = enToRuKeys.entries.associate { (k, v) -> v to k }

    private val cyrToLat = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e",
        'ё' to "e", 'ж' to "zh", 'з' to "z", 'и' to "i", 'й' to "y", 'к' to "k",
        'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r",
        'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "h", 'ц' to "ts",
        'ч' to "ch", 'ш' to "sh", 'щ' to "sch", 'ъ' to "", 'ы' to "y", 'ь' to "",
        'э' to "e", 'ю' to "yu", 'я' to "ya",
    )

    fun swapLayout(input: String): String = buildString(input.length) {
        for (ch in input.lowercase()) {
            append(enToRuKeys[ch] ?: ruToEnKeys[ch] ?: ch)
        }
    }

    fun transliterateRuToEn(input: String): String = buildString(input.length * 2) {
        for (ch in input.lowercase()) {
            append(cyrToLat[ch] ?: ch)
        }
    }

    fun normalize(input: String): String =
        input.trim().lowercase().replace(Regex("\\s+"), " ")

    fun search(apps: List<InstalledApp>, rawQuery: String): List<InstalledApp> {
        val q = normalize(rawQuery)
        if (q.isEmpty()) return apps

        val variants = linkedSetOf(
            q,
            swapLayout(q),
            transliterateRuToEn(q),
            transliterateRuToEn(swapLayout(q)),
        ).filter { it.isNotBlank() }

        return apps.mapNotNull { app ->
            val lbl = normalize(app.displayLabel)
            val sys = normalize(app.systemLabel)
            val pkg = normalize(app.packageName)
            val lblLat = transliterateRuToEn(lbl)
            val sysLat = transliterateRuToEn(sys)

            val candidates = listOf(lbl, sys, lblLat, sysLat, pkg)
            var bestScore = Int.MAX_VALUE
            for (v in variants) {
                for ((idx, field) in candidates.withIndex()) {
                    val base = idx * 10
                    when {
                        field == v -> bestScore = minOf(bestScore, base)
                        field.startsWith(v) -> bestScore = minOf(bestScore, base + 1)
                        field.contains(" $v") -> bestScore = minOf(bestScore, base + 2)
                        field.contains(v) -> bestScore = minOf(bestScore, base + 3)
                    }
                }
            }
            if (bestScore < Int.MAX_VALUE) bestScore to app else null
        }
            .sortedWith(compareBy({ it.first }, { it.second.displayLabel.lowercase() }))
            .map { it.second }
    }
}
