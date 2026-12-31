package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.abgleich.Datensaetze
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.CheckPunkt
import de.firstresponder.einsatzstatistik.data.Checkliste
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.EinsatzPaket
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.Nachweis
import de.firstresponder.einsatzstatistik.data.Verbrauch
import de.firstresponder.einsatzstatistik.logik.CHECKLISTEN_VORSCHLAEGE
import de.firstresponder.einsatzstatistik.logik.FristStatus
import de.firstresponder.einsatzstatistik.logik.abgeschlossen
import de.firstresponder.einsatzstatistik.logik.alsListe
import de.firstresponder.einsatzstatistik.logik.alsMillis
import de.firstresponder.einsatzstatistik.logik.aufgefuellt
import de.firstresponder.einsatzstatistik.logik.auffuellListe
import de.firstresponder.einsatzstatistik.logik.auffuellText
import de.firstresponder.einsatzstatistik.logik.faellige
import de.firstresponder.einsatzstatistik.logik.fristErinnerungen
import de.firstresponder.einsatzstatistik.logik.fristText
import de.firstresponder.einsatzstatistik.logik.kopieVon
import de.firstresponder.einsatzstatistik.logik.materialImJahr
import de.firstresponder.einsatzstatistik.logik.materialVorschlaege
import de.firstresponder.einsatzstatistik.logik.mitAlarmVonGestern
import de.firstresponder.einsatzstatistik.logik.nachFrist
import de.firstresponder.einsatzstatistik.logik.offeneDienstListen
import de.firstresponder.einsatzstatistik.logik.plusMaterial
import de.firstresponder.einsatzstatistik.logik.status
import de.firstresponder.einsatzstatistik.logik.stundenImJahr
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Material, Checklisten, Fortbildungen & Fristen (1.11.0). */
class Version111Test {

    private val heute = LocalDate(2026, 12, 10)
    private val a = Einsatz(id = "a", nummer = "1", datum = "2026-12-05", material = listOf(Verbrauch("Kompressen", 2), Verbrauch("AED-Pads")), geaendert = 5)
    private val b = Einsatz(id = "b", nummer = "2", datum = "2026-12-08", material = listOf(Verbrauch("kompressen", 3), Verbrauch("Pflaster", 1, aufgefuellt = true)), geaendert = 5)
    private val c = Einsatz(id = "c", nummer = "3", datum = "2025-12-08", material = listOf(Verbrauch("Pflaster", 9, aufgefuellt = true)), geaendert = 5)
    private val daten = AppDaten(einsaetze = listOf(a, b, c))

    // ------------------------------------------------------------------ Material

    @Test
    fun auffuellListeFasstGleichesZusammen() {
        val liste = auffuellListe(daten.einsaetze)
        assertEquals(listOf("kompressen" to 5, "AED-Pads" to 1), liste.map { it.name to it.menge }) // neueste zuerst
        assertEquals(listOf("b", "a"), liste[0].einsaetze.map { it.id })
        assertEquals("Bitte auffüllen:\n• 5 × kompressen\n• 1 × AED-Pads", auffuellText(liste))
        assertEquals(listOf("Kompressen" to 5, "AED-Pads" to 1, "Pflaster" to 1), materialImJahr(daten.einsaetze, 2026))
    }

    @Test
    fun aufgefuelltMarkiertNurDenArtikel() {
        val eins = daten.aufgefuellt("KOMPRESSEN", 99)
        assertEquals(listOf("AED-Pads"), auffuellListe(eins.einsaetze).map { it.name })
        assertEquals(listOf(99L, 99L, 5L), eins.einsaetze.map { it.geaendert })
        assertSame(c, eins.einsaetze[2])
        val alles = daten.aufgefuellt(null, 99)
        assertTrue(auffuellListe(alles.einsaetze).isEmpty())
        assertEquals(5, materialImJahr(alles.einsaetze, 2026).first().second) // der Verbrauch bleibt
    }

    @Test
    fun materialHinzufuegenUndVorschlagen() {
        val m = emptyList<Verbrauch>().plusMaterial(" Pflaster ").plusMaterial("pflaster", 2).plusMaterial("  ")
        assertEquals(listOf(Verbrauch("Pflaster", 3)), m)
        // Schon Aufgefülltes bleibt, wie es ist – Neues kommt extra dazu.
        assertEquals(2, listOf(Verbrauch("Pflaster", 1, aufgefuellt = true)).plusMaterial("Pflaster").size)
        assertEquals(Verbrauch.HOECHSTENS, listOf(Verbrauch("X", Verbrauch.HOECHSTENS)).plusMaterial("X").single().menge)
        val v = materialVorschlaege(daten.einsaetze, listOf(Verbrauch("Kompressen")), 5)
        assertEquals(5, v.size)
        assertEquals("Pflaster", v.first()) // am häufigsten benutzt, Kompressen sind schon da
        assertFalse(v.any { it.equals("Kompressen", ignoreCase = true) })
    }

