package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.Einsatz
import kotlinx.datetime.LocalDate

/** Ein Bestwert in der Statistik, z. B. „Schnellste Anfahrt · 2 min · Einsatz 0042, 05.12.2026“. */
data class Bestwert(val titel: String, val wert: String, val detail: String)

/**
 * Bestwerte der gewählten Einsätze: schnellstes Ausrücken, schnellste Anfahrt, längster Einsatz,
 * weiteste Anfahrt, meiste Einsätze an einem Tag und in einem Monat, längste Serie von Tagen mit
 * Einsatz. Fehlen die nötigen Angaben, entfällt der jeweilige Wert. Bei Gleichstand zählt der neueste.
 */
fun bestwerte(einsaetze: List<Einsatz>): List<Bestwert> {
    val liste = einsaetze.filter { it.nummer.isNotBlank() }.sortedByDescending { it.sortierSchluessel() }
    if (liste.isEmpty()) return emptyList()
    fun bezug(e: Einsatz) = "Einsatz ${e.nummer.trim()}" + (e.datumWert()?.let { ", ${it.alsDeutsch()}" } ?: "")
    val ergebnis = mutableListOf<Bestwert>()

    liste.filter { it.ausrueckenMin() != null }.minByOrNull { it.ausrueckenMin()!! }?.let {
        ergebnis += Bestwert("Schnellstes Ausrücken", "${it.ausrueckenMin()} min", bezug(it))
    }
    liste.filter { it.anfahrtMin() != null }.minByOrNull { it.anfahrtMin()!! }?.let {
        ergebnis += Bestwert("Schnellste Anfahrt", "${it.anfahrtMin()} min", bezug(it))
    }
    liste.filter { it.gesamtMin() != null }.maxByOrNull { it.gesamtMin()!! }?.let {
        ergebnis += Bestwert("Längster Einsatz", dauerText(it.gesamtMin()!!.toLong()), bezug(it))
    }
    liste.filter { (it.kilometer ?: 0.0) > 0.0 }.maxByOrNull { it.kilometer!! }?.let {
        ergebnis += Bestwert("Weiteste Anfahrt", "${zahlDeutsch(it.kilometer!!, 1)} km", bezug(it))
    }

    val tage = liste.mapNotNull { it.datumWert() }
    val jeTag = tage.groupingBy { it }.eachCount()
    jeTag.entries.maxWithOrNull(compareBy<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })?.let { (tag, n) ->
        if (n > 1) ergebnis += Bestwert("Meiste Einsätze an einem Tag", "$n Einsätze", "${WOCHENTAGE[tag.wochentagNummer - 1]}, ${tag.alsDeutsch()}")
    }
    val jeMonat = tage.groupingBy { it.year * 100 + it.monatNummer }.eachCount()
    jeMonat.entries.maxWithOrNull(compareBy<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })?.let { (schluessel, n) ->
        val monat = MONATE[schluessel % 100 - 1]
        ergebnis += Bestwert("Meiste Einsätze in einem Monat", if (n == 1) "1 Einsatz" else "$n Einsätze", "$monat ${schluessel / 100}")
    }
    serie(jeTag.keys)?.let { (von, bis, laenge) ->
        if (laenge > 1) ergebnis += Bestwert("Längste Serie", "$laenge Tage in Folge", "${von.alsDeutsch()} – ${bis.alsDeutsch()}")
    }
    return ergebnis
}

/** Längste Folge aufeinanderfolgender Tage: (erster Tag, letzter Tag, Anzahl); bei Gleichstand die neueste. */
private fun serie(tage: Set<LocalDate>): Triple<LocalDate, LocalDate, Int>? {
    if (tage.isEmpty()) return null
    val sortiert = tage.sorted()
    var best = Triple(sortiert[0], sortiert[0], 1)
    var start = sortiert[0]
    var laenge = 1
    for (i in 1 until sortiert.size) {
        if (sortiert[i - 1].plusTage(1) == sortiert[i]) {
            laenge++
        } else {
            start = sortiert[i]
            laenge = 1
        }
        if (laenge >= best.third) best = Triple(start, sortiert[i], laenge)
    }
    return best
}
