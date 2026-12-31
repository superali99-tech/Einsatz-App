package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.CheckPunkt
import de.firstresponder.einsatzstatistik.data.Checkliste
import de.firstresponder.einsatzstatistik.data.Nachweis
import de.firstresponder.einsatzstatistik.data.Verbrauch
import de.firstresponder.einsatzstatistik.logik.FristErinnerung
import de.firstresponder.einsatzstatistik.logik.auffuellListe
import de.firstresponder.einsatzstatistik.logik.plusTage
import org.junit.Assert.assertNotNull
import de.firstresponder.einsatzstatistik.data.Ziele
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.Konto
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Rechtliches
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
import de.firstresponder.einsatzstatistik.logik.Sortierung
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.plusMinuten
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.sicherheit.Verschluesselung
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.atomic.AtomicReference

/**
 * Die Funktionen aus Version 1.6.0 im Zusammenspiel mit der App: Papierkorb mit „Rückgängig“,
 * Backup mit Passwort, Einsätze an die Besatzung, Vorlagen, Kopieren, Alarmtext, Einsatz-Cockpit,
 * Daten-Check, Sortierung und Darstellung. Alle Namen, Orte und Nummern sind ausgedacht.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Version16ViewModelTest {

    private val planer = TestCoroutineScheduler()
    private val sammler = mutableListOf<Job>()

    private val haupt = TestHaupt()

    @Before
    fun vorbereiten() {
        haupt.starten(UnconfinedTestDispatcher(planer))
    }

    @After
    fun aufraeumen() {
        sammler.forEach { it.cancel() }
        haupt.beenden()
    }

    // ------------------------------------------------------------------ Papierkorb

    @Test
    fun loeschenLandetImPapierkorbUndLaesstSichZurueckholen() {
        val a = voll("4711", "2026-11-03", id = "a")
        val b = voll("4712", "2026-11-04", id = "b")
        val p = geraet(stamm().copy(einsaetze = listOf(a, b)))
        val vm = vm(p)
        val m = mitschreiben(vm)

        vm.einsaetzeLoeschen(setOf("a"))
        assertEquals(listOf("b"), vm.daten.value.einsaetze.map { it.id })
        assertEquals(listOf("a"), vm.daten.value.papierkorb.map { it.einsatz.id })
        assertTrue("a" in p.erinnerungenEntfernt)
        val meldung = m.aktionen.last()
        assertEquals("Einsatz 4711 gelöscht", meldung.text)
        assertEquals("Rückgängig", meldung.knopf)

        // „Rückgängig“ in der Meldung
        meldung.aktion()
        assertEquals(setOf("a", "b"), vm.daten.value.einsaetze.map { it.id }.toSet())
        assertTrue(vm.daten.value.papierkorb.isEmpty())
        assertEquals("Einsatz 4711 ist wieder da", m.texte.last())

        // Mehrere auf einmal; der Papierkorb bleibt nach einem Neustart erhalten.
        vm.einsaetzeLoeschen(setOf("a", "b"))
        assertEquals("2 Einsätze gelöscht", m.aktionen.last().text)
        assertTrue(vm.daten.value.einsaetze.isEmpty())
        warten("Papierkorb gespeichert") { Speicher(p.datenOrdner).laden().papierkorb.size == 2 }
        val neu = vm(p)
        assertEquals(2, neu.daten.value.papierkorb.size)

        // Aus dem Papierkorb zurückholen, einzeln endgültig löschen, leeren
        neu.papierkorbOeffnen()
        assertTrue(neu.papierkorbOffen)
        val n = mitschreiben(neu)
        neu.zurueckholen(setOf("b"))
        assertEquals(listOf("b"), neu.daten.value.einsaetze.map { it.id })
        assertEquals("Einsatz 4712 ist wieder da", n.texte.last())
        neu.endgueltigLoeschen("a")
        assertTrue(neu.daten.value.papierkorb.isEmpty())
        neu.einsaetzeLoeschen(setOf("b"))
        neu.papierkorbLeeren()
        assertTrue(neu.daten.value.papierkorb.isEmpty())
        assertEquals("1 Einsatz endgültig gelöscht", n.texte.last())
        neu.papierkorbSchliessen()
        assertFalse(neu.papierkorbOffen)
    }

    @Test
    fun loeschenSchliesstDenOffenenEinsatz() {
        val a = voll("4711", "2026-11-03", id = "a")
        val vm = vm(geraet(stamm().copy(einsaetze = listOf(a))))
        vm.bearbeiten("a")
        assertEquals("a", vm.entwurf?.id)
        vm.einsatzLoeschen("a")
        assertNull(vm.entwurf)
        assertFalse(vm.editorSichtbar)
    }

    // ------------------------------------------------------------------ Backup mit Passwort

    @Test
    fun backupMitPasswort() {
        val p = geraet(stamm().copy(einsaetze = listOf(voll("4711", "2026-11-03"))))
        val vm = vm(p)
        val m = mitschreiben(vm)

        assertEquals("Mindestens 8 Zeichen", vm.backupPasswortSetzen("kurz", "kurz"))
        assertEquals("Die beiden Passwörter sind nicht gleich", vm.backupPasswortSetzen("Probe-Wort-1", "Probe-Wort-2"))
        assertFalse(vm.backupPasswortAn)
        assertNull(vm.backupPasswortSetzen("Probe-Wort-1", "Probe-Wort-1"))
        warten("Passwort gesetzt") { vm.backupPasswortAn && !vm.arbeitet }
        assertEquals("Backups werden ab jetzt mit Passwort verschlüsselt", m.texte.last())
        // Gemerkt wird nur der abgeleitete Schlüssel – nie das Passwort.
        assertTrue(p.einstellungen.alle().values.none { it.toString().contains("Probe-Wort-1") })

        val datei = AtomicReference<ByteArray?>(null)
        vm.backupSpeichern { bytes -> datei.set(bytes); true }
        warten("Backup gespeichert") { datei.get() != null && !vm.arbeitet }
        val text = datei.get()!!.decodeToString()
        assertTrue(Verschluesselung.istVerschluesselt(text))
        assertFalse(text.contains("4711"))
        assertFalse(text.contains("Musterstadt"))
        assertTrue(m.texte.last().endsWith("mit Passwort)"))

        // Auf demselben Handy geht das eigene Backup ohne Passwort auf.
        vm.dateiPruefen { datei.get()!! }
        warten("Vorschau") { vm.importVorschau != null && !vm.arbeitet }
        assertNull(vm.passwortAbfrage)
        assertEquals(listOf("4711"), (vm.importVorschau as ImportVorschau.Backup).daten.einsaetze.map { it.nummer })
        vm.importVerwerfen()

        // Auf einem anderen Handy wird nach dem Passwort gefragt.
        val anderes = vm(geraet())
        anderes.dateiPruefen { datei.get()!! }
        warten("Passwortabfrage") { anderes.passwortAbfrage != null && !anderes.arbeitet }
        anderes.passwortEingeben("Falsches-Wort")
        warten("Fehler") { anderes.passwortAbfrage?.fehler != null && !anderes.arbeitet }
        assertEquals("Falsches Passwort oder beschädigte Datei", anderes.passwortAbfrage?.fehler)
        assertNull(anderes.importVorschau)
        anderes.passwortEingeben("Probe-Wort-1")
        warten("Vorschau nach Passwort") { anderes.importVorschau != null && !anderes.arbeitet }
        assertNull(anderes.passwortAbfrage)
        anderes.importUebernehmen()
        assertEquals(listOf("4711"), anderes.daten.value.einsaetze.map { it.nummer })

        // Abbrechen schließt die Abfrage.
        anderes.dateiPruefen { datei.get()!! }
        warten("Passwortabfrage 2") { anderes.passwortAbfrage != null && !anderes.arbeitet }
        anderes.passwortAbbrechen()
        assertNull(anderes.passwortAbfrage)

        // Wieder aus: Backups sind wieder lesbares JSON.
        vm.backupPasswortAus()
        assertFalse(vm.backupPasswortAn)
        datei.set(null)
        vm.backupSpeichern { bytes -> datei.set(bytes); true }
        warten("Backup ohne Passwort") { datei.get() != null && !vm.arbeitet }
        assertTrue(JsonFormat.istBackup(datei.get()!!.decodeToString()))
    }

    // ------------------------------------------------------------------ Einsätze an die Besatzung

    @Test
    fun einsaetzeAnDieBesatzungSchicken() {
        val e = voll("4711", "2026-11-03").copy(
            adresse = "Musterweg 1",
            notiz = "Hund im Haus",
            person1 = "Anna Beispiel",
            person2 = "Ben Muster",
        )
        val vm = vm(geraet(stamm().copy(einsaetze = listOf(e))))

        val teilen = vm.einsaetzeTeilen(listOf(e.id))!!
        assertEquals("Einsatz 4711", teilen.betreff)
        assertTrue(teilen.text.contains("Adresse und Notizen sind nicht dabei"))
        val datei = teilen.dateien.single()
        assertEquals("Einsatz-4711.json", datei.name)
        val inhalt = datei.inhalt.decodeToString()
        assertFalse(inhalt.contains("Musterweg"))
        assertFalse(inhalt.contains("Hund im Haus"))
        assertTrue(inhalt.contains("Max Mustermann"))
        assertNull(vm.einsaetzeTeilen(listOf("gibt-es-nicht")))

        // Kollegin mit leerer Liste übernimmt die Datei.
        val kollegin = vm(geraet(AppDaten.mitVorgaben()))
        val m = mitschreiben(kollegin)
        kollegin.dateiPruefen { datei.inhalt }
        warten("Vorschau") { kollegin.importVorschau != null && !kollegin.arbeitet }
        val v = kollegin.importVorschau as ImportVorschau.Excel
        assertEquals("Max Mustermann", v.von)
        assertEquals(1, v.neueEinsaetze.size)
        assertEquals(2, v.neuePersonen)
        kollegin.importUebernehmen()
        assertEquals("1 Einsatz von Max Mustermann übernommen", m.texte.last())
        val x = kollegin.daten.value.einsaetze.single()
        assertEquals("4711", x.nummer)
        assertEquals("", x.adresse)
        assertEquals("", x.notiz)
        assertNotEquals(e.id, x.id)
        assertEquals("Rettungssanitäter", kollegin.daten.value.besatzung.single { it.name == "Anna Beispiel" }.qualifikation)

        // Ein zweites Mal: wird als doppelt erkannt.
        kollegin.dateiPruefen { datei.inhalt }
        warten("Vorschau 2") { kollegin.importVorschau != null && !kollegin.arbeitet }
        val v2 = kollegin.importVorschau as ImportVorschau.Excel
        assertEquals(0, v2.neueEinsaetze.size)
        assertEquals(1, v2.doppelte)

        // Mehrere Einsätze
        val f = voll("4712", "2026-11-04")
        val beide = vm(geraet(stamm().copy(einsaetze = listOf(e, f)))).einsaetzeTeilen(listOf(f.id, e.id))!!
        assertEquals("2 Einsätze", beide.betreff)
        assertEquals("Einsaetze-2.json", beide.dateien.single().name)
    }

    // ------------------------------------------------------------------ Vorlagen und Kopieren

    @Test
    fun vorlagenSpeichernAnwendenUmbenennenLoeschen() {
        val vm = vm(geraet(stamm()))
        val m = mitschreiben(vm)

        assertNull(vm.vorlageSpeichern("Ohne Formular")) // kein Einsatz offen: nichts passiert
        assertTrue(vm.daten.value.vorlagen.isEmpty())

        vm.neuerEinsatz()
        assertEquals("Bitte einen Namen eingeben", vm.vorlageSpeichern("  "))
        assertTrue(vm.vorlageSpeichern("Sportplatz")!!.startsWith("Erst etwas eintragen"))
        vm.entwurfAendern(
            vm.entwurf!!.copy(ort = "Musterstadt", stichwort = "Sturz", eigenesFahrzeug = "KTW 2", alarmzeit = "10:00", notiz = "Nur hier"),
        )
        assertNull(vm.vorlageSpeichern("Sportplatz"))
        assertEquals("Vorlage „Sportplatz“ gespeichert", m.texte.last())
        val v = vm.daten.value.vorlagen.single()
        assertEquals("", v.werte.alarmzeit)
        assertEquals("", v.werte.notiz)
        assertEquals("", v.werte.nummer)
        assertEquals("Musterstadt", v.werte.ort)

        // Gleicher Name (Groß/klein egal): die Vorlage wird ersetzt.
        vm.entwurfAendern(vm.entwurf!!.copy(ort = "Beispielhausen"))
        assertNull(vm.vorlageSpeichern("sportplatz"))
        assertEquals("Vorlage „sportplatz“ aktualisiert", m.texte.last())
        assertEquals(v.id, vm.daten.value.vorlagen.single().id)
        assertEquals("Beispielhausen", vm.daten.value.vorlagen.single().werte.ort)
        vm.entwurfSchliessen()

        vm.neuerEinsatz()
        vm.entwurfAendern(vm.entwurf!!.copy(ort = "Neudorf", stichwort = "Atemnot"))
        assertNull(vm.vorlageSpeichern("Neudorf"))
        vm.entwurfSchliessen()
        val (erste, zweite) = vm.daten.value.vorlagen
        assertEquals("Diesen Namen gibt es schon", vm.vorlageUmbenennen(zweite.id, "SPORTPLATZ"))
        assertEquals("Bitte einen Namen eingeben", vm.vorlageUmbenennen(zweite.id, " "))
        assertNull(vm.vorlageUmbenennen(zweite.id, "Dorffest"))
        assertEquals("Dorffest", vm.daten.value.vorlagen[1].name)

        // Neuer Einsatz gleich mit Vorlage – gilt nicht als „geändert“.
        vm.neuerEinsatzMitVorlage(erste.id)
        assertEquals("Beispielhausen", vm.entwurf!!.ort)
        assertEquals("Sturz", vm.entwurf!!.stichwort)
        assertEquals("KTW 2", vm.entwurf!!.eigenesFahrzeug)
        assertEquals(heute().alsIso(), vm.entwurf!!.datum)
        assertFalse(vm.entwurfGeaendert)
        vm.entwurfSchliessen()

        // Vorlage in den offenen Einsatz einsetzen
        vm.neuerEinsatz()
        vm.vorlageAnwenden(zweite.id)
        assertEquals("Neudorf", vm.entwurf!!.ort)
        assertEquals("Vorlage „Dorffest“ eingesetzt", m.texte.last())
        vm.entwurfSchliessen()

        // Löschen mit „Rückgängig“ – an die alte Stelle
        vm.vorlageLoeschen(erste.id)
        assertEquals(listOf(zweite.id), vm.daten.value.vorlagen.map { it.id })
        val rueck = m.aktionen.last()
        assertEquals("Rückgängig", rueck.knopf)
        rueck.aktion()
        assertEquals(listOf(erste.id, zweite.id), vm.daten.value.vorlagen.map { it.id })
        rueck.aktion() // zweimal tippen schadet nicht
        assertEquals(2, vm.daten.value.vorlagen.size)
    }

    @Test
    fun einsatzKopieren() {
        val a = voll("4711", "2026-11-03", id = "a").copy(adresse = "Musterweg 1", notiz = "Hund im Haus", person1 = "Anna Beispiel")
        val vm = vm(geraet(stamm().copy(einsaetze = listOf(a))))

        vm.einsatzKopieren("a")
        val k = vm.entwurf!!
        assertNotEquals("a", k.id)
        assertEquals("4712", k.nummer)
        assertEquals(heute().alsIso(), k.datum)
        assertEquals("", k.alarmzeit)
        assertEquals("", k.adresse)
        assertEquals("", k.notiz)
        assertEquals("Musterstadt", k.ort)
        assertEquals("Anna Beispiel", k.person1)
        assertTrue(vm.editorSichtbar)

        // Während ein Einsatz offen ist, kommt nur der Hinweis.
        vm.einsatzKopieren("a")
        assertTrue(vm.laufendHinweis)
        assertEquals(k.id, vm.entwurf!!.id)
    }

    // ------------------------------------------------------------------ Alarmtext und Cockpit

    @Test
    fun alarmtextStartetLaufendenEinsatz() {
        val vm = vm(geraet(stamm()))
        val m = mitschreiben(vm)

        vm.alarmTextOeffnen("aus dem Teilen-Menü")
        assertEquals("aus dem Teilen-Menü", vm.alarmTextDialog)
        val t = jetztLokal().plusMinuten(-10)
        val zeit = "%02d:%02d".format(t.hour, t.minute)
        vm.alarmTextUebernehmen("Alarm $zeit NOTF 11 Atemnot Einsatznummer: 4711")

        assertNull(vm.alarmTextDialog)
        val e = vm.entwurf!!
        assertEquals("4711", e.nummer)
        assertEquals("NOTF 11", e.alarmierung)
        assertEquals("Atemnot", e.stichwort)
        assertEquals(zeit, e.alarmzeit)
        assertEquals(t.date.alsIso(), e.datum)
        assertTrue(vm.entwurfLaeuft)
        assertTrue(vm.cockpitOffen)
        assertEquals("Erkannt: Stichwort Atemnot · NOTF 11 · Nr. 4711", m.texte.last())
        vm.entwurfSchliessen()

        // Eine Uhrzeit von vor fünf Stunden ist nicht die Alarmzeit.
        val alt = jetztLokal().plusMinuten(-300)
        val altZeit = "%02d:%02d".format(alt.hour, alt.minute)
        vm.alarmTextUebernehmen("Alarm $altZeit Probe")
        assertNotEquals(altZeit, vm.entwurf!!.alarmzeit)
        assertEquals("Im Text wurde nichts aus deinen Listen erkannt", m.texte.last())
        vm.entwurfSchliessen()

        // Offener Einsatz: nur leere Felder werden ergänzt, kein Cockpit.
        vm.neuerEinsatz()
        vm.entwurfAendern(vm.entwurf!!.copy(ort = "Beispielhausen"))
        vm.alarmTextUebernehmen("NOTF 21 Sturz")
        assertEquals("NOTF 21", vm.entwurf!!.alarmierung)
        assertEquals("Sturz", vm.entwurf!!.stichwort)
        assertEquals("Beispielhausen", vm.entwurf!!.ort)
        assertFalse(vm.cockpitOffen)
        assertEquals("Erkannt: Stichwort Sturz · NOTF 21", m.texte.last())
    }

    @Test
    fun cockpitBisZumEnde() {
        val vm = vm(geraet(stamm()))
        val m = mitschreiben(vm)

        // Ohne laufenden Einsatz kein Cockpit
        vm.neuerEinsatz()
        vm.cockpitOeffnen()
        assertFalse(vm.cockpitOffen)
        vm.entwurfSchliessen()

        vm.einsatzStarten()
        assertTrue(vm.cockpitOffen)
        vm.cockpitAktion(EinsatzAktion.STATUS3)
        assertTrue(vm.entwurf!!.status3.isNotBlank())
        vm.cockpitZuruecknehmen(EinsatzAktion.STATUS3) // vertippt
        assertEquals("", vm.entwurf!!.status3)
        vm.cockpitSchliessen()
        assertFalse(vm.cockpitOffen)
        vm.cockpitOeffnen()
        assertTrue(vm.cockpitOffen)

        vm.cockpitAktion(EinsatzAktion.ENDE)
        assertFalse(vm.cockpitOffen)
        assertTrue(vm.editorSichtbar)
        assertTrue(vm.entwurf!!.ende.isNotBlank())
        assertTrue(m.texte.last().startsWith("Einsatzende ${vm.entwurf!!.ende}"))
    }

    // ------------------------------------------------------------------ Daten-Check

    @Test
    fun datenCheckRepariert() {
        val a = voll("4711", "2026-11-03", id = "a")
        val b = a.copy(id = "b", stichwort = "")
        val c = voll("4712", "2026-11-04", id = "c").copy(ort = "musterstadt")
        val d = voll("4713", "2026-11-05", id = "d").copy(ort = "Neudorf")
        val vm = vm(geraet(stamm().copy(einsaetze = listOf(a, b, c, d))))
        val m = mitschreiben(vm)

        vm.datenCheckOeffnen()
        assertTrue(vm.datenCheckOffen)

        vm.doppelteEntfernen()
        assertEquals(setOf("a", "c", "d"), vm.daten.value.einsaetze.map { it.id }.toSet())
        assertEquals(listOf("b"), vm.daten.value.papierkorb.map { it.einsatz.id })
        assertEquals("Einsatz 4711 gelöscht", m.aktionen.last().text)

        vm.schreibweisenAngleichen()
        assertEquals("Musterstadt", vm.daten.value.einsaetze.single { it.id == "c" }.ort)
        assertEquals("1 Eintrag angeglichen", m.aktionen.last().text)
        m.aktionen.last().aktion() // Rückgängig
        assertEquals("musterstadt", vm.daten.value.einsaetze.single { it.id == "c" }.ort)

        vm.unbekannteAufnehmen()
        assertTrue("Neudorf" in vm.daten.value.liste(ListenTyp.ORTE))
        assertEquals("1 Eintrag in die Stammdaten aufgenommen", m.texte.last())

        vm.datenCheckSchliessen()
        assertFalse(vm.datenCheckOffen)
    }

    // ------------------------------------------------------------------ Sortierung und Darstellung

    @Test
    fun sortierungFarbeUndSchriftBleibenGemerkt() {
        val p = geraet(stamm())
        val vm = vm(p)
        assertEquals(Sortierung.NEUESTE, vm.sortierung)
        vm.sortierungSetzen(Sortierung.DAUER)
        vm.akzentSetzen(Akzent.LILA)
        vm.schriftSetzen(Schriftgroesse.SEHR_GROSS)

        val wieder = vm(p)
        assertEquals(Sortierung.DAUER, wieder.sortierung)
        assertEquals(Akzent.LILA, wieder.akzent)
        assertEquals(Schriftgroesse.SEHR_GROSS, wieder.schrift)
    }

    // ------------------------------------------------------------------ Aussehen (1.9.0)

    @Test
    fun aussehenBleibtGemerktUndWirdMitAllenDatenGeloescht() {
        val p = geraet()
        val vm = vm(p)
        val nachts = LocalTime(23, 0)
        val neujahr = LocalDate(2027, 1, 1)
        assertEquals(Nachtmodus.AUS, vm.nachtmodus)
        assertFalse(vm.nachtAktiv(nachts))
        assertTrue(vm.bunteKarten)
        assertFalse(vm.grosseKnoepfe)
        assertTrue(vm.festlichAktiv(neujahr))
        assertFalse(vm.festlichAktiv(LocalDate(2027, 2, 1)))

        vm.nachtmodusSetzen(Nachtmodus.AUTO)
        assertTrue(vm.nachtAktiv(nachts))
        assertFalse(vm.nachtAktiv(LocalTime(12, 0)))
        vm.nachtZeitSetzen(von = "23:30")
        assertFalse(vm.nachtAktiv(nachts))
        vm.bunteKartenSetzen(false)
        vm.grosseKnoepfeSetzen(true)
        vm.festlichSetzen(false, neujahr)

        val wieder = vm(p)
        assertEquals(Nachtmodus.AUTO, wieder.nachtmodus)
        assertEquals("23:30", wieder.nachtVon)
        assertEquals("06:00", wieder.nachtBis)
        assertFalse(wieder.bunteKarten)
        assertTrue(wieder.grosseKnoepfe)
        assertFalse(wieder.festlichAktiv(neujahr))
        // Ausgeschaltet gilt nur für dieses Neujahr.
        assertTrue(wieder.festlichAktiv(LocalDate(2028, 1, 1)))
        wieder.festlichSetzen(true, neujahr)
        assertTrue(wieder.festlichAktiv(neujahr))
        wieder.nachtmodusSetzen(Nachtmodus.AN)
        assertTrue(wieder.nachtAktiv(LocalTime(12, 0)))

        wieder.allesLoeschen()
        warten("zurückgesetzt") { wieder.nachtmodus == Nachtmodus.AUS && !wieder.grosseKnoepfe }
        assertEquals("21:00", wieder.nachtVon)
        assertTrue(wieder.bunteKarten)
        val danach = vm(p)
        assertEquals(Nachtmodus.AUS, danach.nachtmodus)
        assertEquals("21:00", danach.nachtVon)
        assertTrue(danach.bunteKarten)
        assertFalse(danach.grosseKnoepfe)
    }

    // ------------------------------------------------------------------ 1.10.0: Abzeichen und Ziele

    @Test
    fun neuesAbzeichenWirdGemeldet() {
        val p = geraet(stamm().copy(einsaetze = (1..9).map { voll("$it", "2026-03-0$it") }))
        val vm = vm(p)
        val m = mitschreiben(vm)
        vm.neuerEinsatz()
        vm.entwurfAendern(vm.entwurf!!.copy(nummer = "10", datum = "2026-03-10", alarmzeit = "12:00", ort = "Musterstadt"))
        assertEquals(null, vm.entwurfSpeichern())
        warten("Abzeichen") { m.aktionen.any { "10 Einsätze" in it.text } }
        val hinweis = m.aktionen.first { "10 Einsätze" in it.text }
        assertTrue(hinweis.text, hinweis.text.startsWith("Neue"))
        assertEquals(null, vm.extraSeite)
        hinweis.aktion()
        assertEquals(ExtraSeite.ERFOLGE, vm.extraSeite)
        vm.extraSeiteSchliessen()
        assertEquals(null, vm.extraSeite)

        // Eine Änderung ohne neue Stufe meldet nichts.
        val vorher = m.aktionen.size
        vm.bearbeiten(vm.daten.value.einsaetze.first { it.nummer == "10" }.id)
        vm.entwurfAendern(vm.entwurf!!.copy(notiz = "Nachtrag"))
        vm.entwurfSpeichern()
        Thread.sleep(300)
        assertEquals(vorher, m.aktionen.size)
    }

    @Test
    fun zieleBleibenNachNeustart() {
        val p = geraet()
        val vm = vm(p)
        val m = mitschreiben(vm)
        vm.zieleSetzen(Ziele(stundenMonat = 40, einsaetzeJahr = 100))
        assertEquals("Ziele gespeichert", m.texte.last())
        warten("gespeichert") { Speicher(p.datenOrdner).laden().ziele.stundenMonat == 40 }
        val wieder = vm(p)
        assertEquals(Ziele(stundenMonat = 40, einsaetzeJahr = 100), wieder.daten.value.ziele)
        wieder.zieleSetzen(Ziele())
        assertTrue(wieder.daten.value.ziele.leer)
    }

    // ------------------------------------------------------------------ Neu in 1.11.0

    @Test
    fun einsatzPerSpracheFuelltDasFormular() {
        val vm = vm(geraet())
        val m = mitschreiben(vm)
        vm.spracheOeffnen()
        vm.spracheUebernehmen("Sturz, männlich, 12 Kilometer")
        assertFalse(vm.spracheOffen)
        assertTrue(vm.editorSichtbar)
        assertEquals("Sturz", vm.entwurf!!.stichwort)
        assertEquals(12.0, vm.entwurf!!.kilometer!!, 0.0)
        assertTrue(m.texte.last(), m.texte.last().startsWith("Übernommen: "))
        // Noch einmal sprechen ergänzt denselben Einsatz.
        val id = vm.entwurf!!.id
        vm.spracheUebernehmen("Transport ja")
        assertEquals(id, vm.entwurf!!.id)
        assertEquals("Ja", vm.entwurf!!.transport)
        assertEquals("Sturz", vm.entwurf!!.stichwort)
        val vorher = vm.entwurf
        vm.spracheUebernehmen("bla bla")
        assertEquals(vorher, vm.entwurf)
    }

    @Test
    fun checklisteAbhakenAbschliessenUndZuruecknehmen() {
        val p = geraet()
        val vm = vm(p)
        val m = mitschreiben(vm)
        val l = Checkliste(id = "l1", name = " Fahrzeugcheck ", punkte = listOf(CheckPunkt("Tank"), CheckPunkt(" "), CheckPunkt("Funk")), beiDienstbeginn = true)
        assertEquals("Bitte einen Namen eingeben", vm.checklisteSpeichern(l.copy(name = " ")))
        assertEquals("Bitte mindestens einen Punkt eintragen", vm.checklisteSpeichern(l.copy(punkte = emptyList())))
        assertNull(vm.checklisteSpeichern(l))
        assertEquals("Eine Liste mit diesem Namen gibt es schon", vm.checklisteSpeichern(l.copy(id = "l2", name = "fahrzeugcheck")))
        fun liste() = vm.daten.value.checklisten.single()
        assertEquals("Fahrzeugcheck" to 2, liste().name to liste().punkte.size)
        vm.checkPunktSetzen("l1", 1, true)
        assertEquals(listOf(false, true), liste().punkte.map { it.erledigt })
        vm.checklisteAbschliessen("l1")
        assertEquals(0 to 1, liste().punkte.count { it.erledigt } to liste().verlauf.size)
        m.aktionen.last().aktion()
        assertEquals(1 to 0, liste().punkte.count { it.erledigt } to liste().verlauf.size)
        // Dienst beginnt: die offene Liste wird angeboten.
        assertNull(vm.dienstSpeichern(vm.dienstVorschlag()))
        assertEquals("Dienst läuft – Fahrzeugcheck steht an", m.aktionen.last().text)
        m.aktionen.last().aktion()
        assertEquals(ExtraSeite.CHECKLISTEN, vm.extraSeite)
        vm.checklisteLoeschen("l1")
        assertTrue(vm.daten.value.checklisten.isEmpty())
        m.aktionen.last().aktion()
        assertEquals("l1", liste().id)
        warten("gespeichert") { Speicher(p.datenOrdner).laden().checklisten.size == 1 }
    }

    @Test
    fun auffuellenMitRueckgaengigAuchImOffenenFormular() {
        val e = Einsatz(id = "e1", nummer = "1", datum = "2026-12-05", material = listOf(Verbrauch("Pflaster", 2), Verbrauch("AED-Pads")))
        val vm = vm(geraet(stamm().copy(einsaetze = listOf(e))))
        val m = mitschreiben(vm)
        fun offen() = auffuellListe(vm.daten.value.einsaetze).map { it.name }
        vm.bearbeiten("e1")
        vm.materialAufgefuellt("Pflaster")
        assertEquals(listOf("AED-Pads"), offen())
        assertTrue(vm.entwurf!!.material.first().aufgefuellt)
        m.aktionen.last().aktion()
        assertEquals(listOf("Pflaster", "AED-Pads"), offen())
        assertFalse(vm.entwurf!!.material.first().aufgefuellt)
        vm.materialAufgefuellt(null)
        assertTrue(offen().isEmpty())
        val meldungen = m.aktionen.size
        vm.materialAufgefuellt(null)
        assertEquals(meldungen, m.aktionen.size)
    }

    @Test
    fun fristenWerdenGeplantUndGeprueft() {
        val p = geraet()
        val vm = vm(p)
        val m = mitschreiben(vm)
        assertTrue(p.fristen.isEmpty())
        val bis = heute().plusTage(100).alsIso()
        val n = Nachweis(id = "n1", titel = "Führerschein-Kontrolle", datum = heute().alsIso(), gueltigBis = bis)
        assertEquals("Bitte eintragen, worum es geht", vm.nachweisSpeichern(n.copy(titel = " ")))
        assertEquals("Das Ablaufdatum liegt vor dem Datum", vm.nachweisSpeichern(n.copy(gueltigBis = heute().plusTage(-1).alsIso())))
        assertNotNull(vm.nachweisSpeichern(n.copy(stunden = 0.0)))
        assertTrue(p.fristen.isEmpty())
        assertNull(vm.nachweisSpeichern(n))
        assertEquals(listOf("n1-30", "n1-7", "n1-0"), p.fristen.map { it.id })
        // Nach einem Neustart wird neu geplant, nach dem Löschen nicht mehr erinnert.
        warten("gespeichert") { Speicher(p.datenOrdner).laden().nachweise.size == 1 }
        p.fristen = emptyList()
        val wieder = vm(p)
        warten("geplant") { p.fristen.size == 3 }
        wieder.nachweisLoeschen("n1")
        assertTrue(p.fristen.isEmpty())
        vm.schnellaktion(SCHNELL_FRISTEN)
        assertEquals(ExtraSeite.FRISTEN, vm.extraSeite)
        assertEquals("„Führerschein-Kontrolle“ gespeichert", m.texte.last())
    }

    // ------------------------------------------------------------------ Hilfen

    private class Mitschrift {
        val texte: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val aktionen: MutableList<AktionsMeldung> = Collections.synchronizedList(mutableListOf())
    }

    private fun mitschreiben(vm: AppViewModel): Mitschrift {
        val m = Mitschrift()
        sammler += CoroutineScope(Dispatchers.Unconfined).launch { vm.meldungen.collect { m.texte += it } }
        sammler += CoroutineScope(Dispatchers.Unconfined).launch { vm.aktionsMeldungen.collect { m.aktionen += it } }
        return m
    }

    private fun geraet(daten: AppDaten = stamm()): Geraet16 {
        val p = Geraet16(Files.createTempDirectory("version16").toFile())
        Speicher(p.datenOrdner).speichern(daten)
        p.einstellungen.setzen(
            mapOf(
                "konto" to Konto("Max", "Mustermann", "max@beispiel.de", "0171 2345678", 0L, Rechtliches.STAND, 1L).alsJson(),
                "angemeldet" to true,
                "update_geprueft" to System.currentTimeMillis(),
            ),
        )
        return p
    }

    private fun vm(p: Geraet16): AppViewModel {
        val vm = haupt.vm(p)
        warten("Daten geladen") { vm.geladen }
        return vm
    }

    private fun warten(was: String, bedingung: () -> Boolean) {
        val bis = System.currentTimeMillis() + 20_000
        while (!bedingung() && System.currentTimeMillis() < bis) Thread.sleep(10)
        assertTrue("Zeitüberschreitung: $was", bedingung())
    }

    private companion object {
        fun stamm(): AppDaten = AppDaten()
            .mitListe(ListenTyp.ORTE, listOf("Musterstadt", "Beispielhausen"))
            .mitListe(ListenTyp.ALARMIERUNG, listOf("NOTF 11", "NOTF 21"))
            .mitListe(ListenTyp.DRK, listOf("RTW 1", "KTW 2"))
            .copy(
                stichworte = listOf(Stichwort("Atemnot"), Stichwort("Sturz")),
                besatzung = listOf(Person("Anna Beispiel", "Rettungssanitäter"), Person("Ben Muster", "Notfallsanitäter")),
            )

        fun voll(nummer: String, datum: String, id: String? = null): Einsatz {
            val e = Einsatz(
                nummer = nummer,
                datum = datum,
                alarmzeit = "10:00",
                status3 = "10:02",
                status4 = "10:10",
                ende = "10:50",
                alarmierung = "NOTF 11",
                einsatzart = "Internistisch",
                eigenesFahrzeug = "RTW 1",
                ort = "Musterstadt",
                transport = "Nein",
                stichwort = "Atemnot",
            )
            return if (id != null) e.copy(id = id) else e
        }
    }
}

private class Geraet16(ordner: File) : Plattform {
    override val datenOrdner: Path = ordner.toOkioPath()
    override val tempOrdner: Path = File(ordner, "tmp").toOkioPath()
    override val einstellungen = Einstellungen16()
    override val system: String = "android"
    override val versionName: String = "1.6.0"
    override val versionNummer: Int = 8
    override val updateRepo: String = ""
    override val updateDatei: String? = ".apk"
    override val istUpdate: Boolean = false

    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) {}

    override suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort = throw IOException("Kein Internet im Test")

    val erinnerungenEntfernt: MutableList<String> = Collections.synchronizedList(mutableListOf())
    override fun erinnerungEntfernen(einsatzId: String) {
        erinnerungenEntfernt += einsatzId
    }

    @Volatile
    var fristen: List<FristErinnerung> = emptyList()
    override fun fristenPlanen(erinnerungen: List<FristErinnerung>) {
        fristen = erinnerungen
    }

    override suspend fun updateBereit(update: VerfuegbaresUpdate): Boolean = false
}

private class Einstellungen16 : Einstellungen {
    private val werte = Collections.synchronizedMap(HashMap<String, Any?>())
    fun alle(): Map<String, Any?> = synchronized(werte) { HashMap(werte) }
    override fun text(name: String, sonst: String): String = werte[name] as? String ?: sonst
    override fun zahl(name: String, sonst: Long): Long = (werte[name] as? Number)?.toLong() ?: sonst
    override fun wahr(name: String, sonst: Boolean): Boolean = werte[name] as? Boolean ?: sonst
    override fun setzen(werte: Map<String, Any?>) {
        werte.forEach { (k, v) -> if (v == null) this.werte.remove(k) else this.werte[k] = v }
    }
}
