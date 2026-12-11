package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.GpsStand
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.excel.ExcelExport
import de.firstresponder.einsatzstatistik.excel.ExcelImport
import de.firstresponder.einsatzstatistik.logik.AlarmErkennung
import de.firstresponder.einsatzstatistik.logik.GpsPunkt
import de.firstresponder.einsatzstatistik.logik.StreckenMesser
import de.firstresponder.einsatzstatistik.logik.Vorbelegung
import de.firstresponder.einsatzstatistik.logik.abstandMeter
import de.firstresponder.einsatzstatistik.logik.adresseAus
import de.firstresponder.einsatzstatistik.logik.alarmErkennen
import de.firstresponder.einsatzstatistik.logik.alsIsoMinute
import de.firstresponder.einsatzstatistik.logik.aufzaehlung
import de.firstresponder.einsatzstatistik.logik.ausMinutenIndex
import de.firstresponder.einsatzstatistik.logik.bestwerte
import de.firstresponder.einsatzstatistik.logik.dauerMin
import de.firstresponder.einsatzstatistik.logik.dauerText
import de.firstresponder.einsatzstatistik.logik.dienstAuswertung
import de.firstresponder.einsatzstatistik.logik.einsatzJetzt
import de.firstresponder.einsatzstatistik.logik.erinnerungInMinuten
import de.firstresponder.einsatzstatistik.logik.erinnerungNoetig
import de.firstresponder.einsatzstatistik.logik.erinnerungText
import de.firstresponder.einsatzstatistik.logik.erinnerungTitel
import de.firstresponder.einsatzstatistik.logik.fehlendeAngaben
import de.firstresponder.einsatzstatistik.logik.gpsAbschliessen
import de.firstresponder.einsatzstatistik.logik.gpsAbschlussNoetig
import de.firstresponder.einsatzstatistik.logik.gpsKilometer
import de.firstresponder.einsatzstatistik.logik.gpsMessen
import de.firstresponder.einsatzstatistik.logik.gpsZwischenstand
import de.firstresponder.einsatzstatistik.logik.kalenderTermin
import de.firstresponder.einsatzstatistik.logik.minutenIndex
import de.firstresponder.einsatzstatistik.logik.ortVorschlag
import de.firstresponder.einsatzstatistik.logik.plusMinuten
import de.firstresponder.einsatzstatistik.logik.sicherungMonatsName
import de.firstresponder.einsatzstatistik.logik.stundenText
import de.firstresponder.einsatzstatistik.logik.umfasst
import de.firstresponder.einsatzstatistik.logik.vorbelegung
import de.firstresponder.einsatzstatistik.logik.zeitpunktAus
import de.firstresponder.einsatzstatistik.logik.zeitpunktText
import de.firstresponder.einsatzstatistik.logik.zuordnungLesen
import de.firstresponder.einsatzstatistik.logik.zuordnungText
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regeln der Funktionen aus Version 1.5.0: Dienste, Besatzung merken, Lücken, GPS, Alarm-App,
 * Kalender, Erinnerung, Sicherung, Bestwerte und Notiz. Nur ausgedachte Namen und Orte.
 */
class NeueFunktionenTest {

    private fun zeit(text: String): LocalDateTime = zeitpunktAus(text) ?: error("ungültig: $text")

    // ------------------------------------------------------------------ Zeitpunkte und Dauer

    @Test
    fun zeitpunkteLesenUndSchreiben() {
        assertEquals(LocalDateTime(2026, 12, 5, 18, 0), zeitpunktAus("2026-12-05T18:00"))
        assertEquals(LocalDateTime(2026, 12, 5, 8, 5), zeitpunktAus(" 2026-12-05 8:05:30 "))
        assertNull(zeitpunktAus(""))
        assertNull(zeitpunktAus("2026-13-05T18:00"))
        assertNull(zeitpunktAus("05.12.2026 18:00"))
        assertNull(zeitpunktAus("2026-12-05T25:00"))

        assertEquals("2026-12-05T08:05", LocalDateTime(2026, 12, 5, 8, 5, 59).alsIsoMinute())
        assertEquals("05.12.2026, 18:00", zeitpunktText("2026-12-05T18:00"))
        assertEquals("", zeitpunktText(""))

        assertEquals(LocalDateTime(2027, 1, 1, 0, 15), LocalDateTime(2026, 12, 31, 23, 30).plusMinuten(45))
        assertEquals(LocalDateTime(2026, 2, 28, 23, 50), LocalDateTime(2026, 3, 1, 0, 10).plusMinuten(-20))
        for (t in listOf(LocalDateTime(1999, 12, 31, 23, 59), LocalDateTime(2026, 12, 5, 0, 0), LocalDateTime(2028, 2, 29, 12, 34))) {
            assertEquals(t, ausMinutenIndex(t.minutenIndex()))
        }
    }

