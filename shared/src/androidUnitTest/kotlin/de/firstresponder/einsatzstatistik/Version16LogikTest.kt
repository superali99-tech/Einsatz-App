package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.EinsatzPaket
import de.firstresponder.einsatzstatistik.data.Geloescht
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.data.Vorlage
import de.firstresponder.einsatzstatistik.logik.AlarmErkennung
import de.firstresponder.einsatzstatistik.logik.EinsatzFilter
import de.firstresponder.einsatzstatistik.logik.Sortierung
import de.firstresponder.einsatzstatistik.logik.Stammfeld
import de.firstresponder.einsatzstatistik.logik.Vergleichswert
import de.firstresponder.einsatzstatistik.logik.alarmErkennen
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.anwenden
import de.firstresponder.einsatzstatistik.logik.beschreibung
import de.firstresponder.einsatzstatistik.logik.datenPruefen
import de.firstresponder.einsatzstatistik.logik.doppelteIds
import de.firstresponder.einsatzstatistik.logik.gefiltert
import de.firstresponder.einsatzstatistik.logik.haeufigste
import de.firstresponder.einsatzstatistik.logik.inPapierkorb
import de.firstresponder.einsatzstatistik.logik.jahresrueckblick
import de.firstresponder.einsatzstatistik.logik.kopieVon
import de.firstresponder.einsatzstatistik.logik.nachZeit
import de.firstresponder.einsatzstatistik.logik.papierkorbAufraeumen
import de.firstresponder.einsatzstatistik.logik.restTage
import de.firstresponder.einsatzstatistik.logik.schreibweisenAngleichen
import de.firstresponder.einsatzstatistik.logik.sortierSchluessel
import de.firstresponder.einsatzstatistik.logik.stundenFuer
import de.firstresponder.einsatzstatistik.logik.tagUndNacht
import de.firstresponder.einsatzstatistik.logik.unbekannteAufnehmen
import de.firstresponder.einsatzstatistik.logik.veraenderung
import de.firstresponder.einsatzstatistik.logik.vorjahresvergleich
import de.firstresponder.einsatzstatistik.logik.vorlageAus
import de.firstresponder.einsatzstatistik.logik.vorlageLeer
import de.firstresponder.einsatzstatistik.logik.vorlagenWerte
import de.firstresponder.einsatzstatistik.logik.werktagUndWochenende
import de.firstresponder.einsatzstatistik.logik.zurueckholen
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Die Rechenlogik aus Version 1.6.0: Daten-Check, Filter und Sortierung, Vorjahresvergleich,
 * Einsatz-Uhr, Jahresrückblick, Einsätze an die Besatzung, Vorlagen, Papierkorb und Alarmtext.
 * Alle Namen, Orte und Nummern sind ausgedacht.
 */
class Version16LogikTest {

    // ------------------------------------------------------------------ Daten-Check

    @Test
    fun doppelteBehaltenDenVollstaendigsten() {
        val a = voll("4711", "2026-11-03", id = "a")
        val b = a.copy(id = "b", stichwort = "", geaendert = a.geaendert + 1_000)
        val c = voll("4712", "2026-11-03", alarm = "11:00", id = "c")
        // Andere Nummer, aber gleicher Tag und gleiche Alarmzeit wie c: auch doppelt
        val d = voll("9999", "2026-11-03", alarm = "11:00", id = "d").copy(ort = "")
        val e = voll("4713", "2026-11-04", id = "e")

        val p = datenPruefen(stamm().copy(einsaetze = listOf(b, a, c, d, e)), HEUTE)

        assertEquals(2, p.doppelte.size)
        // Der vollständigste steht vorn und bleibt – auch wenn der andere später geändert wurde.
        assertTrue(p.doppelte.any { g -> g.map { it.id } == listOf("a", "b") })
        assertTrue(p.doppelte.any { g -> g.map { it.id } == listOf("c", "d") })
        assertEquals(setOf("b", "d"), p.doppelteIds())
    }

