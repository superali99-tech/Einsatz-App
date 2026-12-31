package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.logik.gefiltert
import de.firstresponder.einsatzstatistik.logik.inZeitspanne
import de.firstresponder.einsatzstatistik.logik.monatsFilter
import de.firstresponder.einsatzstatistik.logik.neujahr
import de.firstresponder.einsatzstatistik.logik.neujahrsGruss
import de.firstresponder.einsatzstatistik.logik.startZahlen
import de.firstresponder.einsatzstatistik.logik.tagesGruss
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Startseite, Neujahrs-Design und Nachtdienst-Modus (1.9.0). */
class Version19Test {

    @Test
    fun neujahrNurRundUmDenJahreswechsel() {
        assertNull(neujahr(LocalDate(2026, 12, 30)))
        assertEquals("Guten Rutsch ins Jahr 2027!", neujahrsGruss(LocalDate(2026, 12, 31)))
        assertEquals("Frohes neues Jahr 2027!", neujahrsGruss(LocalDate(2027, 1, 1)))
        assertEquals(2027, neujahr(LocalDate(2027, 1, 15)))
        assertNull(neujahr(LocalDate(2027, 1, 16)))
        // Nächstes Jahr geht es von selbst weiter.
        assertEquals("Frohes neues Jahr 2028!", neujahrsGruss(LocalDate(2028, 1, 2)))
    }

    @Test
    fun zeitspanneGehtUeberMitternacht() {
        val von = LocalTime(21, 0)
        val bis = LocalTime(6, 0)
        assertTrue(inZeitspanne(LocalTime(21, 0), von, bis))
        assertTrue(inZeitspanne(LocalTime(0, 0), von, bis))
        assertTrue(inZeitspanne(LocalTime(5, 59), von, bis))
        assertFalse(inZeitspanne(LocalTime(6, 0), von, bis))
        assertFalse(inZeitspanne(LocalTime(20, 59), von, bis))
        // Am selben Tag und gleiche Zeiten
        assertTrue(inZeitspanne(LocalTime(12, 0), LocalTime(8, 0), LocalTime(16, 0)))
        assertFalse(inZeitspanne(LocalTime(16, 0), LocalTime(8, 0), LocalTime(16, 0)))
        assertFalse(inZeitspanne(LocalTime(8, 0), von, von))
    }

    @Test
    fun begruessungZurUhrzeit() {
        assertEquals("Gute Nachtschicht", tagesGruss(LocalTime(3, 0)))
        assertEquals("Guten Morgen", tagesGruss(LocalTime(5, 0)))
        assertEquals("Hallo", tagesGruss(LocalTime(11, 0)))
        assertEquals("Guten Abend", tagesGruss(LocalTime(18, 0)))
        assertEquals("Gute Nachtschicht", tagesGruss(LocalTime(23, 0)))
    }

    private fun e(datum: String, vollstaendig: Boolean = true, alarm: String = "10:00") = if (vollstaendig) {
        Einsatz(
            nummer = "1", datum = datum, alarmzeit = alarm, status3 = "10:02", status4 = "10:08", ende = "10:50",
            alarmierung = "ILS", einsatzart = "Internistisch", ort = "Musterstadt", transport = "Nein", stichwort = "Atemnot",
        )
    } else {
        Einsatz(nummer = "2", datum = datum, alarmzeit = alarm)
    }

    @Test
    fun startZahlenImJanuarZaehlenDenVorjahresmonat() {
        val daten = AppDaten(
            einsaetze = listOf(
                e("2026-01-03"), e("2026-01-20"), e("2026-12-05"), e("2026-12-31", vollstaendig = false),
                e("2027-01-02"), e("2027-01-04", alarm = "11:00"), e("", vollstaendig = false),
            ),
            dienste = listOf(
                Dienst(beginn = "2026-12-31T18:00", ende = "2027-01-01T06:00"), // zählt zum Dezember
                Dienst(beginn = "2027-01-03T18:00", ende = "2027-01-04T06:30"),
                Dienst(beginn = "2027-01-05T08:00"), // läuft seit 2 Stunden
            ),
        )
        val z = startZahlen(daten, LocalDateTime(2027, 1, 5, 10, 0))
        assertEquals(2, z.einsaetzeMonat)
        assertEquals(2, z.einsaetzeVormonat)
        assertEquals(2, z.einsaetzeJahr)
        assertEquals(1, z.einsaetzeVorjahrBisHeute)
        assertEquals(12 * 60L + 30 + 120, z.dienstMinutenMonat)
        assertEquals(1, z.unvollstaendig)
        assertEquals(6.0, z.anfahrtMittel!!, 0.001)
        assertEquals("2027-01-04", z.letzter?.datum)
    }

    @Test
    fun startZahlenOhneDaten() {
        val z = startZahlen(AppDaten(), LocalDateTime(2027, 1, 1, 0, 0))
        assertEquals(0, z.einsaetzeMonat)
        assertEquals(0L, z.dienstMinutenMonat)
        assertNull(z.anfahrtMittel)
        assertNull(z.letzter)
    }

    @Test
    fun monatsfilterZeigtGenauDieEinsaetzeDerKachel() {
        val daten = AppDaten(einsaetze = listOf(e("2026-11-30"), e("2026-12-01"), e("2026-12-31"), e("2027-01-01"), e("2028-02-29")))
        assertEquals(2, daten.einsaetze.gefiltert(monatsFilter(LocalDate(2026, 12, 9))).size)
        assertEquals("2028-02-29", monatsFilter(LocalDate(2028, 2, 3)).bis)
        assertEquals(startZahlen(daten, LocalDateTime(2026, 12, 9, 8, 0)).einsaetzeMonat, daten.einsaetze.gefiltert(monatsFilter(LocalDate(2026, 12, 9))).size)
    }
}
