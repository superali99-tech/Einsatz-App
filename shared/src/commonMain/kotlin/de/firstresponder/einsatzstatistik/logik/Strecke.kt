package de.firstresponder.einsatzstatistik.logik

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/** Ein Standort vom GPS des Handys. [genauigkeit] in Metern, [zeit] in Millisekunden. */
data class GpsPunkt(val breite: Double, val laenge: Double, val genauigkeit: Double, val zeit: Long)

private const val ERDRADIUS_M = 6_371_000.0

/** Luftlinie zwischen zwei Punkten in Metern (Haversine). */
fun abstandMeter(a: GpsPunkt, b: GpsPunkt): Double {
    val p1 = a.breite * PI_180
    val p2 = b.breite * PI_180
    val dp = (b.breite - a.breite) * PI_180
    val dl = (b.laenge - a.laenge) * PI_180
    val h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
    return 2 * ERDRADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

private const val PI_180 = kotlin.math.PI / 180.0

/**
 * Misst die gefahrene Strecke aus einzelnen GPS-Punkten. Ungenaue Punkte (über [maxGenauigkeit] m)
 * und unmögliche Sprünge (schneller als [maxTempoMs] m/s) werden verworfen. Stillstand erzeugt keine
 * Strecke: Erst wenn man sich weiter als die Messungenauigkeit (mindestens [minSchritt] m) vom letzten
 * Ankerpunkt entfernt hat, zählt das Stück.
 */
class StreckenMesser(
    meterBisher: Double = 0.0,
    private val maxGenauigkeit: Double = 50.0,
    private val maxTempoMs: Double = 70.0,
    private val minSchritt: Double = 15.0,
) {
    var meter: Double = meterBisher
        private set
    private var anker: GpsPunkt? = null

    /** Nimmt einen Punkt auf; true, wenn er verwertet wurde. */
    fun punkt(p: GpsPunkt): Boolean {
        if (p.genauigkeit > maxGenauigkeit || p.genauigkeit < 0) return false
        val a = anker
        if (a == null) {
            anker = p
            return true
        }
        val d = abstandMeter(a, p)
        val sekunden = (p.zeit - a.zeit) / 1000.0
        if (sekunden > 0 && d / sekunden > maxTempoMs) return false
        if (d < max(minSchritt, max(a.genauigkeit, p.genauigkeit))) {
            // Genauerer Punkt am selben Ort ersetzt den Anker, ohne Strecke zu zählen.
            if (p.genauigkeit < a.genauigkeit) anker = p
            return true
        }
        meter += d
        anker = p
        return true
    }

    /** Kilometer mit einer Nachkommastelle (3 850 m → 3.9). */
    val kilometer: Double get() = (meter / 100.0).roundToLong() / 10.0
}

/**
 * Wählt aus der eigenen Ortsliste den Eintrag, der zu den Ortsnamen des Handys passt (Ortsteil,
 * Gemeinde …). „Musterstadt / Neudorf“ passt zu Neudorf und Musterstadt; bei Gleichstand gewinnt ein Eintrag,
 * der genau einem Namen entspricht. Null, wenn nichts passt.
 */
fun ortVorschlag(namen: List<String>, orte: List<String>): String? {
    val gesucht = namen.map { normOrt(it) }.filter { it.isNotEmpty() }.distinct()
    if (gesucht.isEmpty()) return null
    var bester: String? = null
    var besterWert = 0
    for (ort in orte) {
        val voll = normOrt(ort)
        if (voll.isEmpty()) continue
        val teile = ort.split('/', ',', '(', ')', '-').map { normOrt(it) }.filter { it.isNotEmpty() }.toSet() + voll
        val treffer = gesucht.count { it in teile }
        if (treffer == 0) continue
        val wert = treffer * 10 + (if (voll in gesucht) 5 else 0)
        if (wert > besterWert) {
            bester = ort
            besterWert = wert
        }
    }
    return bester
}

private fun normOrt(s: String): String = s.trim().lowercase().replace(Regex("\\s+"), " ")