    @Test
    fun unlogischeZeitenUndFalschesDatum() {
        val frueh = voll("1", "2026-11-01").copy(status3 = "09:50") // Alarm 10:00
        val lang = voll("2", "2026-11-02").copy(status3 = "10:02", status4 = "13:30", ende = "14:00")
        val ohneDatum = voll("3", "", alarm = "12:00")
        val ungueltig = voll("4", "2026-13-40")
        val zukunft = voll("5", "2027-01-05")
        val gut = voll("6", "2026-11-06")

        val p = datenPruefen(stamm().copy(einsaetze = listOf(frueh, lang, ohneDatum, ungueltig, zukunft, gut)), HEUTE)

        val zeiten = p.zeiten.associate { it.einsatz.nummer to it.grund }
        assertEquals("Status 3 vor der Alarmzeit?", zeiten["1"])
        assertEquals("Sehr lange Anfahrt (3 h 28 min)", zeiten["2"])
        assertEquals(2, zeiten.size)

        val datum = p.datum.associate { it.einsatz.nummer to it.grund }
        assertEquals(
            mapOf(
                "3" to "Kein Datum",
                "4" to "Ungültiges Datum „2026-13-40“",
                "5" to "Datum in der Zukunft (05.01.2027)",
            ),
            datum,
        )
    }

    @Test
    fun unvollstaendigErstAbGestern() {
        val heuteOffen = voll("1", HEUTE.alsIso()).copy(stichwort = "")
        val gesternOffen = voll("2", "2026-12-08").copy(stichwort = "")
        val fertig = voll("3", "2026-12-07")

        val p = datenPruefen(stamm().copy(einsaetze = listOf(heuteOffen, gesternOffen, fertig)), HEUTE)

        assertEquals(listOf("2"), p.unvollstaendig.map { it.nummer })
    }

    @Test
    fun schreibweisenWerdenAngeglichen() {
        val d = stamm().copy(
            einsaetze = listOf(
                voll("1", "2026-11-01").copy(ort = "musterstadt"),
                voll("2", "2026-11-02").copy(ort = "musterstadt"),
                voll("3", "2026-11-03").copy(stichwort = "ATEMNOT"),
                voll("4", "2026-11-04"),
            ),
        )
        val p = datenPruefen(d, HEUTE)

        val ort = p.schreibweisen.single { it.feld == Stammfeld.ORTE }
        assertEquals("musterstadt", ort.von)
        assertEquals("Musterstadt", ort.nach)
        assertEquals(2, ort.anzahl)
        val stichwort = p.schreibweisen.single { it.feld == Stammfeld.STICHWORT }
        assertEquals("ATEMNOT", stichwort.von)
        assertEquals("Atemnot", stichwort.nach)
        assertTrue(p.unbekannt.isEmpty())
        assertEquals(3, p.anzahl)

        val neu = d.schreibweisenAngleichen(p.schreibweisen)
        assertTrue(neu.einsaetze.all { it.ort == "Musterstadt" && it.stichwort == "Atemnot" })
        // Unveränderte Einsätze behalten ihren Zeitstempel.
        assertEquals(d.einsaetze[3], neu.einsaetze[3])
        assertTrue(datenPruefen(neu, HEUTE).allesGut)
    }

    @Test
    fun unbekannteWerteKommenInDieStammdaten() {
        val e = voll("1", "2026-11-01").copy(
            ort = "Neudorf",
            eigenesFahrzeug = "RTW 9",
            stichwort = "Brandgeruch",
            person1 = "Carla Fremd",
            person2 = "Anna Beispiel",
        )
        val d = stamm().copy(einsaetze = listOf(e))
        val p = datenPruefen(d, HEUTE)

        val felder = p.unbekannt.associate { it.feld to it.werte }
        assertEquals(listOf("Neudorf"), felder[Stammfeld.ORTE])
        assertEquals(listOf("RTW 9"), felder[Stammfeld.DRK])
        assertEquals(listOf("Brandgeruch"), felder[Stammfeld.STICHWORT])
        // Wer nicht (mehr) in der Besatzung steht, wird nicht als Fehler gemeldet.
        assertFalse(Stammfeld.BESATZUNG in felder)
        assertEquals(3, p.anzahl)

        val neu = d.unbekannteAufnehmen(p.unbekannt)
        assertTrue("Neudorf" in neu.liste(ListenTyp.ORTE))
        assertTrue("RTW 9" in neu.liste(ListenTyp.DRK))
        assertEquals("Aus dem Daten-Check", neu.stichworte.single { it.stichwort == "Brandgeruch" }.herkunft)
        assertEquals(d.besatzung, neu.besatzung)
        assertTrue(datenPruefen(neu, HEUTE).allesGut)
    }