    @Test
    fun materialBleibtPrivatUndWirdNichtKopiert() {
        val text = EinsatzPaket.schreiben("Max Mustermann", listOf(a), daten)
        assertFalse("AED-Pads" in text)
        assertTrue(EinsatzPaket.lesen(text).einsaetze.single().material.isEmpty())
        assertTrue(kopieVon(a, daten, heute).material.isEmpty())
    }

    // ------------------------------------------------------------------ Checklisten

    @Test
    fun abschliessenSetztZurueckUndMerktDenZeitpunkt() {
        var l = CHECKLISTEN_VORSCHLAEGE.first().alsListe()
        l = l.copy(punkte = l.punkte.map { it.copy(erledigt = true) }).abgeschlossen(1000)
        assertTrue(l.punkte.none { it.erledigt })
        assertEquals(listOf(1000L), l.verlauf)
        repeat(Checkliste.MAX_VERLAUF + 5) { l = l.abgeschlossen(2000L + it) }
        assertEquals(Checkliste.MAX_VERLAUF, l.verlauf.size)
        assertEquals(2000L + Checkliste.MAX_VERLAUF + 4, l.verlauf.first())
    }

    @Test
    fun dienstListeStehtAnBisSieErledigtIst() {
        val beginn = LocalDateTime(2026, 12, 10, 8, 0)
        val check = Checkliste(id = "x", name = "Fahrzeugcheck", punkte = listOf(CheckPunkt("Tank")), beiDienstbeginn = true)
        val andere = Checkliste(id = "y", name = "Desinfektion", punkte = listOf(CheckPunkt("Griffe")))
        val laeuft = AppDaten(checklisten = listOf(check, andere), dienste = listOf(Dienst(beginn = "2026-12-10T08:00")))
        assertEquals(listOf("x"), offeneDienstListen(laeuft).map { it.id })
        assertTrue(offeneDienstListen(laeuft.copy(dienste = emptyList())).isEmpty())
        fun erledigtUm(ms: Long) = laeuft.copy(checklisten = listOf(check.copy(verlauf = listOf(ms))))
        assertTrue(offeneDienstListen(erledigtUm(beginn.alsMillis() + 1)).isEmpty())
        assertTrue(offeneDienstListen(erledigtUm(beginn.alsMillis() - 30 * 60_000L)).isEmpty()) // kurz vorher zählt mit
        assertEquals(1, offeneDienstListen(erledigtUm(beginn.alsMillis() - 24 * 60 * 60_000L)).size)
    }

    // ------------------------------------------------------------------ Fristen

    private fun n(titel: String, bis: String, tage: Int = 30, datum: String = "", h: Double? = null) =
        Nachweis(id = titel, titel = titel, gueltigBis = bis, erinnerungTage = tage, datum = datum, stunden = h)

    @Test
    fun fristenStatusUndReihenfolge() {
        val alt = n("Alt", "2026-12-09")
        val heuteLetzter = n("Heute", "2026-12-10")
        val bald = n("Bald", "2027-01-09")
        val spaeter = n("Später", "2027-01-10")
        val ohne = n("Kurs", "", datum = "2026-05-01", h = 8.0)
        assertEquals(
            listOf(FristStatus.ABGELAUFEN, FristStatus.BALD, FristStatus.BALD, FristStatus.GUELTIG, FristStatus.OHNE_ABLAUF),
            listOf(alt, heuteLetzter, bald, spaeter, ohne).map { it.status(heute) },
        )
        // Ohne Erinnerung wird trotzdem in der letzten Woche gewarnt.
        assertEquals(FristStatus.BALD, n("X", "2026-12-17", Nachweis.OHNE_ERINNERUNG).status(heute))
        assertEquals(listOf(alt, heuteLetzter, bald, spaeter, ohne), listOf(ohne, spaeter, bald, heuteLetzter, alt).nachFrist())
        assertEquals(listOf(alt, heuteLetzter, bald), listOf(ohne, spaeter, bald, heuteLetzter, alt).faellige(heute))
        assertEquals("Gestern abgelaufen", fristText(alt, heute))
        assertEquals("Läuft heute ab", fristText(heuteLetzter, heute))
        assertEquals("Läuft in 30 Tagen ab", fristText(bald, heute))
        assertEquals("Gültig bis 01.06.2027", fristText(n("Y", "2027-06-01"), heute))
    }

    @Test
    fun fortbildungsstundenJeJahr() {
        val liste = listOf(n("A", "", datum = "2026-01-01", h = 8.0), n("B", "", datum = "2026-12-31", h = 1.5), n("C", "", datum = "2025-06-01", h = 30.0), n("D", "", h = 5.0))
        assertEquals(9.5, liste.stundenImJahr(2026), 0.001)
        assertEquals(30.0, liste.stundenImJahr(2025), 0.001)
    }