    @Test
    fun dauerUndStunden() {
        assertEquals("–", dauerText(null))
        assertEquals("0 min", dauerText(0))
        assertEquals("45 min", dauerText(45))
        assertEquals("2 h", dauerText(120))
        assertEquals("12 h 30 min", dauerText(750))
        assertEquals("12,5", stundenText(750))
        assertEquals("12", stundenText(720))
    }

    // ------------------------------------------------------------------ Dienste & Stunden

    @Test
    fun dienstDauerUndZuordnung() {
        val nacht = Dienst(beginn = "2026-12-05T18:00", ende = "2026-12-06T06:30")
        assertEquals(750L, nacht.dauerMin())
        assertEquals(120L, Dienst(beginn = "2026-12-05T18:00").dauerMin(zeit("2026-12-05T20:00")))
        assertNull("Ende vor Beginn", Dienst(beginn = "2026-12-05T18:00", ende = "2026-12-05T17:00").dauerMin())
        assertNull(Dienst(beginn = "kaputt", ende = "2026-12-05T17:00").dauerMin())

        assertTrue(nacht.umfasst(Einsatz(datum = "2026-12-06", alarmzeit = "02:15")))
        assertTrue("Grenzen zählen mit", nacht.umfasst(Einsatz(datum = "2026-12-06", alarmzeit = "06:30")))
        assertTrue(nacht.umfasst(Einsatz(datum = "2026-12-05", alarmzeit = "18:00")))
        assertFalse(nacht.umfasst(Einsatz(datum = "2026-12-06", alarmzeit = "07:00")))
        assertFalse(nacht.umfasst(Einsatz(datum = "2026-12-05", alarmzeit = "")))

        val laeuft = Dienst(beginn = "2026-12-05T18:00")
        assertTrue(laeuft.laeuft)
        assertTrue(laeuft.umfasst(Einsatz(datum = "2026-12-05", alarmzeit = "19:00"), jetzt = zeit("2026-12-05T20:00")))
        assertFalse(laeuft.umfasst(Einsatz(datum = "2026-12-05", alarmzeit = "21:00"), jetzt = zeit("2026-12-05T20:00")))
    }

    @Test
    fun dienstAuswertungZaehltStundenUndEinsaetze() {
        val daten = AppDaten(
            dienste = listOf(
                Dienst(beginn = "2026-12-05T18:00", ende = "2026-12-06T06:00"),
                Dienst(beginn = "2026-11-10T08:00", ende = "2026-11-10T12:30"),
                // Beginnt 2025 – zählt zum Jahr 2025.
                Dienst(beginn = "2025-12-31T20:00", ende = "2026-01-01T08:00"),
            ),
            einsaetze = listOf(
                Einsatz(nummer = "1", datum = "2026-12-05", alarmzeit = "22:10"),
                Einsatz(nummer = "2", datum = "2026-12-06", alarmzeit = "03:00"),
                Einsatz(nummer = "3", datum = "2026-11-10", alarmzeit = "15:00"),
                Einsatz(nummer = "4", datum = "2026-01-01", alarmzeit = "02:00"),
                Einsatz(nummer = "", datum = "2026-12-05", alarmzeit = "23:00"),
            ),
        )
        val a = dienstAuswertung(daten, 2026, jetzt = zeit("2026-12-11T12:00"))
        assertEquals(2, a.anzahl)
        assertEquals(990L, a.minuten)
        assertEquals(495L, a.mittelMin)
        assertEquals(720L, a.laengsterMin)
        assertEquals(2, a.einsaetzeImDienst)
        assertEquals(2, a.einsaetzeAusserhalb)
        assertEquals(2 * 1440.0 / 990.0, a.einsaetzeJe24h!!, 1e-9)
        assertEquals(720L, a.minutenJeMonat[11])
        assertEquals(270L, a.minutenJeMonat[10])
        assertEquals(990L, a.minutenJeMonat.sum())

        val alle = dienstAuswertung(daten, null, jetzt = zeit("2026-12-11T12:00"))
        assertEquals(3, alle.anzahl)
        assertEquals(3, alle.einsaetzeImDienst)
        assertTrue("Monate nur bei gewähltem Jahr", alle.minutenJeMonat.all { it == 0L })

        val leer = dienstAuswertung(AppDaten(), 2026)
        assertEquals(0, leer.anzahl)
        assertNull(leer.mittelMin)
        assertNull(leer.einsaetzeJe24h)
    }