    // ------------------------------------------------------------------ Filter und Sortierung

    @Test
    fun filterPruefenAlleBedingungen() {
        val leer = EinsatzFilter()
        assertFalse(leer.aktiv)
        assertEquals(0, leer.anzahl)
        val liste = listOf(voll("1", "2026-11-01"))
        assertSame(liste, liste.gefiltert(leer))

        val f = EinsatzFilter(von = "2026-11-01", bis = "2026-11-30", fahrzeug = "rtw 1")
        assertTrue(f.aktiv)
        assertEquals(2, f.anzahl) // Zeitraum zählt als eine Bedingung
        assertTrue(f.passt(voll("1", "2026-11-15")))
        assertTrue(f.passt(voll("2", "2026-11-16").copy(eigenesFahrzeug = "KTW 2", uebergabeFahrzeug = "RTW 1")))
        assertTrue(f.passt(voll("3", "2026-11-30"))) // „bis“ einschließlich
        assertFalse(f.passt(voll("4", "2026-12-01")))
        assertFalse(f.passt(voll("5", "")))
        assertFalse(f.passt(voll("6", "2026-11-20").copy(eigenesFahrzeug = "KTW 2")))

        val offen = voll("7", "2026-11-02").copy(stichwort = "")
        val mitNotiz = voll("8", "2026-11-03").copy(notiz = "Treppenhaus eng")
        assertEquals(listOf(offen), listOf(offen, mitNotiz).gefiltert(EinsatzFilter(nurUnvollstaendig = true)))
        assertEquals(listOf(mitNotiz), listOf(offen, mitNotiz).gefiltert(EinsatzFilter(nurMitNotiz = true)))
        assertEquals(
            listOf(mitNotiz),
            listOf(offen, mitNotiz).gefiltert(EinsatzFilter(stichwort = "atemnot", ort = "MUSTERSTADT", alarmierung = "notf 11")),
        )

        assertEquals(
            listOf("01.11.2026 – 30.11.2026", "Musterstadt", "Mit Notiz"),
            EinsatzFilter(von = "2026-11-01", bis = "2026-11-30", ort = "Musterstadt", nurMitNotiz = true).beschreibung(),
        )
        assertEquals(listOf("ab 01.11.2026"), EinsatzFilter(von = "2026-11-01").beschreibung())
    }

    @Test
    fun sortierungen() {
        val nummern = listOf("100", "9", "11", "10").mapIndexed { i, n -> voll(n, "2026-11-0${i + 1}") }
        assertEquals(listOf("9", "10", "11", "100"), Sortierung.NUMMER.sortieren(nummern).map { it.nummer })

        val kurz = voll("1", "2026-11-01").copy(ende = "10:30")
        val lang = voll("2", "2026-11-02").copy(ende = "12:00")
        val offen = voll("3", "2026-11-03").copy(ende = "")
        assertEquals(listOf("2", "1", "3"), Sortierung.DAUER.sortieren(listOf(kurz, offen, lang)).map { it.nummer })
        assertEquals(listOf("3", "2", "1"), Sortierung.NEUESTE.sortieren(listOf(kurz, offen, lang)).map { it.nummer })
        assertEquals(listOf("1", "2", "3"), Sortierung.AELTESTE.sortieren(listOf(lang, kurz, offen)).map { it.nummer })

        assertEquals(Sortierung.NUMMER, Sortierung.aus("NUMMER"))
        assertEquals(Sortierung.NEUESTE, Sortierung.aus(null))
        assertEquals(Sortierung.NEUESTE, Sortierung.aus("gibt es nicht"))
        assertTrue(Sortierung.NEUESTE.nachMonat)
        assertFalse(Sortierung.DAUER.nachMonat)
    }

