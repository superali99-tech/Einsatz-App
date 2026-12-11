package de.firstresponder.einsatzstatistik.logik

/**
 * Was sich aus dem Text einer Alarm-Benachrichtigung (z. B. DIVERA 24/7, Alamos) ablesen lässt.
 * Erkannt wird nur, was in den eigenen Listen steht – der Alarmtext selbst wird nicht gespeichert.
 */
data class AlarmErkennung(
    val alarmierung: String?,
    val stichwort: String?,
    val nummer: String?,
    /** Erste Uhrzeit im Text („14:32“), falls eine genannt ist. */
    val zeit: String? = null,
) {
    val leer: Boolean get() = alarmierung == null && stichwort == null && nummer == null && zeit == null
}

/**
 * Sucht im Alarmtext nach einer bekannten Alarmierungsart (z. B. „NOTF 11“), einem Stichwort aus
 * dem Katalog (z. B. „PKW VU“) und einer ausdrücklich genannten Einsatznummer. Bei mehreren Treffern
 * gewinnt der längste („NOTF 11 INF“ vor „NOTF 11“); Wortgrenzen verhindern, dass „NOTF 1“ in
 * „NOTF 11“ gefunden wird.
 */
fun alarmErkennen(text: String, alarmierungen: List<String>, stichworte: List<String>): AlarmErkennung {
    val t = text.replace(Regex("\\s+"), " ")
    return AlarmErkennung(
        alarmierung = laengsterTreffer(t, alarmierungen),
        stichwort = laengsterTreffer(t, stichworte),
        nummer = EINSATZNUMMER.find(t)?.groupValues?.get(1),
        zeit = UHRZEIT.find(t)?.let { "${it.groupValues[1].padStart(2, '0')}:${it.groupValues[2]}" },
    )
}

/** „14:32“, „7:05“ oder „14:32:10“ – aber nicht Teil eines Datums oder einer längeren Zahl. */
private val UHRZEIT = Regex("""(?<![\d:])([01]?\d|2[0-3]):([0-5]\d)(?::[0-5]\d)?(?![\d:])""")

/** „Einsatznummer: 2026004711“, „Einsatz-Nr. 4711“, „E-Nr 12345“ */
private val EINSATZNUMMER =
    Regex("""(?i)\b(?:einsatz\s*-?\s*(?:nummer|nr\.?)|e\s*-?\s*nr\.?)\s*[:#]?\s*(\d{4,15})\b""")

private fun laengsterTreffer(text: String, kandidaten: List<String>): String? =
    kandidaten
        .map { it.trim() }
        .filter { it.length >= 2 }
        .distinct()
        .sortedByDescending { it.length }
        .firstOrNull { k -> muster(k).containsMatchIn(text) }

private fun muster(begriff: String): Regex {
    val teile = begriff.split(Regex("\\s+")).filter { it.isNotEmpty() }.map { Regex.escape(it) }
    return Regex("(?i)(?<![\\p{L}\\p{N}])" + teile.joinToString("\\s*") + "(?![\\p{L}\\p{N}])")
}
