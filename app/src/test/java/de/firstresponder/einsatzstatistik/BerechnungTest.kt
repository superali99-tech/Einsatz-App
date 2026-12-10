package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.logik.alarmstunde
import de.firstresponder.einsatzstatistik.logik.anfahrtMin
import de.firstresponder.einsatzstatistik.logik.ausrueckenMin
import de.firstresponder.einsatzstatistik.logik.datumAusText
import de.firstresponder.einsatzstatistik.logik.gesamtMin
import de.firstresponder.einsatzstatistik.logik.isoJahr
import de.firstresponder.einsatzstatistik.logik.jahr
import de.firstresponder.einsatzstatistik.logik.kw
import de.firstresponder.einsatzstatistik.logik.minutenZwischen
import de.firstresponder.einsatzstatistik.logik.monat
import de.firstresponder.einsatzstatistik.logik.naechsteEinsatznummer
import de.firstresponder.einsatzstatistik.logik.prozentDeutsch
import de.firstresponder.einsatzstatistik.logik.qualifikation
import de.firstresponder.einsatzstatistik.logik.wochenart
import de.firstresponder.einsatzstatistik.logik.wochentag
import de.firstresponder.einsatzstatistik.logik.zahlAusText
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.logik.zahlEingabe
import de.firstresponder.einsatzstatistik.logik.zeitAus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/** Prüft die Nachbildung der Excel-Formeln aus der Tabelle "EinsatzLog". */
class BerechnungTest {

    @Test
    fun minutenWieRestFormelUeberMitternacht() {
        // =REST(Ende-Alarm;1)*1440
        assertEquals(20, minutenZwischen("23:50", "00:10"))
        assertEquals(0, minutenZwischen("08:00", "08:00"))
        assertEquals(75, minutenZwischen("7:05", "8:20"))
        assertEquals(1439, minutenZwischen("00:01", "00:00"))
        assertNull(minutenZwischen("", "08:00"))
        assertNull(minutenZwischen("08:00", ""))
        assertNull(minutenZwischen("25:00", "08:00"))
    }

    @Test
    fun zeitEingabenWerdenErkannt() {
        assertEquals(LocalTime.of(7, 5), zeitAus("7:05"))
        assertEquals(LocalTime.of(7, 5), zeitAus("07.05"))
        assertEquals(LocalTime.of(7, 5), zeitAus(" 07:05:30 "))
        assertNull(zeitAus("7"))
        assertNull(zeitAus("24:00"))
        assertNull(zeitAus("12:60"))
    }

    @Test
    fun datumAusDeutschemText() {
        assertEquals(LocalDate.of(2026, 12, 10), datumAusText("10.12.2026"))
        assertEquals(LocalDate.of(2026, 3, 4), datumAusText("4.3.2026"))
        assertEquals(LocalDate.of(2026, 3, 4), datumAusText("2026-03-04"))
        assertNull(datumAusText("31.02.2026"))
    }

    @Test
    fun berechneteSpaltenEinesEinsatzes() {
        val e = Einsatz(
            nummer = "7",
            datum = "2026-03-14",
            alarmzeit = "23:58",
            status3 = "00:01",
            status4 = "00:09",
            ende = "00:52",
        )
        assertEquals(3, e.ausrueckenMin())
        assertEquals(8, e.anfahrtMin())
        assertEquals(54, e.gesamtMin())
        assertEquals(23, e.alarmstunde())
        assertEquals(2026, e.jahr())
        assertEquals(3, e.monat())
        assertEquals(11, e.kw())
        assertEquals("Ungerade", e.wochenart())
        assertEquals(6, e.wochentag()) // Samstag, WOCHENTAG(...;2)
    }

    @Test
    fun kalenderwocheAmJahreswechsel() {
        val silvester = Einsatz(nummer = "1", datum = "2026-12-31")
        assertEquals(2026, silvester.jahr())
        assertEquals(2026, silvester.isoJahr())
        assertEquals(53, silvester.kw())

        val neujahr = Einsatz(nummer = "2", datum = "2027-01-01")
        assertEquals(2027, neujahr.jahr())
        assertEquals(2026, neujahr.isoJahr())
        assertEquals(53, neujahr.kw())
        assertEquals("Ungerade", neujahr.wochenart())

        val ersteWoche = Einsatz(nummer = "3", datum = "2027-01-04")
        assertEquals(2027, ersteWoche.isoJahr())
        assertEquals(1, ersteWoche.kw())
        assertEquals(1, ersteWoche.wochentag()) // Montag

        assertEquals(7, Einsatz(datum = "2026-12-13").wochentag()) // Sonntag
        assertNull(Einsatz(datum = "").kw())
    }

    @Test
    fun qualifikationWirdAusDerBesatzungNachgeschlagen() {
        val quali = mapOf("Anna" to "Notfallsanitäter", "Ben" to "")
        val e = Einsatz(person1 = "Anna", person2 = "Ben", person3 = "Dora")
        assertEquals("Notfallsanitäter", e.qualifikation(0, quali))
        assertEquals("", e.qualifikation(1, quali))
        assertEquals("", e.qualifikation(2, quali))
        assertEquals("", e.qualifikation(3, quali))
    }

    @Test
    fun naechsteEinsatznummer() {
        assertEquals("1", naechsteEinsatznummer(emptyList()))
        assertEquals("0042", naechsteEinsatznummer(listOf(Einsatz(nummer = "0041", datum = "2026-01-01"))))
        assertEquals("2026-010", naechsteEinsatznummer(listOf(Einsatz(nummer = "2026-009", datum = "2026-01-01"))))
        assertEquals("100", naechsteEinsatznummer(listOf(Einsatz(nummer = "99", datum = "2026-01-01"))))
        // Ausgangspunkt ist der zeitlich letzte Einsatz; vergebene Nummern werden übersprungen.
        val liste = listOf(
            Einsatz(nummer = "5", datum = "2026-01-01"),
            Einsatz(nummer = "6", datum = "2026-02-01"),
            Einsatz(nummer = "7", datum = "2025-01-01"),
        )
        assertEquals("8", naechsteEinsatznummer(liste))
        assertEquals("", naechsteEinsatznummer(listOf(Einsatz(nummer = "ohne Zahl", datum = "2026-01-01"))))
    }

    @Test
    fun deutscheZahlen() {
        assertEquals("1.234,5", zahlDeutsch(1234.5))
        assertEquals("12", zahlDeutsch(12.0))
        assertEquals("0,3", zahlDeutsch(0.25))
        assertEquals("1.234", zahlDeutsch(1234))
        assertEquals("45,7 %", prozentDeutsch(0.4567))
        assertEquals("", prozentDeutsch(null))
        assertEquals(1234.5, zahlAusText("1.234,5")!!, 1e-9)
        assertEquals(12.5, zahlAusText("12.5")!!, 1e-9)
        assertEquals(12.5, zahlAusText("12,5")!!, 1e-9)
        assertNull(zahlAusText("abc"))
        assertNull(zahlAusText(""))
        assertEquals("1234,5", zahlEingabe(1234.5))
        assertEquals("12", zahlEingabe(12.0))
    }
}