    @Test
    fun haeufigsteZuerst() {
        val liste = listOf(
            voll("5", "2026-11-05").copy(ort = "Musterstadt"),
            voll("4", "2026-11-04").copy(ort = "Beispielhausen"),
            voll("3", "2026-11-03").copy(ort = "beispielhausen"),
            voll("2", "2026-11-02").copy(ort = "Musterstadt "),
            voll("1", "2026-11-01").copy(ort = "Neudorf"),
        ).shuffled(kotlin.random.Random(7))

        // Gleich oft: der zuletzt benutzte gewinnt; geschrieben wie beim letzten Mal.
        assertEquals(listOf("Musterstadt", "Beispielhausen", "Neudorf"), haeufigste(liste, n = 5) { listOf(it.ort) })
        assertEquals(listOf("Musterstadt", "Beispielhausen"), haeufigste(liste, n = 2) { listOf(it.ort) })
        // Nur die letzten drei Einsätze zählen
        assertEquals(listOf("Beispielhausen", "Musterstadt"), haeufigste(liste, n = 5, letzte = 3) { listOf(it.ort) })
        // Leere Werte zählen nicht
        assertTrue(haeufigste(liste) { listOf(it.adresse) }.isEmpty())
    }

    @Test
    fun nachZeitIstStabilUndWieVorher() {
        val a = Einsatz(id = "a", datum = "2026-11-02", alarmzeit = "08:00", erstellt = 1L)
        val b = Einsatz(id = "b", datum = "2026-11-01", alarmzeit = "09:00", erstellt = 1L)
        val c = Einsatz(id = "c", datum = "2026-11-02", alarmzeit = "08:00", erstellt = 1L)
        assertEquals(listOf("b", "a", "c"), listOf(a, b, c).nachZeit().map { it.id })
        assertEquals(listOf("a", "c", "b"), listOf(a, b, c).nachZeit(absteigend = true).map { it.id })

        val viele = Beispieldaten.erzeugen().einsaetze
        assertEquals(viele.sortedBy { it.sortierSchluessel() }, viele.nachZeit())
        assertEquals(viele.sortedByDescending { it.sortierSchluessel() }, viele.nachZeit(absteigend = true))
    }

    // ------------------------------------------------------------------ Vergleich mit dem Vorjahr

    @Test
    fun vorjahrImGleichenZeitraum() {
        val heute = LocalDate(2026, 3, 15)
        val liste = listOf(
            Einsatz(nummer = "1", datum = "2026-01-10", alarmzeit = "10:00", status3 = "10:04"),
            Einsatz(nummer = "2", datum = "2026-03-15", alarmzeit = "10:00", status3 = "10:02"),
            Einsatz(nummer = "3", datum = "2026-03-20"), // nach dem Stichtag: nur in der Kurve
            Einsatz(nummer = "", datum = "2026-01-11"), // ohne Nummer zählt nicht
            Einsatz(nummer = "4", datum = "2025-02-01", alarmzeit = "10:00", status3 = "10:05"),
            Einsatz(nummer = "5", datum = "2025-03-15"),
            Einsatz(nummer = "6", datum = "2025-03-16"),
            Einsatz(nummer = "7", datum = "2025-07-01"),
        )

        val v = vorjahresvergleich(liste, 2026, heute)
        assertEquals(heute, v.stichtag)
        val anzahl = v.werte.single { it.titel == "Einsätze" }
        assertEquals(2.0, anzahl.jetzt!!, 0.0)
        assertEquals(2.0, anzahl.vorher!!, 0.0)
        assertEquals("= gleich", veraenderung(anzahl))
        val ausruecken = v.werte.single { it.titel == "Ø Ausrücken" }
        assertEquals(3.0, ausruecken.jetzt!!, 1e-9)
        assertEquals(5.0, ausruecken.vorher!!, 1e-9)
        assertEquals("↓ −2 min", veraenderung(ausruecken))
        assertNull(veraenderung(v.werte.single { it.titel == "Ø Anfahrt" }))
        assertEquals(listOf(1, 1, 3), v.kumuliert)
        assertEquals(listOf(0, 1, 3, 3, 3, 3, 4, 4, 4, 4, 4, 4), v.kumuliertVorjahr)

        // Vergangenes Jahr: das ganze Jahr zählt.
        val alt = vorjahresvergleich(liste, 2025, heute)
        assertNull(alt.stichtag)
        assertEquals(4.0, alt.werte.single { it.titel == "Einsätze" }.jetzt!!, 0.0)
        assertEquals("↑ +4", veraenderung(alt.werte.single { it.titel == "Einsätze" }))
        assertEquals(12, alt.kumuliert.size)
    }

