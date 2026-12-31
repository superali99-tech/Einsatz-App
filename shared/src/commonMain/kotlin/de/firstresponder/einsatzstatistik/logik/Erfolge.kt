package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.gleichWie
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/** Wofür es Abzeichen gibt. Bewusst nichts, was an einzelne Patienten erinnert. */
enum class ErfolgArt(val titel: String, val einzahl: String, val mehrzahl: String, val stufen: List<Int>) {
    EINSAETZE("Einsätze", "Einsatz", "Einsätze", listOf(1, 10, 25, 50, 100, 250, 500, 1000, 2500, 5000)),
    NACHT("Nachteule", "Nachteinsatz", "Nachteinsätze", listOf(1, 10, 25, 50, 100, 250, 500, 1000)),
    WOCHENENDE("Wochenende", "Einsatz am Wochenende", "Einsätze am Wochenende", listOf(1, 10, 25, 50, 100, 250, 500)),
    FEIERTAGE("Festtage", "Einsatz an Festtagen", "Einsätze an Festtagen", listOf(1, 3, 5, 10, 25)),
    STUNDEN("Dienststunden", "Dienststunde", "Dienststunden", listOf(24, 100, 250, 500, 1000, 2500, 5000)),
    KILOMETER("Unterwegs", "Kilometer", "Kilometer", listOf(100, 500, 1000, 2500, 5000, 10000)),
    ORTE("Ortskundig", "Ort", "verschiedene Orte", listOf(3, 5, 10, 25, 50)),
    KOLLEGEN("Teamgeist", "Kollege oder Kollegin", "Kolleginnen und Kollegen", listOf(3, 5, 10, 25, 50)),
    HUBSCHRAUBER("Luftrettung", "Einsatz mit Hubschrauber", "Einsätze mit Hubschrauber", listOf(1, 5, 10, 25, 50)),
    JAHRE("Treue", "Jahr mit Einsätzen", "Jahre mit Einsätzen", listOf(1, 2, 3, 5, 10, 15, 20, 25)),
    ;

    fun text(n: Int): String = "${zahlDeutsch(n)} ${if (n == 1) einzahl else mehrzahl}"
}

/** Erreichte Stufe eines Abzeichens; [datum] fehlt, wenn die Einsätze kein Datum haben. */
data class ErfolgStufe(val stufe: Int, val datum: LocalDate?)

data class Erfolg(val art: ErfolgArt, val wert: Int, val erreicht: List<ErfolgStufe>) {
    val naechste: Int? get() = art.stufen.getOrNull(erreicht.size)

    /** Fortschritt zur nächsten Stufe (0..1); 1, wenn alle erreicht sind. */
    val anteil: Float get() = naechste?.let { (wert.toFloat() / it).coerceIn(0f, 1f) } ?: 1f
}

/** Heiligabend, Weihnachten, Silvester und Neujahr. */
private fun LocalDate.istFesttag(): Boolean =
    (monatNummer == 12 && day in listOf(24, 25, 26, 31)) || (monatNummer == 1 && day == 1)

/**
 * Alle Abzeichen mit Stand und Fortschritt. Gezählt wird in zeitlicher Reihenfolge, damit jede
 * Stufe den Tag bekommt, an dem sie erreicht wurde. [ich] (eigener Name) zählt nicht als Kollege.
 */
fun erfolge(daten: AppDaten, ich: String?, jetzt: LocalDateTime): List<Erfolg> {
    val einsaetze = daten.einsaetze.filter { it.nummer.isNotBlank() }.nachZeit()

    fun zaehlen(art: ErfolgArt, schritte: Sequence<Pair<LocalDate?, Double>>): Erfolg {
        var summe = 0.0
        val erreicht = mutableListOf<ErfolgStufe>()
        for ((datum, plus) in schritte) {
            summe += plus
            while (erreicht.size < art.stufen.size && summe + 1e-6 >= art.stufen[erreicht.size]) {
                erreicht += ErfolgStufe(art.stufen[erreicht.size], datum)
            }
        }
        return Erfolg(art, (summe + 1e-6).toInt(), erreicht)
    }

    fun einsatz(art: ErfolgArt, passt: (Einsatz) -> Boolean) =
        zaehlen(art, einsaetze.asSequence().filter(passt).map { it.datumWert() to 1.0 })

    /** Zählt jeden Wert nur beim ersten Mal. */
    fun verschiedene(art: ErfolgArt, werte: (Einsatz) -> List<String>): Erfolg {
        val gesehen = HashSet<String>()
        return zaehlen(
            art,
            einsaetze.asSequence().flatMap { e ->
                werte(e).asSequence().map { it.trim().lowercase() }.filter { it.isNotEmpty() && gesehen.add(it) }.map { e.datumWert() to 1.0 }
            },
        )
    }

    return ErfolgArt.entries.map { art ->
        when (art) {
            ErfolgArt.EINSAETZE -> einsatz(art) { true }
            ErfolgArt.NACHT -> einsatz(art) { e -> e.alarmstunde()?.let { it >= 22 || it < 6 } ?: false }
            ErfolgArt.WOCHENENDE -> einsatz(art) { e -> (e.wochentag() ?: 0) >= 6 }
            ErfolgArt.FEIERTAGE -> einsatz(art) { e -> e.datumWert()?.istFesttag() ?: false }
            ErfolgArt.HUBSCHRAUBER -> einsatz(art) { e -> e.rth.isNotBlank() }
            ErfolgArt.KILOMETER -> zaehlen(art, einsaetze.asSequence().map { it.datumWert() to (it.kilometer ?: 0.0).coerceAtLeast(0.0) })
            ErfolgArt.ORTE -> verschiedene(art) { listOf(it.ort) }
            ErfolgArt.KOLLEGEN -> verschiedene(art) { e -> e.personen.filter { ich == null || !it.gleichWie(ich) } }
            ErfolgArt.JAHRE -> verschiedene(art) { e -> listOfNotNull(e.jahr()?.toString()) }
            ErfolgArt.STUNDEN -> zaehlen(
                art,
                daten.dienste.sortedBy { it.beginn }.asSequence().map { d ->
                    ((d.endeZeit() ?: d.beginnZeit())?.date) to (d.dauerMin(jetzt) ?: 0L).coerceAtLeast(0L) / 60.0
                },
            )
        }
    }
}

/** Stufen, die in [nachher] neu dazugekommen sind (für die Meldung nach dem Speichern). */
fun neueErfolge(vorher: List<Erfolg>, nachher: List<Erfolg>): List<Pair<ErfolgArt, Int>> {
    val alt = vorher.associate { it.art to it.erreicht.size }
    return nachher.mapNotNull { e ->
        if (e.erreicht.size > (alt[e.art] ?: 0)) e.art to e.erreicht.last().stufe else null
    }
}
