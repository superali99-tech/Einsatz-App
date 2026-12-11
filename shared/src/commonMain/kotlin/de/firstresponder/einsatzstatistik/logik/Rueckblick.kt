package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.gleichWie
import kotlinx.datetime.LocalDate

// ------------------------------------------------------------------ Vergleich mit dem Vorjahr

/** Eine Kennzahl dieses und des Vorjahres. */
data class Vergleichswert(
    val titel: String,
    val jetzt: Double?,
    val vorher: Double?,
    val einheit: String,
    val nachkomma: Int,
)

/**
 * Gleicher Zeitraum wie im Vorjahr: Beim laufenden Jahr zählt der 1. Januar bis heute gegen
 * dieselben Tage im Vorjahr ([stichtag]); bei vergangenen Jahren das ganze Jahr.
 */
data class Vorjahresvergleich(
    val jahr: Int,
    val stichtag: LocalDate?,
    val werte: List<Vergleichswert>,
    /** Einsätze aufsummiert je Monat; im laufenden Jahr nur bis zum aktuellen Monat. */
    val kumuliert: List<Int>,
    val kumuliertVorjahr: List<Int>,
)

fun vorjahresvergleich(einsaetze: List<Einsatz>, jahr: Int, heute: LocalDate): Vorjahresvergleich {
    val stichtag = if (jahr == heute.year) heute else null
    fun imZeitraum(d: LocalDate): Boolean =
        stichtag == null || d.monatNummer < stichtag.monatNummer ||
            (d.monatNummer == stichtag.monatNummer && d.day <= stichtag.day)

    val jetzt = mutableListOf<Einsatz>()
    val vorher = mutableListOf<Einsatz>()
    val monate = IntArray(12)
    val monateVorher = IntArray(12)
    for (e in einsaetze) {
        if (e.nummer.isBlank()) continue
        val d = e.datumWert() ?: continue
        when (d.year) {
            jahr -> {
                monate[d.monatNummer - 1]++
                if (imZeitraum(d)) jetzt += e
            }
            jahr - 1 -> {
                monateVorher[d.monatNummer - 1]++
                if (imZeitraum(d)) vorher += e
            }
        }
    }
    fun mittel(l: List<Einsatz>, f: (Einsatz) -> Int?): Double? = l.mapNotNull(f).takeIf { it.isNotEmpty() }?.average()
    val werte = listOf(
        Vergleichswert("Einsätze", jetzt.size.toDouble(), vorher.size.toDouble(), "", 0),
        Vergleichswert("Ø Ausrücken", mittel(jetzt) { it.ausrueckenMin() }, mittel(vorher) { it.ausrueckenMin() }, "min", 1),
        Vergleichswert("Ø Anfahrt", mittel(jetzt) { it.anfahrtMin() }, mittel(vorher) { it.anfahrtMin() }, "min", 1),
        Vergleichswert("Ø Einsatzdauer", mittel(jetzt) { it.gesamtMin() }, mittel(vorher) { it.gesamtMin() }, "min", 0),
        Vergleichswert("Kilometer", jetzt.sumOf { it.kilometer ?: 0.0 }, vorher.sumOf { it.kilometer ?: 0.0 }, "km", 1),
    )
    val bisMonat = stichtag?.monatNummer ?: 12
    return Vorjahresvergleich(
        jahr = jahr,
        stichtag = stichtag,
        werte = werte,
        kumuliert = aufsummiert(monate).take(bisMonat),
        kumuliertVorjahr = aufsummiert(monateVorher),
    )
}

private fun aufsummiert(werte: IntArray): List<Int> {
    var summe = 0
    return werte.map { summe += it; summe }
}

