package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.GpsStand
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.Konto
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Rechtliches
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.excel.ExcelExport
import de.firstresponder.einsatzstatistik.logik.SICHERUNG_DATEI
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.alsIsoMinute
import de.firstresponder.einsatzstatistik.logik.dauerMin
import de.firstresponder.einsatzstatistik.logik.erinnerungTitel
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.plusMinuten
import de.firstresponder.einsatzstatistik.logik.sicherungMonatsName
import de.firstresponder.einsatzstatistik.logik.zuordnungLesen
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.KalenderInfo
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.plattform.Schalter
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.Collections

/**
 * Die Funktionen aus Version 1.5.0 im Zusammenspiel mit der App: Dienste, GPS-Übernahme,
 * Schnellstart, Alarm-App, Erinnerung, Kalender, App-Sperre und automatische Sicherung.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class FunktionenViewModelTest {

    private val planer = TestCoroutineScheduler()

    @Before
    fun vorbereiten() {
        Dispatchers.setMain(UnconfinedTestDispatcher(planer))
    }

    @After
    fun aufraeumen() {
        Dispatchers.resetMain()
    }

    private fun geraet(daten: AppDaten = AppDaten.mitVorgaben(), entwurf: Entwurf? = null): FunktionsGeraet {
        val p = FunktionsGeraet(Files.createTempDirectory("funktionen").toFile())
        val speicher = Speicher(p.datenOrdner)
        speicher.speichern(daten)
        if (entwurf != null) speicher.entwurfSpeichern(entwurf)
        p.einstellungen.setzen(
            mapOf(
                "konto" to Konto("Max", "Mustermann", "max@beispiel.de", "0171 2345678", 0L, Rechtliches.STAND, 1L).alsJson(),
                "angemeldet" to true,
                "update_geprueft" to System.currentTimeMillis(),
            ),
        )
        return p
    }

    private fun vm(p: FunktionsGeraet): AppViewModel {
        val vm = AppViewModel(p)
        warten("Daten geladen") { vm.geladen }
        return vm
    }

    @Test
    fun zustimmungNachErgaenztenTexten() {
        // Wer einer älteren Fassung zugestimmt hat, wird einmal erneut gefragt – mit dem Hinweis „ergänzt“.
        val p = geraet()
        p.einstellungen.setzen(
            mapOf("konto" to Konto("Max", "Mustermann", "max@beispiel.de", "0171 2345678", 0L, "2026-12-10", 1L).alsJson()),
        )
        val vm = vm(p)
        assertTrue(vm.zustimmungNoetig)
        assertTrue(vm.zustimmungErneut)
        vm.zustimmen()
        assertFalse(vm.zustimmungNoetig)
        assertEquals(Rechtliches.STAND, vm.konto?.rechtsstand)

        // Konto aus der Zeit vor den Rechtstexten: gefragt wird auch, aber nicht als „ergänzt“.
        val q = geraet()
        q.einstellungen.setzen(
            mapOf("konto" to Konto("Max", "Mustermann", "max@beispiel.de", "0171 2345678", 0L, "", 0L).alsJson()),
        )
        val ohne = vm(q)
        assertTrue(ohne.zustimmungNoetig)
        assertFalse(ohne.zustimmungErneut)
    }

    private fun warten(was: String, bedingung: () -> Boolean) {
        val bis = System.currentTimeMillis() + 10_000
        while (!bedingung() && System.currentTimeMillis() < bis) Thread.sleep(10)
        assertTrue("Zeitüberschreitung: $was", bedingung())
    }

    private fun meldungen(vm: AppViewModel): List<String> {
        val liste = Collections.synchronizedList(mutableListOf<String>())
        CoroutineScope(Dispatchers.Unconfined).launch { vm.meldungen.collect { liste += it } }
        return liste
    }

    // ------------------------------------------------------------------ Dienste

    @Test
    fun dienstEintragenPruefenUndBeenden() {
        val p = geraet()
        val vm = vm(p)
        val jetzt = jetztLokal()
        fun um(minuten: Long) = jetzt.plusMinuten(minuten).alsIsoMinute()

        assertEquals("Bitte Datum und Uhrzeit für den Beginn eintragen.", vm.dienstSpeichern(Dienst(beginn = "")))
        assertEquals("Das Ende ist ungültig.", vm.dienstSpeichern(Dienst(beginn = um(-60), ende = "morgen")))
        assertEquals("Das Ende liegt vor dem Beginn.", vm.dienstSpeichern(Dienst(beginn = um(-60), ende = um(-120))))
        assertEquals("Ein Dienst kann höchstens 7 Tage dauern.", vm.dienstSpeichern(Dienst(beginn = um(-8 * 1440L), ende = um(-1))))
        assertEquals("Der Beginn liegt mehr als einen Tag in der Zukunft.", vm.dienstSpeichern(Dienst(beginn = um(1500))))
        assertTrue(vm.daten.value.dienste.isEmpty())

        // Dienst läuft: Angaben werden aufgeräumt.
        assertNull(vm.dienstSpeichern(Dienst(beginn = um(-120), fahrzeug = " RTW 1 ", besatzung = listOf(" Anna ", "", "Anna", "Ben"))))
        val laufend = vm.daten.value.laufenderDienst!!
        assertEquals("RTW 1", laufend.fahrzeug)
        assertEquals(listOf("Anna", "Ben"), laufend.besatzung)

        assertEquals("Es läuft schon ein Dienst – bitte zuerst beenden.", vm.dienstSpeichern(Dienst(beginn = um(-30))))
        val fehler = vm.dienstSpeichern(Dienst(beginn = um(-180), ende = um(-60)))
        assertTrue(fehler, fehler!!.startsWith("Überschneidet sich mit dem Dienst vom "))
        // Den eigenen Dienst ändern ist keine Überschneidung.
        assertNull(vm.dienstSpeichern(laufend.copy(beginn = um(-150))))
        assertNull(vm.dienstSpeichern(Dienst(beginn = um(-3000), ende = um(-2400), notiz = " Tagdienst ")))
        val dienste = vm.daten.value.dienste
        assertEquals(2, dienste.size)
        assertEquals("Nach Beginn sortiert", dienste.sortedBy { it.beginn }, dienste)
        assertEquals("Tagdienst", dienste.first().notiz)

        // Vorschlag für den nächsten Dienst und Vorbelegung eines neuen Einsatzes.
        val vorschlag = vm.dienstVorschlag()
        assertEquals("RTW 1", vorschlag.fahrzeug)
        assertEquals(listOf("Anna", "Ben"), vorschlag.besatzung)
        vm.neuerEinsatz()
        assertEquals("RTW 1", vm.entwurf!!.eigenesFahrzeug)
        assertEquals(listOf("Anna", "Ben", "", ""), vm.entwurf!!.personen)
        vm.entwurfSchliessen()
        vm.besatzungMerkenSetzen(false)
        vm.neuerEinsatz()
        assertEquals(listOf("", "", "", ""), vm.entwurf!!.personen)
        assertEquals("RTW 1", vm.entwurf!!.eigenesFahrzeug)
        vm.entwurfSchliessen()

        vm.dienstBeenden()
        assertNull(vm.daten.value.laufenderDienst)
        val beendet = vm.daten.value.dienste.first { it.id == laufend.id }
        assertTrue("Dauer ${beendet.dauerMin()}", beendet.dauerMin()!! in 149L..152L)
        warten("auf dem Gerät gespeichert") { Speicher(p.datenOrdner).laden().dienste.count { !it.laeuft } == 2 }

        vm.dienstLoeschen(beendet.id)
        assertEquals(1, vm.daten.value.dienste.size)
    }

    // ------------------------------------------------------------------ GPS

    @Test
    fun gpsErgebnisNurAufWunschUebernehmen() {
        val daten = AppDaten.mitVorgaben().let { it.mitListe(ListenTyp.ORTE, it.liste(ListenTyp.ORTE) + "Altdorf") }
        val entwurf = Entwurf(
            Einsatz(nummer = "0042", datum = heute().alsIso(), alarmzeit = "10:00", status3 = "10:02", status4 = "10:10", kilometer = 3.0, ort = "Altdorf"),
            neu = true,
            laufend = true,
            gps = GpsStand(5230.0, "Testdorf", "Hauptstraße 5", fertig = true),
        )
        val p = geraet(daten, entwurf)
        val vm = vm(p)
        assertEquals(entwurf.gps, vm.entwurfGps)

        vm.gpsUebernehmen(kilometer = true, ort = false, adresse = false)
        assertEquals(5.2, vm.entwurf!!.kilometer!!, 1e-9)
        assertEquals("Altdorf", vm.entwurf!!.ort)
        assertEquals("", vm.entwurf!!.adresse)

        vm.gpsUebernehmen(kilometer = false, ort = true, adresse = false)
        assertEquals("Testdorf", vm.entwurf!!.ort)
        assertTrue("Neuer Ort kommt in die Liste", vm.daten.value.liste(ListenTyp.ORTE).contains("Testdorf"))

        vm.gpsUebernehmen(kilometer = false, ort = false, adresse = true)
        assertEquals("Hauptstraße 5", vm.entwurf!!.adresse)
        assertEquals("Benachrichtigung bekommt den Stand", vm.entwurf, p.entwuerfe.last()?.einsatz)
    }

    @Test
    fun gpsOrtInVorhandenerSchreibweise() {
        val daten = AppDaten.mitVorgaben().let { it.mitListe(ListenTyp.ORTE, it.liste(ListenTyp.ORTE) + "TESTDORF") }
        val entwurf = Entwurf(
            Einsatz(nummer = "0042", datum = heute().alsIso(), alarmzeit = "10:00"),
            neu = true,
            laufend = true,
            gps = GpsStand(80.0, " testdorf ", "", fertig = true),
        )
        val vm = vm(geraet(daten, entwurf))
        val vorher = vm.daten.value.liste(ListenTyp.ORTE)
        vm.gpsUebernehmen(kilometer = true, ort = true, adresse = true)
        assertEquals("TESTDORF", vm.entwurf!!.ort)
        assertNull("Unter 100 m keine Kilometer", vm.entwurf!!.kilometer)
        assertEquals("", vm.entwurf!!.adresse)
        assertEquals(vorher, vm.daten.value.liste(ListenTyp.ORTE))

        // Ohne fertige Messung passiert nichts.
        val ohne = vm(geraet(entwurf = entwurf.copy(gps = GpsStand(5000.0))))
        val e = ohne.entwurf
        ohne.gpsUebernehmen(kilometer = true, ort = true, adresse = true)
        assertEquals(e, ohne.entwurf)
    }

    // ------------------------------------------------------------------ Schnellstart, Alarm-App

    @Test
    fun schnellstartUndStatusKnoepfe() {
        val alt = Einsatz(nummer = "0041", datum = "2026-12-01", alarmzeit = "10:00", eigenesFahrzeug = "RTW 1")
        val p = geraet(AppDaten.mitVorgaben().copy(einsaetze = listOf(alt)))
        val vm = vm(p)
        val m = meldungen(vm)

        vm.schnellaktion("status3")
        assertNull(vm.entwurf)
        assertTrue(m.last().startsWith("Gerade läuft kein Einsatz"))

        vm.schnellaktion(SCHNELL_START)
        assertTrue(vm.entwurfLaeuft && vm.entwurfIstNeu && vm.editorSichtbar)
        val e = vm.entwurf!!
        assertEquals("0042", e.nummer)
        assertEquals("RTW 1", e.eigenesFahrzeug)
        assertTrue(e.alarmzeit.matches(Regex("""\d{2}:\d{2}""")))
        assertEquals(true, p.entwuerfe.last()?.laufend)

        vm.schnellaktion("status3")
        val s3 = vm.entwurf!!.status3
        assertTrue(s3.isNotBlank())
        assertTrue(m.last().startsWith("Status 3: "))
        vm.schnellaktion("status3")
        assertEquals(s3, vm.entwurf!!.status3)
        assertEquals("Status 3 ist schon eingetragen", m.last())
        vm.schnellaktion("gibt es nicht")
        assertEquals(s3, vm.entwurf!!.status3)

        // Noch einmal „Neuer Einsatz“: der laufende wird nur wieder gezeigt.
        vm.editorParken()
        assertFalse(vm.editorSichtbar)
        vm.schnellaktion(SCHNELL_START)
        assertTrue(vm.editorSichtbar)
        assertEquals(e.id, vm.entwurf!!.id)

        vm.schnellaktion(SCHNELL_DIENST)
        assertTrue(vm.dienstSeiteOffen)
        vm.dienstSeiteSchliessen()

        // Aus der Erinnerung: gespeicherten Einsatz zum Vervollständigen öffnen.
        vm.entwurfSchliessen()
        vm.schnellaktion(SCHNELL_BEARBEITEN + alt.id)
        assertFalse(vm.entwurfIstNeu)
        assertEquals("0041", vm.entwurf!!.nummer)
    }

    @Test
    fun alarmAppStartetEinsatzImHintergrund() {
        val daten = AppDaten.mitVorgaben().let {
            it.mitListe(ListenTyp.ALARMIERUNG, listOf("NOTF 1", "NOTF 11")).copy(
                stichworte = listOf(Stichwort("VU"), Stichwort("PKW VU")),
                einsaetze = listOf(Einsatz(nummer = "0041", datum = "2026-12-01", alarmzeit = "10:00")),
            )
        }
        val p = geraet(daten)
        val vm = vm(p)
        val erkannt = Schnellstart.alarmAuswerten(vm.daten.value, "DIVERA: NOTF 11 – PKW VU, Einsatznummer 4711123")
        assertTrue(Schnellstart.starten(p, erkannt))
        assertTrue("Die offene App sieht den Einsatz sofort", vm.entwurfLaeuft)
        assertEquals("4711123", vm.entwurf!!.nummer)
        assertEquals("NOTF 11", vm.entwurf!!.alarmierung)
        assertEquals("PKW VU", vm.entwurf!!.stichwort)
        assertFalse("Nur ein laufender Einsatz", Schnellstart.starten(p, erkannt))
        assertEquals(true, p.entwuerfe.last()?.laufend)

        // Einstellungen der Kopplung landen dort, wo der Hintergrunddienst sie liest.
        vm.alarmSetzen(true)
        vm.alarmAppUmschalten("de.beispiel.alarm")
        vm.alarmAppUmschalten("com.beispiel.zwei")
        vm.alarmWoerterSetzen("  Alarm, Einsatz ")
        assertEquals("com.beispiel.zwei,de.beispiel.alarm", p.einstellungen.text(Schalter.ALARM_APPS, ""))
        assertEquals("Alarm, Einsatz", p.einstellungen.text(Schalter.ALARM_WOERTER, ""))
        vm.alarmAppUmschalten("de.beispiel.alarm")
        assertEquals("com.beispiel.zwei", p.einstellungen.text(Schalter.ALARM_APPS, ""))
        assertTrue(p.einstellungen.wahr(Schalter.ALARM, false))
    }

    // ------------------------------------------------------------------ Erinnerung und Kalender

    @Test
    fun erinnerungBeiLueckenNachDemSpeichern() {
        val p = geraet()
        val vm = vm(p)
        val m = meldungen(vm)
        vm.neuerEinsatz()
        vm.entwurfAendern(vm.entwurf!!.copy(alarmzeit = "10:00", alarmierung = "NOTF 11"))
        assertNull(vm.entwurfSpeichern())
        val e = vm.daten.value.einsaetze.single()
        val (id, titel, text, minuten) = p.erinnerungen.single()
        assertEquals(e.id, id)
        assertEquals(erinnerungTitel(e), titel)
        assertTrue(text, text.startsWith("Es fehlen noch: Einsatzart, Status 3"))
        assertTrue("$minuten min", minuten in 1..630)
        assertTrue(m.last(), m.last().contains("Erinnerung an 7 fehlende Angaben folgt"))

        // Vervollständigt: Erinnerung entfällt.
        vm.bearbeiten(e.id)
        vm.entwurfAendern(
            vm.entwurf!!.copy(
                einsatzart = "Internistisch", status3 = "10:02", status4 = "10:10", ende = "11:00", ort = "Musterstadt",
                transport = "Nein", stichwort = "Atemnot",
            ),
        )
        vm.entwurfSpeichern()
        assertEquals(listOf(e.id), p.erinnerungenEntfernt)
        assertEquals(1, p.erinnerungen.size)

        // Ausgeschaltet: keine Erinnerung.
        vm.erinnerungSetzen(false)
        vm.neuerEinsatz()
        vm.entwurfSpeichern()
        assertEquals(1, p.erinnerungen.size)
        assertEquals(2, p.erinnerungenEntfernt.size)

        vm.einsatzLoeschen(e.id)
        assertEquals(e.id, p.erinnerungenEntfernt.last())
    }

    @Test
    fun kalenderEintragAendernUndEntfernen() {
        val p = geraet()
        val vm = vm(p)
        assertTrue(vm.kalenderMoeglich)
        assertFalse(vm.kalenderAn)
        vm.kalenderWaehlen(KalenderInfo("k1", "Dienstlich"))
        assertTrue(vm.kalenderAn)
        assertEquals("Dienstlich", vm.kalenderName)

        vm.neuerEinsatz()
        vm.entwurfAendern(vm.entwurf!!.copy(alarmzeit = "10:00", stichwort = "Atemnot", adresse = "Hauptstraße 5", notiz = "Vertraulich"))
        vm.entwurfSpeichern()
        warten("Kalendereintrag") { p.kalender.size == 1 }
        val erster = p.kalender.single()
        assertEquals("k1", erster.kalenderId)
        assertNull(erster.bisherige)
        assertEquals("Einsatz · Atemnot", erster.titel)
        assertFalse(erster.beschreibung.contains("Hauptstraße") || erster.beschreibung.contains("Vertraulich"))
        val id = vm.daten.value.einsaetze.single().id
        warten("Zuordnung gemerkt") { zuordnungLesen(p.einstellungen.text(Schalter.KALENDER_EINTRAEGE, ""))[id] == "termin-1" }

        // Änderung: derselbe Termin wird aktualisiert, nicht doppelt angelegt.
        vm.bearbeiten(id)
        vm.entwurfAendern(vm.entwurf!!.copy(ende = "11:00"))
        vm.entwurfSpeichern()
        warten("Kalender geändert") { p.kalender.size == 2 }
        assertEquals("termin-1", p.kalender[1].bisherige)
        assertEquals(60 * 60_000L, p.kalender[1].endeMillis - p.kalender[1].beginnMillis)

        vm.einsatzLoeschen(id)
        warten("Termin entfernt") { p.kalenderEntfernt == listOf("termin-1") }
        assertTrue(zuordnungLesen(p.einstellungen.text(Schalter.KALENDER_EINTRAEGE, "")).isEmpty())

        // Ausgeschaltet: nichts mehr eintragen.
        vm.kalenderSetzen(false)
        vm.neuerEinsatz()
        vm.entwurfAendern(vm.entwurf!!.copy(alarmzeit = "12:00"))
        vm.entwurfSpeichern()
        Thread.sleep(200)
        assertEquals(2, p.kalender.size)
    }

    // ------------------------------------------------------------------ App-Sperre

    @Test
    fun sperreNachDemVerlassen() {
        val p = geraet()
        val vm = vm(p)
        assertFalse(vm.gesperrt)
        vm.sperreSetzen(true)
        vm.sperreMinutenSetzen(0)
        vm.appSichtbar()
        assertFalse("Einschalten sperrt nicht sofort", vm.gesperrt)

        vm.appVerlassen()
        vm.appSichtbar()
        assertTrue(vm.gesperrt)
        vm.entsperrt()
        assertFalse(vm.gesperrt)

        // Datei wählen, Teilen …: man kommt gleich zurück.
        vm.appVerlassen(extern = true)
        vm.appSichtbar()
        assertFalse(vm.gesperrt)

        // Die Bestätigung des Systems selbst sperrt nicht erneut.
        vm.entsperrenGestartet()
        vm.appVerlassen()
        vm.appSichtbar()
        assertFalse(vm.gesperrt)

        // Nur kurz weg bei 5 Minuten: offen.
        vm.sperreMinutenSetzen(5)
        vm.appVerlassen()
        vm.appSichtbar()
        assertFalse(vm.gesperrt)

        // App neu gestartet: gesperrt, bis bestätigt.
        val neu = vm(p)
        assertTrue(neu.gesperrt)
        neu.sperreSetzen(false)
        assertFalse(neu.gesperrt)
        assertFalse(vm(p).gesperrt)
    }

    // ------------------------------------------------------------------ Automatische Sicherung

    @Test
    fun sicherungNachAenderungen() {
        val p = geraet()
        val vm = vm(p)
        val m = meldungen(vm)
        vm.sicherungSetzen(true)
        warten("erste Sicherung") { p.sicherungen.size == 1 }
        val (inhalt, name, monat) = p.sicherungen.single()
        assertEquals(SICHERUNG_DATEI, name)
        assertEquals(sicherungMonatsName(heute()), monat)
        assertTrue(JsonFormat.istBackup(inhalt.decodeToString()))
        warten("Meldung") { m.any { it.startsWith("Sicherung gespeichert (0 Einsätze)") } }
        assertTrue(vm.sicherungZuletzt > 0)

        // Mehrere Änderungen kurz hintereinander: eine Sicherung nach kurzer Wartezeit.
        vm.neuerEinsatz()
        vm.entwurfSpeichern()
        vm.dienstSpeichern(Dienst(beginn = jetztLokal().plusMinuten(-60).alsIsoMinute()))
        planer.advanceTimeBy(1_000)
        assertEquals(1, p.sicherungen.size)
        planer.advanceTimeBy(2_500)
        warten("Sicherung nach Änderung") { p.sicherungen.size == 2 }
        val zweite = JsonFormat.lesen(p.sicherungen[1].first.decodeToString())
        assertEquals(1, zweite.einsaetze.size)
        assertEquals(1, zweite.dienste.size)

        // Fehler werden angezeigt und gemerkt.
        p.sicherungFehler = "Speicher voll"
        vm.sicherungJetzt()
        warten("Fehler gemerkt") { vm.sicherungFehler == "Speicher voll" }
        assertEquals("Speicher voll", p.einstellungen.text(Schalter.SICHERUNG_FEHLER, ""))
        p.sicherungFehler = null
        vm.sicherungJetzt(melden = false)
        warten("Fehler behoben") { vm.sicherungFehler == null }

        vm.sicherungSetzen(false)
        vm.neuerEinsatz()
        vm.entwurfSpeichern()
        planer.advanceTimeBy(5_000)
        Thread.sleep(100)
        assertEquals("Ausgeschaltet: keine weitere Sicherung", 3, p.sicherungen.size)
    }

    // ------------------------------------------------------------------ Import ohne Doppelte

    @Test
    fun excelImportUeberspringtDoppelte() {
        val vorhanden = AppDaten.mitVorgaben().copy(
            einsaetze = listOf(
                Einsatz(nummer = "1261", datum = "2026-12-05", alarmzeit = "10:00"),
                Einsatz(nummer = "1262", datum = "2026-12-06", alarmzeit = "14:30"),
            ),
            dienste = listOf(Dienst(beginn = "2026-12-05T08:00", ende = "2026-12-05T20:00")),
        )
        val datei = vorhanden.copy(
            einsaetze = listOf(
                // gleiche Nummer am gleichen Tag
                Einsatz(nummer = "1261", datum = "2026-12-05", alarmzeit = "10:05"),
                // anders geschriebene Nummer, aber gleicher Tag und gleiche Alarmzeit
                Einsatz(nummer = "01262", datum = "2026-12-06", alarmzeit = "14:30"),
                // gleiche Nummer an einem anderen Tag: neu
                Einsatz(nummer = "1261", datum = "2026-12-07", alarmzeit = "09:00", ort = "Neuort"),
                Einsatz(nummer = "1263", datum = "2026-12-08", alarmzeit = "11:00"),
                // doppelt innerhalb der Datei
                Einsatz(nummer = "1263", datum = "2026-12-08", alarmzeit = "11:00"),
            ),
            dienste = listOf(
                Dienst(beginn = "2026-12-05T08:00", ende = "2026-12-05T20:00"),
                Dienst(beginn = "2026-12-07T08:00", ende = "2026-12-07T20:00"),
            ),
        )
        val bytes = ExcelExport.schreiben(datei)
        val vm = vm(geraet(vorhanden))
        vm.dateiPruefen { bytes }
        warten("Vorschau") { vm.importVorschau != null }
        val v = vm.importVorschau as ImportVorschau.Excel
        assertEquals(3, v.doppelte)
        assertEquals(listOf("1261" to "2026-12-07", "1263" to "2026-12-08"), v.neueEinsaetze.map { it.nummer to it.datum })
        assertEquals(listOf("2026-12-07T08:00"), v.neueDienste.map { it.beginn })
        assertTrue(v.listen.getValue(ListenTyp.ORTE).contains("Neuort"))

        vm.importUebernehmen()
        assertEquals(4, vm.daten.value.einsaetze.size)
        assertEquals(2, vm.daten.value.dienste.size)
        assertNotNull(vm.daten.value.liste(ListenTyp.ORTE).firstOrNull { it == "Neuort" })
    }
}

/** Gerät für die Tests der Handy-Funktionen; merkt sich, was die App von ihm wollte. */
private class FunktionsGeraet(ordner: File) : Plattform {
    override val datenOrdner: Path = ordner.toOkioPath()
    override val tempOrdner: Path = File(ordner, "tmp").toOkioPath()
    override val einstellungen = FunktionsEinstellungen()
    override val system: String = "android"
    override val versionName: String = "1.5.0"
    override val versionNummer: Int = 7
    override val updateRepo: String = ""
    override val updateDatei: String? = ".apk"
    override val istUpdate: Boolean = false

