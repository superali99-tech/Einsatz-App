package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Auswahl
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.logik.Spitze
import de.firstresponder.einsatzstatistik.logik.Statistik
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlinx.datetime.LocalDate

class StatistikTest {

    private val daten = AppDaten.mitVorgaben().copy(
        besatzung = listOf(
            Person("Anna", "Notfallsanitäter"),
            Person("Ben", "Sanitäter"),
            Person("Cem", ""),
        ),
    )

    private val einsaetze = listOf(
        Einsatz(
            nummer = "1", datum = "2026-12-07", alarmzeit = "08:15", status3 = "08:18", status4 = "08:26", ende = "09:00",
            alarmierung = "NOTF 10", einsatzart = "Internistisch", sonderrechte = "Ja", geschlecht = "weiblich",
            person1 = "Anna", person2 = "Ben", person3 = "Anna", stichwort = "Akutes Abdomen",
            uebergabeFahrzeug = "60-83-01 | RTW Mölln", weiteresFahrzeug = "10-82-01 | NEF Geesthacht",
            rth = "Christoph 12 | Ahrensbök-Siblin (RTH)", transport = "Ja", kilometer = 12.5,
        ),
        Einsatz(
            nummer = "2", datum = "2026-12-07", alarmzeit = "08:40", ende = "09:10",
            alarmierung = "NOTF 01", einsatzart = "Internistisch", sonderrechte = "Nein", person1 = "Ben",
            uebergabeFahrzeug = "60-83-01 | RTW Mölln", stichwort = "Eigenes Stichwort", kilometer = 3.0,
        ),
        Einsatz(
            nummer = "3", datum = "2026-12-13", alarmzeit = "23:50", ende = "00:20",
            alarmierung = "NOTF 01", einsatzart = "Traumatologisch", person1 = "Dora", transport = "Nein",
        ),
        // ohne Einsatznummer: zählt wie in der Excel-Vorlage nicht mit
        Einsatz(nummer = "", datum = "2026-12-13", einsatzart = "Reanimation"),
    )

    private val a = Statistik.auswerten(einsaetze, daten)

    @Test
    fun grundzahlen() {
        assertEquals(3, a.anzahl)
        assertEquals(15.5, a.kilometer, 1e-9)
        assertEquals(35.0, a.mittelGesamt!!, 1e-9) // (45 + 30 + 30) / 3
        assertEquals(3.0, a.mittelAusruecken!!, 1e-9)
        assertEquals(8.0, a.mittelAnfahrt!!, 1e-9)
        assertEquals("Montag", a.haeufigsterWochentag)
        assertEquals(8, a.haeufigsteStunde)
        assertEquals(Spitze(wochentag = 1, stunde = 8, anzahl = 2), a.spitze)
    }

    @Test
    fun festeKategorienBehaltenIhreReihenfolge() {
        assertEquals(Auswahl.EINSATZART, a.einsatzart.map { it.kategorie })
        assertEquals(listOf(2, 0, 1, 0), a.einsatzart.map { it.anzahl })
        assertEquals(2.0 / 3, a.einsatzart[0].anteil!!, 1e-9)
        // Anteil bezieht sich auf die erfassten Kategorien
        assertEquals(listOf(1, 1), a.sonderrechte.map { it.anzahl })
        assertEquals(0.5, a.sonderrechte[0].anteil!!, 1e-9)
        assertEquals(listOf(1, 1, 0), a.transport.map { it.anzahl })
        assertEquals(listOf("Gerade", "Ungerade"), a.wochenart.map { it.kategorie })
        assertEquals(listOf(3, 0), a.wochenart.map { it.anzahl })
    }

    @Test
    fun ranglisteMitStammdatenReihenfolgeBeiGleichstand() {
        assertEquals(listOf("NOTF 01" to 2, "NOTF 10" to 1), a.alarmierung.map { it.kategorie to it.anzahl })
        assertEquals("NOTF 01", a.haeufigsteAlarmierung)
        // Hauptamtliche Nennungen = Übergabefahrzeug + weiteres Fahrzeug
        assertEquals(
            listOf("60-83-01 | RTW Mölln" to 2, "10-82-01 | NEF Geesthacht" to 1),
            a.hauptamtlich.map { it.kategorie to it.anzahl },
        )
    }

