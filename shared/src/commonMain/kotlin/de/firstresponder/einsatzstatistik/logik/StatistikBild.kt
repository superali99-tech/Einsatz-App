package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.bericht.BerichtZeitraum
import de.firstresponder.einsatzstatistik.data.AppDaten
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/**
 * Was auf dem Bild zum Teilen steht: nur Zahlen. Keine Orte, Adressen, Namen, Stichwörter,
 * Einsatzarten oder Notizen – das Bild ist für WhatsApp und den Status gedacht.
 */
data class StatistikBild(
    val titel: String,
    val einsaetze: Int,
    /** Bis zu sechs Kennzahlen: Beschriftung und Wert. */
    val zahlen: List<Pair<String, String>>,
    /** Jahr: Einsätze je Monat; Monat: leer. */
    val jeMonat: List<Int>,
    val dateiname: String,
)

fun statistikBild(daten: AppDaten, zeitraum: BerichtZeitraum, jetzt: LocalDateTime): StatistikBild {
    val liste = daten.einsaetze.filter { it.nummer.isNotBlank() && zeitraum.umfasst(it) }
    val dienstMinuten = daten.dienste.sumOf { d ->
        val b = d.beginnZeit()?.date
        val drin = b != null && b.year == zeitraum.jahr && (zeitraum.monat == null || b.monatNummer == zeitraum.monat)
        if (drin) (d.dauerMin(jetzt) ?: 0L).coerceAtLeast(0L) else 0L
    }
    val nachts = liste.count { e -> e.alarmstunde()?.let { it >= 22 || it < 6 } ?: false }
    val wochenende = liste.count { (it.wochentag() ?: 0) >= 6 }
    val km = liste.sumOf { it.kilometer ?: 0.0 }
    val anfahrt = liste.mapNotNull { it.anfahrtMin() }
    val tage = liste.mapNotNull { it.datumWert() }.toSet().size
    return StatistikBild(
        titel = "Mein ${zeitraum.kurz}",
        einsaetze = liste.size,
        zahlen = buildList {
            if (dienstMinuten > 0) add("Dienststunden" to stundenText(dienstMinuten))
            if (tage > 0) add("Einsatztage" to zahlDeutsch(tage))
            if (nachts > 0) add("Nachts" to zahlDeutsch(nachts))
            if (wochenende > 0) add("Am Wochenende" to zahlDeutsch(wochenende))
            if (km >= 1) add("Kilometer" to zahlDeutsch(km, 0))
            if (anfahrt.isNotEmpty()) add("Ø Anfahrt" to "${zahlDeutsch(anfahrt.average(), 1)} min")
        },
        jeMonat = if (zeitraum.monat == null) (1..12).map { m -> liste.count { it.monat() == m } } else emptyList(),
        dateiname = "Einsatz-App_" + zeitraum.jahr + (zeitraum.monat?.let { "-" + it.toString().padStart(2, '0') } ?: "") + ".png",
    )
}

/** Einsätze je Tag – für den Jahreskalender. */
fun einsaetzeJeTag(daten: AppDaten): Map<LocalDate, Int> =
    daten.einsaetze.mapNotNull { it.datumWert() }.groupingBy { it }.eachCount()