    @Test
    fun besatzungMerken() {
        val letzter = Einsatz(
            nummer = "0007", datum = "2026-12-05", alarmzeit = "10:00",
            eigenesFahrzeug = "RTW 1", person1 = "Anna", person2 = "Ben", person3 = " ",
        )
        val daten = AppDaten(einsaetze = listOf(Einsatz(nummer = "0006", datum = "2026-12-04", alarmzeit = "09:00", person1 = "Zoe"), letzter))

        val v = vorbelegung(daten, merken = true, jetzt = zeit("2026-12-05T18:00"))
        assertEquals(listOf("Anna", "Ben"), v.personen)
        assertEquals("RTW 1", v.fahrzeug)

        val spaeter = vorbelegung(daten, merken = true, jetzt = zeit("2026-12-06T00:01"))
        assertTrue("Nach mehr als 12 Stunden keine Besatzung mehr", spaeter.personen.isEmpty())
        assertEquals("RTW 1", spaeter.fahrzeug)

        assertTrue(vorbelegung(daten, merken = false, jetzt = zeit("2026-12-05T11:00")).personen.isEmpty())

        // Läuft ein Dienst, kommen Besatzung und Fahrzeug aus dem Dienst.
        val mitDienst = daten.copy(
            dienste = listOf(Dienst(beginn = "2026-12-05T08:00", fahrzeug = "KTW 2", besatzung = listOf("Clara", "", "Dana"))),
        )
        assertEquals(Vorbelegung(listOf("Clara", "Dana"), "KTW 2"), vorbelegung(mitDienst, true, zeit("2026-12-05T11:00")))
        assertEquals(Vorbelegung(emptyList(), "KTW 2"), vorbelegung(mitDienst, false, zeit("2026-12-05T11:00")))
        val ohneFahrzeug = daten.copy(dienste = listOf(Dienst(beginn = "2026-12-05T08:00", besatzung = listOf("Clara"))))
        assertEquals("RTW 1", vorbelegung(ohneFahrzeug, true, zeit("2026-12-05T11:00")).fahrzeug)

        assertEquals(Vorbelegung(emptyList(), ""), vorbelegung(AppDaten(), true))
    }

    // ------------------------------------------------------------------ Lücken und Erinnerung

    @Test
    fun fehlendeAngabenUndAufzaehlung() {
        assertEquals(
            listOf("Alarmierung", "Einsatzart", "Status 3", "Status 4", "Einsatzende", "Ort", "Transport", "Stichwort"),
            Einsatz().fehlendeAngaben(),
        )
        val voll = vollstaendig()
        assertTrue(voll.fehlendeAngaben().isEmpty())
        assertEquals(listOf("Krankenhaus"), voll.copy(krankenhaus = "").fehlendeAngaben())
        assertTrue("Ohne Transport kein Krankenhaus nötig", voll.copy(transport = "Nein", krankenhaus = "").fehlendeAngaben().isEmpty())

        assertEquals("", aufzaehlung(emptyList()))
        assertEquals("Ort", aufzaehlung(listOf("Ort")))
        assertEquals("Ort und Transport", aufzaehlung(listOf("Ort", "Transport")))
        assertEquals("Alarmierung, Ort und Transport", aufzaehlung(listOf("Alarmierung", "Ort", "Transport")))
    }

    private fun vollstaendig() = Einsatz(
        nummer = "0042", datum = "2026-12-05", alarmzeit = "10:00", status3 = "10:02", status4 = "10:10", ende = "11:00",
        alarmierung = "NOTF 11", einsatzart = "Internistisch", ort = "Musterstadt", transport = "Ja",
        krankenhaus = "Klinikum Musterstadt", stichwort = "Atemnot",
    )