/** Veränderung als Text mit Pfeil und Vorzeichen, z. B. „↑ +12 %“, „↓ −1,5 min“ oder „= gleich“. */
fun veraenderung(w: Vergleichswert): String? {
    val a = w.jetzt ?: return null
    val b = w.vorher ?: return null
    val diff = a - b
    val schwelle = if (w.nachkomma == 0) 0.5 else 0.05
    if (kotlin.math.abs(diff) < schwelle) return "= gleich"
    val pfeil = if (diff > 0) "↑" else "↓"
    val vorzeichen = if (diff > 0) "+" else "−"
    return if (w.einheit.isEmpty() || w.einheit == "km") {
        // Anzahlen und Kilometer: Prozent, wenn es ein Vorjahr gibt; sonst die Differenz
        if (b > 0) "$pfeil $vorzeichen${zahlDeutsch(kotlin.math.abs(diff) / b * 100, 0)} %"
        else "$pfeil $vorzeichen${zahlDeutsch(kotlin.math.abs(diff), w.nachkomma)}${if (w.einheit.isEmpty()) "" else " ${w.einheit}"}"
    } else {
        "$pfeil $vorzeichen${zahlDeutsch(kotlin.math.abs(diff), 1)} ${w.einheit}"
    }
}

// ------------------------------------------------------------------ Einsatz-Uhr

/** Einsätze je Alarmstunde für die gewählten Wochentage (1 = Montag … 7 = Sonntag; leer = alle). */
fun stundenFuer(matrix: List<IntArray>, tage: Set<Int>): IntArray =
    IntArray(24) { h -> (1..7).filter { tage.isEmpty() || it in tage }.sumOf { matrix[h][it - 1] } }

/** Tag (6 bis 22 Uhr) und Nacht (22 bis 6 Uhr). */
fun tagUndNacht(stunden: IntArray): Pair<Int, Int> {
    val tag = (6 until 22).sumOf { stunden[it] }
    return tag to (stunden.sum() - tag)
}

/** Werktage (Mo–Fr) und Wochenende (Sa, So) aus der Matrix [stunde][wochentag-1]. */
fun werktagUndWochenende(matrix: List<IntArray>): Pair<Int, Int> {
    var werktag = 0
    var wochenende = 0
    for (h in 0..23) for (t in 0..6) if (t < 5) werktag += matrix[h][t] else wochenende += matrix[h][t]
    return werktag to wochenende
}

// ------------------------------------------------------------------ Jahresrückblick

/** Ein Blatt im Jahresrückblick: große Zahl oder kurze Rangliste. */
data class RueckblickSeite(
    val ueberschrift: String,
    val gross: String,
    val text: String,
    val liste: List<Pair<String, String>> = emptyList(),
)

/**
 * Jahresrückblick zum Durchwischen: Einsätze und Stunden, stärkster Monat und Tag, Tageszeit,
 * häufigste Stichwörter und Orte, mit wem man am meisten unterwegs war, Bestwerte.
 * [ich] (eigener Name) zählt nicht bei „unterwegs mit“.
 */