    val entwuerfe: MutableList<Entwurf?> = Collections.synchronizedList(mutableListOf())
    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) {
        entwuerfe += entwurf
    }

    override suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort = throw IOException("Kein Internet im Test")

    override val gpsMoeglich: Boolean = true
    override val alarmKopplungMoeglich: Boolean = true
    override val kalenderMoeglich: Boolean = true

    val erinnerungen: MutableList<Erinnerung> = Collections.synchronizedList(mutableListOf())
    val erinnerungenEntfernt: MutableList<String> = Collections.synchronizedList(mutableListOf())
    override fun erinnerungPlanen(einsatzId: String, titel: String, text: String, nachMinuten: Int) {
        erinnerungen += Erinnerung(einsatzId, titel, text, nachMinuten)
    }

    override fun erinnerungEntfernen(einsatzId: String) {
        erinnerungenEntfernt += einsatzId
    }

    data class Termin(
        val kalenderId: String,
        val bisherige: String?,
        val titel: String,
        val ort: String,
        val beschreibung: String,
        val beginnMillis: Long,
        val endeMillis: Long,
    )

    val kalender: MutableList<Termin> = Collections.synchronizedList(mutableListOf())
    val kalenderEntfernt: MutableList<String> = Collections.synchronizedList(mutableListOf())
    override suspend fun kalenderListe(): List<KalenderInfo> = listOf(KalenderInfo("k1", "Dienstlich"))
    override suspend fun kalenderEintragen(
        kalenderId: String,
        bisherige: String?,
        titel: String,
        ort: String,
        beschreibung: String,
        beginnMillis: Long,
        endeMillis: Long,
    ): String {
        kalender += Termin(kalenderId, bisherige, titel, ort, beschreibung, beginnMillis, endeMillis)
        return bisherige ?: "termin-${kalender.size}"
    }

    override suspend fun kalenderEntfernen(eintrag: String) {
        kalenderEntfernt += eintrag
    }

    val sicherungen: MutableList<Triple<ByteArray, String, String>> = Collections.synchronizedList(mutableListOf())

    @Volatile
    var sicherungFehler: String? = null
    override suspend fun sicherungSchreiben(inhalt: ByteArray, name: String, monatsName: String) {
        sicherungFehler?.let { throw IOException(it) }
        sicherungen += Triple(inhalt, name, monatsName)
    }

    override suspend fun updateBereit(update: VerfuegbaresUpdate): Boolean = false
}

private data class Erinnerung(val einsatzId: String, val titel: String, val text: String, val nachMinuten: Int)

private class FunktionsEinstellungen : Einstellungen {
    private val werte = Collections.synchronizedMap(HashMap<String, Any?>())
    override fun text(name: String, sonst: String): String = werte[name] as? String ?: sonst
    override fun zahl(name: String, sonst: Long): Long = (werte[name] as? Number)?.toLong() ?: sonst
    override fun wahr(name: String, sonst: Boolean): Boolean = werte[name] as? Boolean ?: sonst
    override fun setzen(werte: Map<String, Any?>) {
        werte.forEach { (k, v) -> if (v == null) this.werte.remove(k) else this.werte[k] = v }
    }
}