    @Test
    fun erinnerungNichtInDerNacht() {
        assertEquals(60, erinnerungInMinuten(zeit("2026-12-05T14:00")))
        assertEquals(60, erinnerungInMinuten(zeit("2026-12-05T20:59")))
        assertEquals(60, erinnerungInMinuten(zeit("2026-12-05T06:00")))
        // 22:30 wäre zu spät → am nächsten Morgen um 7:30
        assertEquals(600, erinnerungInMinuten(zeit("2026-12-05T21:30")))
        assertEquals(510, erinnerungInMinuten(zeit("2026-12-05T23:00")))
        assertEquals(330, erinnerungInMinuten(zeit("2026-12-06T02:00")))
        assertEquals(150, erinnerungInMinuten(zeit("2026-12-06T05:00")))
        assertEquals(30, erinnerungInMinuten(zeit("2026-12-06T14:00"), abstandMin = 30))
    }

    @Test
    fun erinnerungNurBeiFrischenEinsaetzen() {
        val heute = LocalDate(2026, 12, 11)
        val luecke = vollstaendig().copy(ort = "", transport = "")
        assertTrue(erinnerungNoetig(luecke.copy(datum = "2026-12-11"), heute))
        assertTrue(erinnerungNoetig(luecke.copy(datum = "2026-12-09"), heute))
        assertFalse(erinnerungNoetig(luecke.copy(datum = "2026-12-08"), heute))
        assertFalse(erinnerungNoetig(luecke.copy(datum = "2026-12-12"), heute))
        assertFalse(erinnerungNoetig(luecke.copy(datum = ""), heute))
        assertFalse(erinnerungNoetig(vollstaendig().copy(datum = "2026-12-11"), heute))

        assertEquals("Es fehlen noch: Ort und Transport", erinnerungText(luecke))
        assertEquals("Einsatz 0042 vom 05.12.2026 vervollständigen", erinnerungTitel(luecke))
        assertEquals("Einsatz 0042 vervollständigen", erinnerungTitel(luecke.copy(datum = "")))
    }

    @Test
    fun sicherungsNamen() {
        assertEquals("Einsatz-App-Sicherung-2026-03.json", sicherungMonatsName(LocalDate(2026, 3, 9)))
        assertEquals("Einsatz-App-Sicherung-2026-12.json", sicherungMonatsName(LocalDate(2026, 12, 31)))
    }

    // ------------------------------------------------------------------ GPS: Kilometer & Ort

    private fun unterwegs(gps: GpsStand? = null, neu: Boolean = true, laufend: Boolean = true) = Entwurf(
        Einsatz(nummer = "0042", datum = "2026-12-05", alarmzeit = "10:00", status3 = "10:02"),
        neu = neu,
        laufend = laufend,
        gps = gps,
    )

    @Test
    fun gpsMisstNurZwischenStatus3UndStatus4() {
        assertTrue(gpsMessen(unterwegs()))
        assertFalse(gpsMessen(null))
        assertFalse("Status 3 fehlt", gpsMessen(unterwegs().let { it.copy(einsatz = it.einsatz.copy(status3 = "")) }))
        assertFalse("Angekommen", gpsMessen(unterwegs().let { it.copy(einsatz = it.einsatz.copy(status4 = "10:10")) }))
        assertFalse("Einsatz vorbei", gpsMessen(unterwegs().let { it.copy(einsatz = it.einsatz.copy(ende = "10:30")) }))
        assertFalse("Gespeicherter Einsatz", gpsMessen(unterwegs(neu = false)))
        assertFalse("Läuft nicht", gpsMessen(unterwegs(laufend = false)))
        assertFalse("Schon ausgewertet", gpsMessen(unterwegs(GpsStand(1200.0, fertig = true))))

        val angekommen = unterwegs(GpsStand(800.0)).let { it.copy(einsatz = it.einsatz.copy(status4 = "10:10")) }
        assertTrue(gpsAbschlussNoetig(angekommen))
        assertFalse(gpsAbschlussNoetig(unterwegs()))
        assertFalse(gpsAbschlussNoetig(angekommen.copy(gps = GpsStand(800.0, fertig = true))))
        assertFalse(gpsAbschlussNoetig(null))

        assertEquals(1234.0, gpsZwischenstand(unterwegs(), 1234.0).gps!!.meter, 0.0)
        assertEquals(angekommen, gpsZwischenstand(angekommen, 5000.0))
    }

    @Test
    fun gpsKilometerAbHundertMetern() {
        assertNull(gpsKilometer(0.0))
        assertNull(gpsKilometer(99.9))
        assertEquals(0.1, gpsKilometer(100.0)!!, 1e-9)
        assertEquals(3.9, gpsKilometer(3850.0)!!, 1e-9)
        assertEquals(12.3, gpsKilometer(12_345.0)!!, 1e-9)
    }