    @Test
    fun besatzungZaehltJedePersonEinmalJeEinsatz() {
        assertEquals(
            listOf("Ben" to 2, "Anna" to 1, "Dora" to 1, "Cem" to 0),
            a.besatzung.map { it.kategorie to it.anzahl },
        )
        assertEquals(2.0 / 3, a.besatzung[0].anteil!!, 1e-9)
        assertEquals("Sanitäter", a.besatzung[0].zusatz)
        assertEquals("nicht mehr in der Besatzung", a.besatzung[2].zusatz)
        assertEquals("Qualifikation offen", a.besatzung[3].zusatz)
        // Qualifikation-Nennungen: Person 1–4 einzeln (Anna steht zweimal im ersten Einsatz)
        val q = a.qualifikationen.associate { it.kategorie to it.anzahl }
        assertEquals(2, q["Notfallsanitäter"])
        assertEquals(2, q["Sanitäter"])
    }

    @Test
    fun zeitmatrixWieImReiterZeitstatistik() {
        assertEquals(2, a.matrix[8][0]) // 08 Uhr, Montag
        assertEquals(1, a.matrix[23][6]) // 23 Uhr, Sonntag
        assertEquals(3, a.matrix.sumOf { it.sum() })
        assertEquals(listOf(2, 0, 0, 0, 0, 0, 1), a.wochentage.map { it.anzahl })
    }

    @Test
    fun stichworteUndLuftrettung() {
        assertEquals(2, a.mitStichwort)
        assertEquals(0.5, a.stichworte.first { it.kategorie == "Akutes Abdomen" }.anteil!!, 1e-9)
        assertEquals("Bauch / Urologie", a.stichworte.first { it.kategorie == "Akutes Abdomen" }.zusatz)
        val gruppen = a.themengruppen.associate { it.kategorie to it.anzahl }
        assertEquals(1, gruppen["Bauch / Urologie"])
        assertEquals(1, gruppen["Ohne Themengruppe"])
        assertEquals(1, a.mitLuftrettung)
    }

    @Test
    fun leereAuswertung() {
        val leer = Statistik.auswerten(emptyList(), daten)
        assertEquals(0, leer.anzahl)
        assertNull(leer.mittelGesamt)
        assertNull(leer.spitze)
        assertNull(leer.haeufigsterWochentag)
        assertNull(leer.einsatzart[0].anteil)
    }

    @Test
    fun monateUndKalenderwochenAmJahreswechsel() {
        val es = listOf(
            Einsatz(nummer = "1", datum = "2026-12-31", alarmzeit = "10:00", ende = "10:30", kilometer = 4.0),
            Einsatz(nummer = "2", datum = "2027-01-01"),
            Einsatz(nummer = "3", datum = "2026-01-15"),
        )
        val v = Statistik.zeitvergleich(es, LocalDate(2027, 1, 2))
        assertEquals(2027, v.jahr)
        assertEquals(1, v.monateJahr[0])
        assertEquals(1, v.monateVorjahr[0])
        assertEquals(1, v.monateVorjahr[11])
        // 02.01.2027 liegt noch in KW 53 des ISO-Jahres 2026
        assertEquals(2026, v.isoJahr)
        assertEquals(53, v.aktuelleKw)
        assertEquals(2, v.kwJahr[52])
        assertEquals(1, v.kwJahr[2])
        assertEquals(listOf(2027 to 1, 2026 to 2), v.jahre.map { it.jahr to it.anzahl })
        assertEquals(30.0, v.jahre[1].mittelGesamt!!, 1e-9)
        assertEquals(4.0, v.jahre[1].kilometer, 1e-9)
    }
}