    @Test
    fun veraenderungAlsText() {
        assertEquals("↑ +20 %", veraenderung(Vergleichswert("Einsätze", 12.0, 10.0, "", 0)))
        assertEquals("↓ −20 %", veraenderung(Vergleichswert("Einsätze", 8.0, 10.0, "", 0)))
        assertEquals("↓ −1,5 min", veraenderung(Vergleichswert("Ø Anfahrt", 8.5, 10.0, "min", 1)))
        assertEquals("= gleich", veraenderung(Vergleichswert("Ø Anfahrt", 10.02, 10.0, "min", 1)))
        assertEquals("↑ +50 %", veraenderung(Vergleichswert("Kilometer", 150.0, 100.0, "km", 1)))
        assertEquals("↑ +12,5 km", veraenderung(Vergleichswert("Kilometer", 12.5, 0.0, "km", 1)))
        assertNull(veraenderung(Vergleichswert("Ø Anfahrt", null, 10.0, "min", 1)))
    }

    // ------------------------------------------------------------------ Einsatz-Uhr

    @Test
    fun einsatzUhrNachWochentagen() {
        val matrix = List(24) { IntArray(7) }
        matrix[8][0] = 2 // Montag, 8 Uhr
        matrix[23][5] = 1 // Samstag, 23 Uhr
        matrix[3][6] = 4 // Sonntag, 3 Uhr

        val alle = stundenFuer(matrix, emptySet())
        assertEquals(2, alle[8])
        assertEquals(1, alle[23])
        assertEquals(4, alle[3])
        val wochenende = stundenFuer(matrix, setOf(6, 7))
        assertEquals(0, wochenende[8])
        assertEquals(5, wochenende.sum())
        assertEquals(2 to 5, tagUndNacht(alle))
        assertEquals(2 to 5, werktagUndWochenende(matrix))
    }

    // ------------------------------------------------------------------ Jahresrückblick

    @Test
    fun jahresrueckblick() {
        val d = AppDaten(
            einsaetze = listOf(
                Einsatz(
                    nummer = "1", datum = "2026-05-01", alarmzeit = "10:00", ende = "11:00",
                    person1 = "Ich Selbst", person2 = "Anna Beispiel", stichwort = "Atemnot", ort = "Musterstadt",
                ),
                Einsatz(
                    nummer = "2", datum = "2026-05-02", alarmzeit = "23:00", ende = "23:30",
                    person1 = "Ich Selbst", person2 = "Ben Muster", stichwort = "Sturz", ort = "Musterstadt",
                ),
                Einsatz(
                    nummer = "3", datum = "2026-06-03", alarmzeit = "10:30",
                    person1 = "Ich Selbst", person2 = "Anna Beispiel", stichwort = "Atemnot", ort = "Beispielhausen",
                ),
                Einsatz(nummer = "4", datum = "2025-06-03"),
            ),
        )

        val seiten = jahresrueckblick(d, 2026, "ich selbst")
        val start = seiten.first()
        assertEquals("Dein Jahr 2026", start.ueberschrift)
        assertEquals("3", start.gross)
        assertEquals("Einsätze an 3 Tagen – 2 mehr als 2025", start.text)
        assertEquals(listOf("Im Einsatz" to "1 h 30 min"), start.liste)
        assertEquals("Mai", seiten.single { it.ueberschrift == "Stärkster Monat" }.gross)
        assertEquals("10–11 Uhr", seiten.single { it.ueberschrift == "Wann es losging" }.gross)
        val stichworte = seiten.single { it.ueberschrift == "Häufigste Stichwörter" }
        assertEquals("Atemnot", stichworte.gross)
        assertEquals("2-mal", stichworte.text)
        // Man selbst zählt nicht bei „unterwegs mit“ (Groß/klein egal).
        val mit = seiten.single { it.ueberschrift == "Am meisten unterwegs mit" }
        assertEquals("Anna Beispiel", mit.gross)
        assertTrue(mit.liste.none { it.first == "Ich Selbst" })

        assertEquals("Ich Selbst", jahresrueckblick(d, 2026, null).single { it.ueberschrift == "Am meisten unterwegs mit" }.gross)
        assertTrue(jahresrueckblick(d, 2020, null).isEmpty())
    }

    // ------------------------------------------------------------------ Einsätze an die Besatzung