    @Test
    fun gpsAbschlussFuelltNurLeereFelderUndKeineAdresse() {
        val orte = listOf("Altdorf", "Musterstadt / Neudorf")
        val angekommen = unterwegs(GpsStand(5000.0)).let { it.copy(einsatz = it.einsatz.copy(status4 = "10:12")) }
        val fertig = gpsAbschliessen(angekommen, 5230.0, listOf("Neudorf", "Landkreis Beispiel"), " Hauptstraße 5 ", orte)
        assertEquals(5.2, fertig.einsatz.kilometer!!, 1e-9)
        assertEquals("Musterstadt / Neudorf", fertig.einsatz.ort)
        assertEquals("Die Adresse ist nur ein Vorschlag", "", fertig.einsatz.adresse)
        assertEquals(GpsStand(5230.0, "Musterstadt / Neudorf", "Hauptstraße 5", fertig = true), fertig.gps)
        assertFalse(gpsAbschlussNoetig(fertig))
        assertEquals("Nur einmal auswerten", fertig, gpsAbschliessen(fertig, 9999.0, listOf("Altdorf"), "", orte))

        // Schon Eingetragenes bleibt.
        val eingetragen = angekommen.copy(einsatz = angekommen.einsatz.copy(kilometer = 7.0, ort = "Altdorf"))
        val behalten = gpsAbschliessen(eingetragen, 5230.0, listOf("Neudorf"), "Hauptstraße 5", orte)
        assertEquals(7.0, behalten.einsatz.kilometer!!, 0.0)
        assertEquals("Altdorf", behalten.einsatz.ort)
        assertEquals("Musterstadt / Neudorf", behalten.gps!!.ort)

        // Kurze Strecke und unbekannter Ort: nichts eintragen, Name des Handys nur als Vorschlag.
        val kurz = gpsAbschliessen(angekommen, 60.0, listOf(" ", "Irgendwo"), "", orte)
        assertNull(kurz.einsatz.kilometer)
        assertEquals("", kurz.einsatz.ort)
        assertEquals("Irgendwo", kurz.gps!!.ort)
        assertTrue(kurz.gps!!.fertig)

        assertEquals(angekommen.copy(neu = false), gpsAbschliessen(angekommen.copy(neu = false), 5230.0, listOf("Neudorf"), "", orte))
    }

    @Test
    fun adresseAusStrasseUndHausnummer() {
        assertEquals("Hauptstraße 5", adresseAus(" Hauptstraße ", "5"))
        assertEquals("5", adresseAus(null, "5"))
        assertEquals("Hauptstraße", adresseAus("Hauptstraße", " "))
        assertEquals("", adresseAus(" ", null))
    }

    @Test
    fun streckeMessen() {
        val start = GpsPunkt(53.0, 10.0, 8.0, 0L)
        val norden = GpsPunkt(53.001, 10.0, 8.0, 10_000L)
        assertEquals(111.2, abstandMeter(start, norden), 0.3)
        assertEquals(111_195.0, abstandMeter(GpsPunkt(0.0, 0.0, 5.0, 0L), GpsPunkt(0.0, 1.0, 5.0, 0L)), 10.0)
        assertEquals(0.0, abstandMeter(start, start), 0.0)

        // Zehn Schritte zu je ~111 m im Abstand von 10 s (40 km/h).
        val m = StreckenMesser()
        for (i in 0..10) assertTrue(m.punkt(GpsPunkt(53.0 + i * 0.001, 10.0, 8.0, i * 10_000L)))
        assertEquals(1112.0, m.meter, 3.0)
        assertEquals(1.1, m.kilometer, 1e-9)

        // Ungenauer Punkt und unmöglicher Sprung zählen nicht.
        val vorher = m.meter
        assertFalse(m.punkt(GpsPunkt(53.02, 10.0, 80.0, 110_000L)))
        assertFalse(m.punkt(GpsPunkt(53.1, 10.0, 5.0, 111_000L)))
        assertFalse(m.punkt(GpsPunkt(53.011, 10.0, -1.0, 112_000L)))
        assertEquals(vorher, m.meter, 0.0)

        // Stillstand mit zitternden Punkten ergibt keine Strecke.
        val still = StreckenMesser(meterBisher = 500.0)
        val zittern = listOf(0.0, 0.00003, -0.00002, 0.00004, -0.00004, 0.00001, 0.0, -0.00003)
        zittern.forEachIndexed { i, d -> still.punkt(GpsPunkt(53.0 + d, 10.0 - d, 10.0, i * 5_000L)) }
        assertEquals(500.0, still.meter, 0.0)
        still.punkt(GpsPunkt(53.002, 10.0, 10.0, 60_000L))
        assertEquals(500.0 + 222.0, still.meter, 5.0)
    }