    @Test
    fun erinnerungenKommenRechtzeitigUndNurKuenftige() {
        val jetzt = LocalDateTime(2026, 12, 10, 9, 0)
        val e = fristErinnerungen(listOf(n("Karte", "2027-01-09"), n("Ohne", "2027-01-01", Nachweis.OHNE_ERINNERUNG), n("Kurs", "")), jetzt)
        // 30 Tage vorher ist genau jetzt (schon vorbei) → bleiben 7 Tage vorher und der letzte Tag.
        assertEquals(listOf(LocalDateTime(2027, 1, 2, 9, 0), LocalDateTime(2027, 1, 9, 9, 0)), e.map { it.am })
        assertEquals(listOf("Karte läuft in 7 Tagen ab", "Karte läuft heute ab"), e.map { it.titel })
        assertEquals(3, fristErinnerungen(listOf(n("Karte", "2027-01-09")), LocalDateTime(2026, 12, 10, 8, 59)).size)
        assertEquals(1, fristErinnerungen(listOf(n("Tag", "2027-01-09", 0)), jetzt).size)
        assertEquals(40, fristErinnerungen((1..30).map { n("N$it", "2027-05-09") }, jetzt).size)
    }

    // ------------------------------------------------------------------ Sprache

    @Test
    fun alarmKurzNachMitternachtWarGestern() {
        val e = Einsatz(datum = "2026-12-10", alarmzeit = "23:40")
        assertEquals("2026-12-09", e.mitAlarmVonGestern(LocalDateTime(2026, 12, 10, 0, 15)).datum)
        assertEquals("2026-12-10", e.mitAlarmVonGestern(LocalDateTime(2026, 12, 10, 23, 50)).datum)
        assertEquals("2026-12-10", e.mitAlarmVonGestern(LocalDateTime(2026, 12, 10, 12, 0)).datum) // zu weit weg
        assertEquals("2026-12-10", Einsatz(datum = "2026-12-10").mitAlarmVonGestern(LocalDateTime(2026, 12, 10, 0, 15)).datum)
    }

    // ------------------------------------------------------------------ Speichern und Abgleich

    private val voll = daten.copy(
        checklisten = listOf(Checkliste("l1", "Fahrzeugcheck", listOf(CheckPunkt("Tank", true), CheckPunkt("Funk")), true, listOf(20, 10), 1, 2)),
        nachweise = listOf(Nachweis("n1", "Führerschein-Kontrolle", "2026-06-01", 1.5, "2027-06-01", 60, "Notiz", 1, 2), Nachweis(id = "n2", titel = "Kurs", erstellt = 1, geaendert = 2)),
    )

    @Test
    fun backupBehaeltAlles() {
        assertEquals(voll, JsonFormat.lesen(JsonFormat.schreiben(voll)))
        // Ohne die neuen Daten steht auch nichts davon in der Datei.
        val leer = JsonFormat.schreiben(AppDaten(einsaetze = listOf(Einsatz(nummer = "1", datum = "2026-12-05"))))
        listOf("material", "checklisten", "nachweise").forEach { assertFalse(it, "\"$it\"" in leer) }
    }

    @Test
    fun abgleichKenntDieNeuenDatensaetze() {
        val saetze = Datensaetze.alle(voll)
        assertTrue(setOf("checkliste:l1", "nachweis:n1", "nachweis:n2").all { it in saetze })
        assertEquals(2L, Datensaetze.eigeneZeit("checkliste:l1", saetze.getValue("checkliste:l1")))
        assertTrue(Datensaetze.loeschbar("nachweis:n1"))
        assertFalse(Datensaetze.loeschbar("ziele"))
        val leer = Datensaetze.uebernehmen(AppDaten(), saetze)
        assertEquals(voll.checklisten, leer.checklisten)
        assertEquals(voll.nachweise, leer.nachweise)
        assertEquals(voll.einsaetze.map { it.material }, leer.einsaetze.sortedBy { it.id }.map { it.material })
        val ohne = Datensaetze.uebernehmen(voll, mapOf("checkliste:l1" to null, "nachweis:n1" to null))
        assertTrue(ohne.checklisten.isEmpty())
        assertEquals(listOf("n2"), ohne.nachweise.map { it.id })
    }

    @Test
    fun kaputteDatenWerdenUebergangen() {
        val d = JsonFormat.lesen(
            JsonFormat.schreiben(voll)
                .replace("\"menge\":2", "\"menge\":-2")
                .replace("\"titel\":\"Kurs\"", "\"titel\":\" \"")
                .replace("\"erinnerungTage\":60", "\"erinnerungTage\":9999"),
        )
        assertEquals(listOf("AED-Pads"), d.einsaetze[0].material.map { it.name })
        assertEquals(listOf(Nachweis.MAX_ERINNERUNG), d.nachweise.map { it.erinnerungTage })
        assertNull(JsonFormat.checklisteAus(kotlinx.serialization.json.JsonObject(emptyMap())))
    }
}