    @Test
    fun einsatzPaketOhnePrivates() {
        val e = voll("4711", "2026-11-03").copy(
            adresse = "Musterweg 1",
            notiz = "Hund im Haus",
            person1 = "Anna Beispiel",
            person2 = "Ben Muster",
            kilometer = 12.5,
        )
        val text = EinsatzPaket.schreiben("Max Mustermann", listOf(e), stamm(), jetzt = 1_000L)

        assertTrue(EinsatzPaket.istPaket(text))
        assertFalse(JsonFormat.istBackup(text))
        assertFalse(text.contains("Musterweg"))
        assertFalse(text.contains("Hund im Haus"))
        assertFalse(text.contains(e.id))
        assertFalse(text.contains("\"erstellt\""))

        val p = EinsatzPaket.lesen(text, jetzt = 2_000L)
        assertEquals("Max Mustermann", p.von)
        assertEquals(1_000L, p.gesendet)
        val x = p.einsaetze.single()
        assertNotEquals(e.id, x.id)
        assertEquals(e.copy(id = x.id, adresse = "", notiz = "", erstellt = 2_000L, geaendert = 2_000L), x)
        assertEquals(listOf(Person("Anna Beispiel", "Rettungssanitäter"), Person("Ben Muster", "Notfallsanitäter")), p.besatzung)

        // Ein Backup ist kein Paket.
        assertFalse(EinsatzPaket.istPaket(JsonFormat.schreiben(stamm())))
        assertFalse(EinsatzPaket.istPaket("kein JSON"))
    }

    @Test
    fun einsatzPaketAusNeuererVersion() {
        val neuer = """{"format":"einsatz-app-einsaetze","version":2,"von":"X","gesendet":1,"einsaetze":[],"besatzung":[]}"""
        assertTrue(EinsatzPaket.istPaket(neuer))
        val fehler = assertThrows(IllegalArgumentException::class.java) { EinsatzPaket.lesen(neuer) }
        assertTrue(fehler.message!!.contains("neueren App-Version"))
    }

    @Test
    fun einsatzPaketDateiname() {
        assertEquals("Einsatz-4711.json", EinsatzPaket.dateiname(listOf(Einsatz(nummer = "4711"))))
        assertEquals("Einsatz-4711a.json", EinsatzPaket.dateiname(listOf(Einsatz(nummer = " 47/11 a "))))
        assertEquals("Einsaetze-1.json", EinsatzPaket.dateiname(listOf(Einsatz(nummer = "///"))))
        assertEquals("Einsaetze-2.json", EinsatzPaket.dateiname(listOf(Einsatz(nummer = "1"), Einsatz(nummer = "2"))))
    }

    // ------------------------------------------------------------------ Vorlagen und Kopieren

    @Test
    fun vorlageNimmtNurErlaubteFelder() {
        val vorbild = voll("4711", "2026-11-03").copy(
            adresse = "Musterweg 1",
            notiz = "Hund im Haus",
            geschlecht = "weiblich",
            altersgruppe = "Erwachsen",
            kilometer = 3.0,
            person1 = "Anna Beispiel",
            person2 = "Ben Muster",
            sonderrechte = "Ja",
        )
        val v = vorlageAus(vorbild, "  Sportplatz  ")
        assertEquals("Sportplatz", v.name)
        with(v.werte) {
            listOf(id, nummer, datum, alarmzeit, status3, status4, ende, adresse, notiz, geschlecht, altersgruppe)
                .forEach { assertEquals("", it) }
            assertNull(kilometer)
            assertEquals(0L, erstellt)
            assertEquals("Musterstadt", ort)
            assertEquals("RTW 1", eigenesFahrzeug)
            assertEquals("Ja", sonderrechte)
            assertEquals(listOf("Anna Beispiel", "Ben Muster", "", ""), personen)
        }
        assertEquals("Atemnot · Internistisch · Musterstadt · RTW 1 · 2 Personen", v.beschreibung())
        assertEquals("leer", Vorlage(name = "x", werte = vorlagenWerte(Einsatz())).beschreibung())

        assertTrue(vorlageLeer(Einsatz(nummer = "1", datum = "2026-11-03", alarmzeit = "10:00", notiz = "x", adresse = "y")))
        assertFalse(vorlageLeer(Einsatz(ort = "Musterstadt")))
        assertFalse(vorlageLeer(Einsatz(person3 = "Anna Beispiel")))
    }