    @Test
    fun ortAusDerEigenenListe() {
        val orte = listOf("Altdorf", "Musterstadt / Neudorf", "Neustadt (Holstein)")
        assertEquals("Musterstadt / Neudorf", ortVorschlag(listOf("Neudorf"), orte))
        assertEquals("Musterstadt / Neudorf", ortVorschlag(listOf("  musterstadt "), orte))
        assertEquals("Neustadt (Holstein)", ortVorschlag(listOf("Holstein"), orte))
        assertNull("Nur ganze Namen", ortVorschlag(listOf("Neu"), orte))
        assertNull(ortVorschlag(listOf("Irgendwo"), orte))
        assertNull(ortVorschlag(emptyList(), orte))
        assertNull(ortVorschlag(listOf("Altdorf"), emptyList()))

        // Gleich viele Treffer: der genaue Eintrag gewinnt; mehr Treffer schlagen den genauen Eintrag.
        assertEquals("Musterstadt", ortVorschlag(listOf("Musterstadt"), listOf("Musterstadt / Neudorf", "Musterstadt")))
        assertEquals(
            "Musterstadt / Neudorf",
            ortVorschlag(listOf("Neudorf", "Musterstadt"), listOf("Neudorf", "Musterstadt / Neudorf")),
        )
    }

    // ------------------------------------------------------------------ Alarm-App

    private val alarmierungen = listOf("NOTF 1", "NOTF 11", "NOTF 11 INF", " ", "X")
    private val stichworte = listOf("VU", "PKW VU", "Brand", "Atemnot")

    @Test
    fun alarmTextAuswerten() {
        val a = alarmErkennen("Alarm: NOTF 11 – PKW VU mit eingeklemmter Person\nEinsatznummer: 4711123", alarmierungen, stichworte)
        assertEquals(AlarmErkennung("NOTF 11", "PKW VU", "4711123"), a)

        assertEquals("NOTF 11 INF", alarmErkennen("NOTF 11 INF Brand", alarmierungen, stichworte).alarmierung)
        assertEquals("NOTF 1", alarmErkennen("notf   1 – Atemnot", alarmierungen, stichworte).alarmierung)
        assertEquals("NOTF 11", alarmErkennen("NOTF11 Brand", alarmierungen, stichworte).alarmierung)
        assertNull("„NOTF 1“ steckt nicht in „NOTF 12“", alarmErkennen("NOTF 12 Brand", alarmierungen, stichworte).alarmierung)
        assertNull("Nur ganze Wörter", alarmErkennen("Brandmeldeanlage", alarmierungen, stichworte).stichwort)
        assertEquals("VU", alarmErkennen("LKW VU", alarmierungen, stichworte).stichwort)

        assertEquals("12345", alarmErkennen("Einsatz-Nr. 12345", alarmierungen, stichworte).nummer)
        assertEquals("98765", alarmErkennen("E-Nr 98765 Brand", alarmierungen, stichworte).nummer)
        assertEquals("2026001", alarmErkennen("Einsatz Nummer #2026001", alarmierungen, stichworte).nummer)
        assertNull(alarmErkennen("Nr 12345", alarmierungen, stichworte).nummer)
        assertNull(alarmErkennen("Einsatznummer: 123", alarmierungen, stichworte).nummer)
        assertEquals(AlarmErkennung(null, null, null), alarmErkennen("", alarmierungen, stichworte))
    }

    @Test
    fun alarmStartetEinsatzMitErkanntenAngaben() {
        val daten = AppDaten(einsaetze = listOf(Einsatz(nummer = "0041", datum = "2026-12-01", alarmzeit = "10:00", eigenesFahrzeug = "RTW 1")))
        val jetzt = zeit("2026-12-11T14:05")
        val e = einsatzJetzt(daten, true, jetzt, AlarmErkennung("NOTF 11", "PKW VU", "4711123"))
        assertEquals("4711123", e.nummer)
        assertEquals("2026-12-11", e.datum)
        assertEquals("14:05", e.alarmzeit)
        assertEquals("NOTF 11", e.alarmierung)
        assertEquals("PKW VU", e.stichwort)
        assertEquals("RTW 1", e.eigenesFahrzeug)

        val vergeben = einsatzJetzt(daten, true, jetzt, AlarmErkennung(null, null, "0041"))
        assertEquals("Vergebene Nummer nicht doppelt", "0042", vergeben.nummer)
        assertEquals("", vergeben.alarmierung)
        assertEquals("0042", einsatzJetzt(daten, true, jetzt).nummer)
    }

