package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
import de.firstresponder.einsatzstatistik.logik.aktionAnwenden
import de.firstresponder.einsatzstatistik.logik.einsatzMeldung
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import java.time.ZoneId
import java.time.ZonedDateTime

/** Inhalt der Benachrichtigung während eines Einsatzes und die Knöpfe darin. */
class LaufenderEinsatzTest {

    private val zone = TimeZone.of("Europe/Berlin")

    // 09.12.2026 ist ein Mittwoch.
    private val einsatz = Einsatz(
        datum = "2026-12-09",
        alarmzeit = "12:18",
        eigenesFahrzeug = "RTW 1",
        alarmierung = "ILS",
        stichwort = "Atemnot",
    )

    private fun laeuft(e: Einsatz = einsatz) = Entwurf(e, neu = true, laufend = true)

    @Test
    fun nurLaufendeNeueEinsaetzeBekommenEineBenachrichtigung() {
        assertNull(einsatzMeldung(null, zone))
        assertNull(einsatzMeldung(Entwurf(einsatz, neu = true, laufend = false), zone))
        // Nachträgliches Bearbeiten eines gespeicherten Einsatzes zählt nicht als laufend.
        assertNull(einsatzMeldung(Entwurf(einsatz, neu = false, laufend = true), zone))
    }

    @Test
    fun laufenderEinsatzZeigtDatumUhrzeitUndFahrzeug() {
        val m = einsatzMeldung(laeuft(), zone)!!
        assertFalse(m.beendet)
        assertEquals("Einsatz läuft · Atemnot", m.titel)
        assertEquals("Seit 12:18 · RTW 1", m.text)
        assertEquals(
            listOf("Mittwoch, 09.12.2026", "Alarm 12:18 · Status 3 – · Status 4 –", "Fahrzeug: RTW 1"),
            m.zeilen,
        )
        assertEquals(listOf(EinsatzAktion.STATUS3, EinsatzAktion.STATUS4, EinsatzAktion.ENDE), m.aktionen)
        // Die mitlaufende Uhr beginnt bei der Alarmzeit.
        assertEquals(ZonedDateTime.of(2026, 12, 9, 12, 18, 0, 0, ZoneId.of("Europe/Berlin")).toInstant().toEpochMilli(), m.beginnMillis)
    }

    @Test
    fun gesetzteStatusKnoepfeVerschwinden() {
        val m = einsatzMeldung(laeuft(einsatz.copy(status3 = "12:20")), zone)!!
        assertEquals(listOf(EinsatzAktion.STATUS4, EinsatzAktion.ENDE), m.aktionen)
        assertEquals("Alarm 12:18 · Status 3 12:20 · Status 4 –", m.zeilen[1])

        val beide = einsatzMeldung(laeuft(einsatz.copy(status3 = "12:20", status4 = "12:31")), zone)!!
        assertEquals(listOf(EinsatzAktion.ENDE), beide.aktionen)
    }

    @Test
    fun ohneStichwortDieAlarmierungUndOhneFahrzeugEinHinweis() {
        val m = einsatzMeldung(laeuft(einsatz.copy(stichwort = "", eigenesFahrzeug = "")), zone)!!
        assertEquals("Einsatz läuft · ILS", m.titel)
        assertEquals("Seit 12:18 · Fahrzeug noch offen", m.text)
        assertTrue("Fahrzeug: noch nicht gewählt" in m.zeilen)
        assertEquals("Seit 12:18", m.oeffentlicherText)

        val leer = einsatzMeldung(laeuft(Einsatz(datum = "2026-12-09")), zone)!!
        assertEquals("Einsatz läuft", leer.titel)
        assertEquals("Zum Anzeigen entsperren", leer.oeffentlicherText)
        assertNull(leer.beginnMillis)
    }

    @Test
    fun sperrbildschirmZeigtKeinStichwort() {
        val laufend = einsatzMeldung(laeuft(), zone)!!
        assertEquals("Einsatz läuft", laufend.oeffentlicherTitel)
        assertEquals("Seit 12:18 · RTW 1", laufend.oeffentlicherText)
        val beendet = einsatzMeldung(laeuft(einsatz.copy(ende = "13:07")), zone)!!
        for (m in listOf(laufend, beendet)) {
            assertFalse((m.oeffentlicherTitel + m.oeffentlicherText).contains("Atemnot"))
        }
    }

    @Test
    fun nachDemEndeVonBisMitDauer() {
        val e = einsatz.copy(status3 = "12:20", status4 = "12:31", ende = "13:07")
        val m = einsatzMeldung(laeuft(e), zone)!!
        assertTrue(m.beendet)
        assertEquals("Einsatz beendet · 49 min", m.titel)
        assertEquals("Mi 09.12.2026 · 12:18–13:07 · RTW 1", m.text)
        assertEquals(
            listOf(
                "Mittwoch, 09.12.2026",
                "Von 12:18 bis 13:07 (49 min)",
                "Fahrzeug: RTW 1",
                "Es fehlen noch: Einsatzart, Ort und Transport",
                "Noch nicht gespeichert – antippen zum Abschließen",
            ),
            m.zeilen,
        )
        assertEquals("Einsatz beendet", m.oeffentlicherTitel)
        assertEquals("Mi 09.12.2026 · 12:18–13:07", m.oeffentlicherText)
        assertTrue(m.aktionen.isEmpty())
        assertNull(m.beginnMillis)
    }

    @Test
    fun einsatzUeberMitternacht() {
        val m = einsatzMeldung(laeuft(einsatz.copy(alarmzeit = "23:40", ende = "00:25")), zone)!!
        assertEquals("Einsatz beendet · 45 min", m.titel)
        assertTrue("Von 23:40 bis 00:25 (45 min)" in m.zeilen)
    }

    @Test
    fun knopfSetztDieUhrzeitNurEinmal() {
        val a = aktionAnwenden(laeuft(), EinsatzAktion.STATUS3, LocalTime(12, 21, 42))
        assertEquals("12:21", a.einsatz.status3)
        // Zweites Antippen überschreibt nichts.
        assertSame(a, aktionAnwenden(a, EinsatzAktion.STATUS3, LocalTime(12, 30)))

        val b = aktionAnwenden(a, EinsatzAktion.ENDE, LocalTime(13, 5))
        assertEquals("13:05", b.einsatz.ende)
        assertEquals("", b.einsatz.status4)
        assertTrue(b.laufend)
        assertTrue(b.neu)
    }

    @Test
    fun knopfOhneLaufendenEinsatzAendertNichts() {
        val e = Entwurf(einsatz, neu = true, laufend = false)
        assertSame(e, aktionAnwenden(e, EinsatzAktion.ENDE, LocalTime(13, 0)))
    }

    @Test
    fun knoepfeUeberIhrenSchluesselFinden() {
        EinsatzAktion.entries.forEach { assertEquals(it, EinsatzAktion.aus(it.schluessel)) }
        assertNull(EinsatzAktion.aus("unbekannt"))
        assertNull(EinsatzAktion.aus(null))
    }
}