    @Test
    fun vorlageAnwenden() {
        val ziel = Einsatz(
            nummer = "12", datum = "2026-11-03", alarmzeit = "10:00", stichwort = "Sturz",
            eigenesFahrzeug = "KTW 2", person1 = "Carla Fremd", person2 = "Ben Muster",
        )
        val neu = vorlageAus(Einsatz(stichwort = "Atemnot", ort = "Musterstadt", person1 = "Anna Beispiel"), "A").anwenden(ziel)
        assertEquals("Atemnot", neu.stichwort) // was die Vorlage hat, gewinnt
        assertEquals("Musterstadt", neu.ort)
        assertEquals("KTW 2", neu.eigenesFahrzeug) // leer in der Vorlage: bleibt
        assertEquals(listOf("Anna Beispiel", "", "", ""), neu.personen) // Besatzung nur als Ganzes
        assertEquals(ziel.id, neu.id)
        assertEquals("12", neu.nummer)
        assertEquals("10:00", neu.alarmzeit)

        val ohneBesatzung = vorlageAus(Einsatz(ort = "Beispielhausen"), "B").anwenden(ziel)
        assertEquals(ziel.personen, ohneBesatzung.personen)
        assertEquals("Beispielhausen", ohneBesatzung.ort)
    }

    @Test
    fun kopierenWieEineVorlage() {
        val vorbild = voll("4711", "2026-11-03").copy(
            adresse = "Musterweg 1", notiz = "Hund im Haus", person1 = "Anna Beispiel", geschlecht = "männlich",
        )
        val k = kopieVon(vorbild, stamm().copy(einsaetze = listOf(vorbild)), HEUTE)
        assertNotEquals(vorbild.id, k.id)
        assertEquals("4712", k.nummer)
        assertEquals("2026-12-09", k.datum)
        listOf(k.alarmzeit, k.status3, k.ende, k.adresse, k.notiz, k.geschlecht).forEach { assertEquals("", it) }
        assertEquals(vorbild.ort, k.ort)
        assertEquals(vorbild.stichwort, k.stichwort)
        assertEquals(vorbild.alarmierung, k.alarmierung)
        assertEquals(vorbild.personen, k.personen)
    }

    // ------------------------------------------------------------------ Papierkorb

    @Test
    fun papierkorb() {
        val a = voll("1", "2026-11-01", id = "a")
        val b = voll("2", "2026-11-02", id = "b")
        val d = AppDaten(einsaetze = listOf(a, b))
        val t0 = 1_800_000_000_000L
        val tag = 24L * 60 * 60 * 1000

        val weg = d.inPapierkorb(setOf("a"), t0)
        assertEquals(listOf("b"), weg.einsaetze.map { it.id })
        assertEquals(listOf(Geloescht(a, t0)), weg.papierkorb)
        assertSame(d, d.inPapierkorb(setOf("gibt-es-nicht"), t0))

        val zurueck = weg.zurueckholen(setOf("a"))
        assertEquals(setOf("a", "b"), zurueck.einsaetze.map { it.id }.toSet())
        assertTrue(zurueck.papierkorb.isEmpty())
        // Schon wieder da (z. B. aus einem Backup): bleibt einmal.
        val doppelt = weg.copy(einsaetze = weg.einsaetze + a).zurueckholen(setOf("a"))
        assertEquals(1, doppelt.einsaetze.count { it.id == "a" })
        assertTrue(doppelt.papierkorb.isEmpty())

        val g = weg.papierkorb.single()
        // Aufgerundet: direkt nach dem Löschen 30, am letzten Tag 1, danach 0.
        assertEquals(30, g.restTage(t0))
        assertEquals(30, g.restTage(t0 + 60_000))
        assertEquals(3, g.restTage(t0 + 27 * tag + 1))
        assertEquals(1, g.restTage(t0 + 30 * tag - 1))
        assertEquals(0, g.restTage(t0 + 30 * tag))
        assertEquals(0, g.restTage(t0 + 40 * tag))

        assertSame(weg, weg.papierkorbAufraeumen(t0 + 30 * tag))
        assertTrue(weg.papierkorbAufraeumen(t0 + 30 * tag + 1).papierkorb.isEmpty())
    }