    // ------------------------------------------------------------------ Kalender

    @Test
    fun kalenderTerminOhnePatientenangaben() {
        val e = Einsatz(
            nummer = "0042", datum = "2026-12-05", alarmzeit = "23:40", status3 = "23:44", status4 = "23:52", ende = "00:35",
            stichwort = "PKW VU", einsatzart = "Traumatologisch", ort = " Musterstadt ", adresse = "Hauptstraße 5",
            notiz = "Vertrauliche Notiz", eigenesFahrzeug = "RTW 1", alarmierung = "NOTF 11", person1 = "Anna",
            geschlecht = "weiblich", altersgruppe = "Erwachsen", krankenhaus = "Klinikum Musterstadt",
        )
        val t = kalenderTermin(e)!!
        assertEquals("Einsatz · PKW VU", t.titel)
        assertEquals("Musterstadt", t.ort)
        assertEquals(LocalDateTime(2026, 12, 5, 23, 40), t.beginn)
        assertEquals("Über Mitternacht", LocalDateTime(2026, 12, 6, 0, 35), t.ende)
        assertEquals(55 * 60_000L, t.endeMillis(TimeZone.UTC) - t.beginnMillis(TimeZone.UTC))
        assertEquals(
            "Einsatznummer 0042\nAlarm 23:40 · Status 3 23:44 · Status 4 23:52 · Ende 00:35\nFahrzeug: RTW 1\n" +
                "Alarmierung: NOTF 11\nEingetragen von der Einsatz-App",
            t.beschreibung,
        )
        val alles = t.titel + t.ort + t.beschreibung
        for (geheim in listOf("Hauptstraße", "Vertrauliche", "Anna", "weiblich", "Erwachsen", "Klinikum")) {
            assertFalse("$geheim gehört nicht in den Kalender", alles.contains(geheim))
        }

        val ohneEnde = kalenderTermin(Einsatz(nummer = "1", datum = "2026-12-05", alarmzeit = "10:00", einsatzart = "Internistisch"))!!
        assertEquals(LocalDateTime(2026, 12, 5, 10, 30), ohneEnde.ende)
        assertEquals("Einsatz · Internistisch", ohneEnde.titel)
        assertEquals("Einsatznummer 1\nAlarm 10:00\nEingetragen von der Einsatz-App", ohneEnde.beschreibung)
        val sofortVorbei = kalenderTermin(Einsatz(datum = "2026-12-05", alarmzeit = "10:00", ende = "10:02"))!!
        assertEquals(LocalDateTime(2026, 12, 5, 10, 30), sofortVorbei.ende)
        assertEquals("Einsatz", sofortVorbei.titel)
        assertNull(kalenderTermin(Einsatz(datum = "2026-12-05")))
        assertNull(kalenderTermin(Einsatz(alarmzeit = "10:00")))
    }

    @Test
    fun kalenderZuordnungSpeichern() {
        val werte = mapOf("einsatz-1" to "42", "einsatz-2" to "content://kalender/7?a=\"b\"")
        assertEquals(werte, zuordnungLesen(zuordnungText(werte)))
        assertEquals(emptyMap<String, String>(), zuordnungLesen(""))
        assertEquals(emptyMap<String, String>(), zuordnungLesen("kaputt{"))
        assertEquals(emptyMap<String, String>(), zuordnungLesen("[1, 2]"))
        assertEquals("{}", zuordnungText(emptyMap()))
    }

    // ------------------------------------------------------------------ Bestwerte

