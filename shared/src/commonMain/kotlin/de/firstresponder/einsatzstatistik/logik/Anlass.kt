package de.firstresponder.einsatzstatistik.logik

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime

/*
 * Was von Datum und Uhrzeit abhängt: Neujahrs-Design, Begrüßung und Nachtdienst-Modus.
 */

/** Bis zu diesem Tag im Januar bleibt das Neujahrs-Design – danach sieht die App von selbst wieder normal aus. */
const val NEUJAHR_BIS_TAG = 15

/** Rund um Neujahr das Jahr, das gefeiert wird: an Silvester schon das neue, sonst bis zum 15. Januar. */
fun neujahr(heute: LocalDate): Int? = when {
    heute.monatNummer == 12 && heute.day == 31 -> heute.year + 1
    heute.monatNummer == 1 && heute.day <= NEUJAHR_BIS_TAG -> heute.year
    else -> null
}

/** „Guten Rutsch ins Jahr 2027!“ an Silvester, danach „Frohes neues Jahr 2027!“. */
fun neujahrsGruss(heute: LocalDate): String? = neujahr(heute)?.let { jahr ->
    if (jahr > heute.year) "Guten Rutsch ins Jahr $jahr!" else "Frohes neues Jahr $jahr!"
}

/** Begrüßung passend zur Uhrzeit (auch für den Nachtdienst). */
fun tagesGruss(zeit: LocalTime): String = when (zeit.hour) {
    in 5..10 -> "Guten Morgen"
    in 11..17 -> "Hallo"
    in 18..22 -> "Guten Abend"
    else -> "Gute Nachtschicht"
}

/** Liegt [jetzt] im Zeitraum von [von] bis [bis]? Geht auch über Mitternacht (21:00–06:00). Gleiche Zeiten: nie. */
fun inZeitspanne(jetzt: LocalTime, von: LocalTime, bis: LocalTime): Boolean = when {
    von == bis -> false
    von < bis -> jetzt >= von && jetzt < bis
    else -> jetzt >= von || jetzt < bis
}
