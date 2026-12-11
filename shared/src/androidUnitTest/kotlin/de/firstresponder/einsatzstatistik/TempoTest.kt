package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.bericht.Bericht
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.excel.ExcelExport
import de.firstresponder.einsatzstatistik.logik.EinsatzFilter
import de.firstresponder.einsatzstatistik.logik.Sortierung
import de.firstresponder.einsatzstatistik.logik.Statistik
import de.firstresponder.einsatzstatistik.logik.bestwerte
import de.firstresponder.einsatzstatistik.logik.datenPruefen
import de.firstresponder.einsatzstatistik.logik.gefiltert
import de.firstresponder.einsatzstatistik.logik.haeufigste
import de.firstresponder.einsatzstatistik.logik.jahresrueckblick
import de.firstresponder.einsatzstatistik.logik.vorjahresvergleich
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Auch mit sehr vielen Einsätzen (hier 5.000 – mehr als zehn Jahre Ehrenamt) bleiben Statistik,
 * Daten-Check, Sortieren, Filtern und Speichern schnell. Die Grenzen sind großzügig: Sie sollen nur
 * auffangen, wenn etwas aus Versehen quadratisch langsam wird.
 */
class TempoTest {

    @Test
    fun grosseListeBleibtSchnell() {
        val d = Beispieldaten.erzeugen(anzahl = 5000)
        assertEquals(5000, d.einsaetze.size)
        val heute = LocalDate(2026, 12, 9)
        val zeiten = linkedMapOf<String, Long>()

        fun messen(name: String, grenzeMs: Long, block: () -> Any?) {
            block() // aufwärmen
            val start = System.nanoTime()
            block()
            val ms = (System.nanoTime() - start) / 1_000_000
            zeiten[name] = ms
            assertTrue("$name dauerte $ms ms (erlaubt: $grenzeMs ms)", ms <= grenzeMs)
        }

        messen("Statistik", 2_000) { Statistik.auswerten(d.einsaetze, d) }
        messen("Zeitvergleich", 1_000) { Statistik.zeitvergleich(d.einsaetze, heute) }
        messen("Vorjahr", 1_000) { vorjahresvergleich(d.einsaetze, 2026, heute) }
        messen("Bestwerte", 1_000) { bestwerte(d.einsaetze) }
        messen("Rückblick", 1_000) { jahresrueckblick(d, 2026, null) }
        messen("Daten-Check", 2_000) { datenPruefen(d, heute) }
        messen("Sortieren", 1_000) { Sortierung.entries.forEach { it.sortieren(d.einsaetze) } }
        messen("Filtern", 500) { d.einsaetze.gefiltert(EinsatzFilter(ort = Beispieldaten.ORTE[0], nurUnvollstaendig = true)) }
        messen("Häufigste", 500) { haeufigste(d.einsaetze) { listOf(it.ort) } }
        messen("Speichern", 3_000) { JsonFormat.lesen(JsonFormat.schreiben(d)) }
        messen("Excel", 8_000) { ExcelExport.schreiben(d) }
        messen("Bericht", 8_000) { Bericht.erstellen(d, Bericht.zeitraeume(d, heute).first(), "Test", heute) }

        println("Tempo mit ${d.einsaetze.size} Einsätzen: " + zeiten.entries.joinToString { "${it.key} ${it.value} ms" })
    }
}