    @Test
    fun vorlagenUndPapierkorbImSpeicher() {
        val a = voll("1", "2026-11-01")
        val b = voll("2", "2026-11-02").copy(notiz = "Gelöscht")
        val d = stamm().copy(
            einsaetze = listOf(a),
            vorlagen = listOf(vorlageAus(a, "Sportplatz")),
            papierkorb = listOf(Geloescht(b, 1_234L)),
        )

        // App-Datei: mit Papierkorb
        val app = JsonFormat.lesen(JsonFormat.schreiben(d, mitKennung = false))
        assertEquals(d.vorlagen, app.vorlagen)
        assertEquals(d.papierkorb, app.papierkorb)
        assertEquals(d.einsaetze, app.einsaetze)

        // Backup: Vorlagen ja, Papierkorb nein
        val backup = JsonFormat.lesen(JsonFormat.schreiben(d))
        assertEquals(d.vorlagen, backup.vorlagen)
        assertTrue(backup.papierkorb.isEmpty())

        // Eine Vorlage aus einer Datei bekommt nie mehr als die erlaubten Felder.
        val geschmuggelt = JsonFormat.schreiben(d.copy(vorlagen = listOf(Vorlage("v1", "Mit Adresse", a.copy(adresse = "Musterweg 1")))))
        val gelesen = JsonFormat.lesen(geschmuggelt).vorlagen.single()
        assertEquals("", gelesen.werte.adresse)
        assertEquals("", gelesen.werte.nummer)
        assertEquals("v1", gelesen.id)
    }

    // ------------------------------------------------------------------ Alarmtext

    @Test
    fun alarmtextMitUhrzeit() {
        val a = alarmErkennen("Alarm 14:32 NOTF 11 Atemnot Einsatznummer: 4711", listOf("NOTF 11"), listOf("Atemnot"))
        assertEquals(AlarmErkennung("NOTF 11", "Atemnot", "4711", "14:32"), a)
        assertEquals("07:05", alarmErkennen("Alarmiert um 7:05 Uhr", emptyList(), emptyList()).zeit)
        assertEquals("14:32", alarmErkennen("14:32:10 Alarm", emptyList(), emptyList()).zeit)
        assertNull(alarmErkennen("am 03.11.2026, Rückruf 0170 1234567", emptyList(), emptyList()).zeit)
        assertNull(alarmErkennen("24:00", emptyList(), emptyList()).zeit)
        assertTrue(alarmErkennen("Probealarm", listOf("NOTF 11"), listOf("Atemnot")).leer)
    }

    // ------------------------------------------------------------------ Hilfen

    private companion object {
        val HEUTE = LocalDate(2026, 12, 9)

        /** Stammdaten mit ausgedachten Einträgen. */
        fun stamm(): AppDaten = AppDaten()
            .mitListe(ListenTyp.ORTE, listOf("Musterstadt", "Beispielhausen"))
            .mitListe(ListenTyp.ALARMIERUNG, listOf("NOTF 11", "NOTF 21"))
            .mitListe(ListenTyp.DRK, listOf("RTW 1", "KTW 2"))
            .copy(
                stichworte = listOf(Stichwort("Atemnot"), Stichwort("Sturz")),
                besatzung = listOf(Person("Anna Beispiel", "Rettungssanitäter"), Person("Ben Muster", "Notfallsanitäter")),
            )

        /** Vollständiger Einsatz (nichts fehlt); Zeiten passen zur Alarmzeit. */
        fun voll(nummer: String, datum: String, alarm: String = "10:00", id: String? = null): Einsatz {
            val e = Einsatz(
                nummer = nummer,
                datum = datum,
                alarmzeit = alarm,
                status3 = um(alarm, 2),
                status4 = um(alarm, 10),
                ende = um(alarm, 50),
                alarmierung = "NOTF 11",
                einsatzart = "Internistisch",
                eigenesFahrzeug = "RTW 1",
                ort = "Musterstadt",
                transport = "Nein",
                stichwort = "Atemnot",
            )
            return if (id != null) e.copy(id = id) else e
        }

        fun um(zeit: String, plusMin: Int): String {
            val (h, m) = zeit.split(":").map { it.toInt() }
            val t = (h * 60 + m + plusMin).mod(1440)
            return "%02d:%02d".format(t / 60, t % 60)
        }
    }
}