fun jahresrueckblick(daten: AppDaten, jahr: Int, ich: String?): List<RueckblickSeite> {
    val liste = daten.einsaetze.filter { it.nummer.isNotBlank() && it.jahr() == jahr }
    if (liste.isEmpty()) return emptyList()
    val vorjahr = daten.einsaetze.count { it.nummer.isNotBlank() && it.jahr() == jahr - 1 }
    val seiten = mutableListOf<RueckblickSeite>()

    val minuten = liste.mapNotNull { it.gesamtMin() }.sum()
    val km = liste.sumOf { it.kilometer ?: 0.0 }
    val tage = liste.mapNotNull { it.datumWert() }.toSet().size
    seiten += RueckblickSeite(
        "Dein Jahr $jahr",
        zahlDeutsch(liste.size),
        buildString {
            append(if (liste.size == 1) "Einsatz" else "Einsätze")
            append(" an ${zahlDeutsch(tage)} ${if (tage == 1) "Tag" else "Tagen"}")
            if (vorjahr > 0) {
                val diff = liste.size - vorjahr
                append(
                    when {
                        diff > 0 -> " – $diff mehr als ${jahr - 1}"
                        diff < 0 -> " – ${-diff} weniger als ${jahr - 1}"
                        else -> " – genauso viele wie ${jahr - 1}"
                    },
                )
            }
        },
        listOfNotNull(
            if (minuten > 0) "Im Einsatz" to dauerText(minuten.toLong()) else null,
            if (km > 0) "Gefahren" to "${zahlDeutsch(km, 0)} km" else null,
            liste.count { it.sonderrechte.gleichWie("Ja") }.takeIf { it > 0 }?.let { "Mit Sonderrechten" to zahlDeutsch(it) },
            liste.count { it.transport.gleichWie("Ja") }.takeIf { it > 0 }?.let { "Mit Transport" to zahlDeutsch(it) },
        ),
    )

    val jeMonat = IntArray(12)
    liste.forEach { e -> e.monat()?.let { jeMonat[it - 1]++ } }
    val besterMonat = jeMonat.indices.maxByOrNull { jeMonat[it] }!!
    val jeTag = liste.mapNotNull { it.datumWert() }.groupingBy { it }.eachCount()
    val besterTag = jeTag.entries.maxWithOrNull(compareBy<Map.Entry<LocalDate, Int>> { it.value }.thenBy { it.key })
    seiten += RueckblickSeite(
        "Stärkster Monat",
        MONATE[besterMonat],
        "${zahlDeutsch(jeMonat[besterMonat])} ${if (jeMonat[besterMonat] == 1) "Einsatz" else "Einsätze"}",
        buildList {
            MONATE_KURZ.forEachIndexed { i, m -> if (jeMonat[i] > 0) add(m to zahlDeutsch(jeMonat[i])) }
            if (besterTag != null && besterTag.value > 1) {
                add("Meiste an einem Tag" to "${besterTag.value} am ${besterTag.key.alsDeutsch()}")
            }
        },
    )

    val stunden = IntArray(24)
    val wochentage = IntArray(7)
    liste.forEach { e ->
        e.alarmstunde()?.let { stunden[it]++ }
        e.wochentag()?.let { wochentage[it - 1]++ }
    }
    if (stunden.sum() > 0) {
        val (tag, nacht) = tagUndNacht(stunden)
        val spitze = stunden.indices.maxByOrNull { stunden[it] }!!
        val besterWochentag = wochentage.indices.maxByOrNull { wochentage[it] }!!
        seiten += RueckblickSeite(
            "Wann es losging",
            "$spitze–${(spitze + 1) % 24} Uhr",
            "die häufigste Alarmzeit",
            listOf(
                "Tagsüber (6–22 Uhr)" to zahlDeutsch(tag),
                "Nachts (22–6 Uhr)" to zahlDeutsch(nacht),
                "Häufigster Wochentag" to WOCHENTAGE[besterWochentag],
            ),
        )
    }

    fun rangliste(werte: List<String>, n: Int = 5): List<Pair<String, String>> =
        werte.map { it.trim() }.filter { it.isNotEmpty() }
            .groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key.lowercase() })
            .take(n).map { it.key to zahlDeutsch(it.value) }

    val stichworte = rangliste(liste.map { it.stichwort })
    if (stichworte.isNotEmpty()) {
        seiten += RueckblickSeite("Häufigste Stichwörter", stichworte.first().first, "${stichworte.first().second}-mal", stichworte)
    }
    val orte = rangliste(liste.map { it.ort })
    if (orte.isNotEmpty()) {
        seiten += RueckblickSeite("Häufigste Orte", orte.first().first, "${orte.first().second}-mal", orte)
    }
    val kollegen = rangliste(liste.flatMap { e -> e.personen.filter { p -> ich == null || !p.gleichWie(ich) }.toSet() })
    if (kollegen.isNotEmpty()) {
        seiten += RueckblickSeite("Am meisten unterwegs mit", kollegen.first().first, "${kollegen.first().second} gemeinsame Einsätze", kollegen)
    }
    val best = bestwerte(liste)
    if (best.isNotEmpty()) {
        seiten += RueckblickSeite("Deine Bestwerte", best.first().wert, best.first().titel, best.drop(1).map { it.titel to it.wert })
    }
    return seiten
}