    @Test
    fun bestwerteDerEinsaetze() {
        val liste = listOf(
            Einsatz(nummer = "1", datum = "2026-12-01", alarmzeit = "10:00", status3 = "10:02", status4 = "10:10", ende = "11:00", kilometer = 12.5),
            Einsatz(nummer = "2", datum = "2026-12-02", alarmzeit = "08:00", status3 = "08:05", status4 = "08:09", ende = "10:30", kilometer = 30.0),
            Einsatz(nummer = "3", datum = "2026-12-02", alarmzeit = "20:00", status3 = "20:01", status4 = "20:20", ende = "20:40"),
            Einsatz(nummer = "4", datum = "2026-12-03", alarmzeit = "07:00"),
            Einsatz(nummer = "", datum = "2026-12-03", alarmzeit = "07:00", status3 = "07:00", kilometer = 99.0),
        )
        val b = bestwerte(liste).associate { it.titel to (it.wert to it.detail) }
        assertEquals("1 min" to "Einsatz 3, 02.12.2026", b["Schnellstes Ausrücken"])
        assertEquals("4 min" to "Einsatz 2, 02.12.2026", b["Schnellste Anfahrt"])
        assertEquals("2 h 30 min" to "Einsatz 2, 02.12.2026", b["Längster Einsatz"])
        assertEquals("30 km" to "Einsatz 2, 02.12.2026", b["Weiteste Anfahrt"])
        assertEquals("2 Einsätze" to "Mittwoch, 02.12.2026", b["Meiste Einsätze an einem Tag"])
        assertEquals("4 Einsätze" to "Dezember 2026", b["Meiste Einsätze in einem Monat"])
        assertEquals("3 Tage in Folge" to "01.12.2026 – 03.12.2026", b["Längste Serie"])
        assertEquals(7, b.size)

        assertTrue(bestwerte(emptyList()).isEmpty())
        val einer = bestwerte(listOf(Einsatz(nummer = "9", datum = "2026-12-05", alarmzeit = "10:00"))).map { it.titel to it.wert }
        assertEquals(listOf("Meiste Einsätze in einem Monat" to "1 Einsatz"), einer)

        // Gleichstand: der neueste Einsatz zählt.
        val gleich = bestwerte(
            listOf(
                Einsatz(nummer = "5", datum = "2026-12-04", alarmzeit = "10:00", status3 = "10:03"),
                Einsatz(nummer = "6", datum = "2026-12-05", alarmzeit = "10:00", status3 = "10:03"),
            ),
        ).first { it.titel == "Schnellstes Ausrücken" }
        assertEquals("Einsatz 6, 05.12.2026", gleich.detail)
    }

    // ------------------------------------------------------------------ Notiz und Dienste im Austausch

    private val austausch = AppDaten.mitVorgaben().copy(
        einsaetze = listOf(
            Einsatz(nummer = "0042", datum = "2026-12-05", alarmzeit = "10:00", notiz = "Zweiter RTW nachgefordert;\n\"Tür\" klemmte – ä/ö/ü"),
            Einsatz(nummer = "0043", datum = "2026-12-06", alarmzeit = "11:00"),
        ),
        dienste = listOf(
            Dienst(beginn = "2026-12-05T18:00", ende = "2026-12-06T06:30", fahrzeug = "RTW 1", besatzung = listOf("Anna", "Ben"), notiz = "Nachtdienst"),
            Dienst(beginn = "2026-12-10T08:00", fahrzeug = "", besatzung = emptyList()),
        ),
    )

    @Test
    fun notizUndDiensteImBackup() {
        val zurueck = JsonFormat.lesen(JsonFormat.schreiben(austausch))
        assertEquals(austausch.einsaetze, zurueck.einsaetze)
        assertEquals(austausch.dienste, zurueck.dienste)
        assertNotNull(zurueck.laufenderDienst)
    }

    @Test
    fun notizUndDiensteImExcel() {
        val p = ExcelImport.lesen(ExcelExport.schreiben(austausch, LocalDate(2026, 12, 11)))
        assertEquals(austausch.einsaetze.map { it.nummer to it.notiz }, p.einsaetze.map { it.nummer to it.notiz })
        assertEquals(2, p.dienste.size)
        val nacht = p.dienste.first { it.beginn == "2026-12-05T18:00" }
        assertEquals("2026-12-06T06:30", nacht.ende)
        assertEquals("RTW 1", nacht.fahrzeug)
        assertEquals(listOf("Anna", "Ben"), nacht.besatzung)
        assertEquals("Nachtdienst", nacht.notiz)
        assertTrue(p.dienste.first { it.beginn == "2026-12-10T08:00" }.laeuft)

        // Ohne Dienste gibt es keinen Reiter „Dienste“ – und der Import findet keine.
        assertTrue(ExcelImport.lesen(ExcelExport.schreiben(austausch.copy(dienste = emptyList()))).dienste.isEmpty())
    }
}
