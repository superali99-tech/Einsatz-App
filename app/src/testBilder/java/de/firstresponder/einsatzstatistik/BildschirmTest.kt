package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.MehrKarte
import de.firstresponder.einsatzstatistik.MehrSeite
import de.firstresponder.einsatzstatistik.ui.UpdateBalken
import de.firstresponder.einsatzstatistik.update.ladeanzeige
import de.firstresponder.einsatzstatistik.ui.NachweisDialog
import de.firstresponder.einsatzstatistik.ui.ChecklisteDialog
import de.firstresponder.einsatzstatistik.logik.sprachBeispiel
import de.firstresponder.einsatzstatistik.ui.ChecklistenSeite
import de.firstresponder.einsatzstatistik.ui.MaterialSeite
import de.firstresponder.einsatzstatistik.ui.FristenSeite
import de.firstresponder.einsatzstatistik.ui.SpracheDialog
import de.firstresponder.einsatzstatistik.ui.MaterialFelder
import de.firstresponder.einsatzstatistik.ui.AbschnittKarte
import de.firstresponder.einsatzstatistik.logik.CHECKLISTEN_VORSCHLAEGE
import de.firstresponder.einsatzstatistik.logik.alsListe
import de.firstresponder.einsatzstatistik.logik.alsMillis
import de.firstresponder.einsatzstatistik.logik.spracheErkennen
import de.firstresponder.einsatzstatistik.data.Verbrauch
import de.firstresponder.einsatzstatistik.data.Nachweis
import de.firstresponder.einsatzstatistik.ui.bildAufzeichnen
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import de.firstresponder.einsatzstatistik.ui.ErfolgeSeite
import de.firstresponder.einsatzstatistik.ui.ErfolgeKarte
import de.firstresponder.einsatzstatistik.ui.ZieleKarte
import de.firstresponder.einsatzstatistik.ui.ZieleDialog
import de.firstresponder.einsatzstatistik.ui.JahreskalenderKarte
import de.firstresponder.einsatzstatistik.ui.BildTeilenSeite
import de.firstresponder.einsatzstatistik.ui.StatistikBildAnsicht
import de.firstresponder.einsatzstatistik.ui.BildFarbe
import de.firstresponder.einsatzstatistik.data.Ziele
import de.firstresponder.einsatzstatistik.logik.erfolge
import de.firstresponder.einsatzstatistik.logik.zielStaende
import de.firstresponder.einsatzstatistik.logik.einsaetzeJeTag
import de.firstresponder.einsatzstatistik.logik.statistikBild
import de.firstresponder.einsatzstatistik.bericht.BerichtZeitraum
import androidx.compose.foundation.layout.Arrangement
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.GpsStand
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.Geloescht
import de.firstresponder.einsatzstatistik.data.Konto
import de.firstresponder.einsatzstatistik.data.Rechtliches
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.data.Vorlage
import de.firstresponder.einsatzstatistik.logik.EinsatzFilter
import de.firstresponder.einsatzstatistik.logik.Sortierung
import de.firstresponder.einsatzstatistik.logik.vorlagenWerte
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.plattform.Schalter
import de.firstresponder.einsatzstatistik.ui.AnmeldeBereich
import de.firstresponder.einsatzstatistik.ui.AppGeruest
import de.firstresponder.einsatzstatistik.ui.CloudSeite
import de.firstresponder.einsatzstatistik.ui.Bereich
import de.firstresponder.einsatzstatistik.ui.DatenCheckSeite
import de.firstresponder.einsatzstatistik.ui.DiensteSeite
import de.firstresponder.einsatzstatistik.ui.EinsaetzeScreen
import de.firstresponder.einsatzstatistik.ui.EinsatzApp
import de.firstresponder.einsatzstatistik.ui.EinsatzCockpit
import de.firstresponder.einsatzstatistik.ui.EinsatzEditor
import de.firstresponder.einsatzstatistik.ui.EinsatzTheme
import de.firstresponder.einsatzstatistik.ui.Jahresrueckblick
import de.firstresponder.einsatzstatistik.ui.KollegenKarte
import de.firstresponder.einsatzstatistik.ui.LadeBildschirm
import de.firstresponder.einsatzstatistik.ui.ListeWaehlenScreen
import de.firstresponder.einsatzstatistik.ui.MehrScreen
import de.firstresponder.einsatzstatistik.ui.NeuigkeitenInhalt
import de.firstresponder.einsatzstatistik.ui.PapierkorbSeite
import de.firstresponder.einsatzstatistik.ui.RechtsSeiteAnzeige
import de.firstresponder.einsatzstatistik.ui.StammdatenScreen
import de.firstresponder.einsatzstatistik.ui.StartAktionen
import de.firstresponder.einsatzstatistik.ui.StartScreen
import de.firstresponder.einsatzstatistik.ui.StatistikScreen
import de.firstresponder.einsatzstatistik.ui.VorlagenSeite
import de.firstresponder.einsatzstatistik.update.Aktualisierung
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import okio.Path
import okio.Path.Companion.toOkioPath
import kotlinx.datetime.LocalDateTime
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Bilder aller Bildschirme mit Beispieldaten (Paparazzi, ohne Gerät).
 * Aufnehmen: ./gradlew recordPaparazziDebug -Pbilder
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BildschirmTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.NoActionBar",
        showSystemUi = false,
        maxPercentDifference = 0.1,
    )

    private val daten: AppDaten = Beispieldaten.erzeugen()

    @Before
    fun vorbereiten() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        TestEinstellungen.werte.clear()
        TestUpdate.bereit = false
        TestUpdate.erlaubnisFehlt = false
        TestServer.an = false
        angemeldet()
    }

    /** Konto wie nach der Registrierung mit 1.3.0: Datenschutz und Nutzungsbedingungen sind zugestimmt. */
    private val beispielKonto = Konto(
        "Max", "Mustermann", "max.mustermann@beispiel.de", "0171 2345678", 0L,
        rechtsstand = Rechtliches.STAND,
        zugestimmt = 1_797_010_200_000L,
    )

    /** Konto aus Version 1.2.0: registriert, aber noch ohne Zustimmung. */
    private val kontoOhneZustimmung = beispielKonto.copy(rechtsstand = "", zugestimmt = 0L)

    /** Wie nach der Registrierung: Konto vorhanden und angemeldet (sonst zeigt die App die Anmeldung). */
    private fun angemeldet(an: Boolean = true, konto: Konto? = beispielKonto) {
        TestEinstellungen.werte.remove("konto")
        konto?.let { TestEinstellungen.werte["konto"] = it.alsJson() }
        TestEinstellungen.werte["angemeldet"] = an
    }

    @After
    fun aufraeumen() {
        Dispatchers.resetMain()
    }

    private fun vm(): AppViewModel = AppViewModel(TestPlattform(Files.createTempDirectory("einsatz").toFile()))

    /** ViewModel mit den Beispieldaten (und optional einem Entwurf), fertig geladen. */
    private fun geladenesVm(entwurf: Entwurf? = null, d: AppDaten = daten): AppViewModel {
        val ordner = Files.createTempDirectory("einsatz").toFile()
        Speicher(ordner.toOkioPath()).speichern(d)
        entwurf?.let { Speicher(ordner.toOkioPath()).entwurfSpeichern(it) }
        val vm = AppViewModel(TestPlattform(ordner))
        val bis = System.currentTimeMillis() + 10_000
        while (!vm.geladen && System.currentTimeMillis() < bis) Thread.sleep(10)
        check(vm.geladen) { "Daten wurden nicht geladen" }
        return vm
    }

    /** Ein Einsatz, der gerade läuft: heute, Alarm vor 23 Minuten, Fahrzeug vom letzten Einsatz. */
    private fun laufenderEinsatz(): Einsatz {
        val alarm = LocalTime.now().minusMinutes(23)
        return Einsatz(
            nummer = "${daten.einsaetze.size + 1}",
            datum = LocalDate.now().toString(),
            alarmzeit = alarm.format(DateTimeFormatter.ofPattern("HH:mm")),
            status3 = alarm.plusMinutes(2).format(DateTimeFormatter.ofPattern("HH:mm")),
            alarmierung = "ILS",
            eigenesFahrzeug = daten.einsaetze.last().eigenesFahrzeug,
            stichwort = "Atemnot",
        )
    }

    /** Eine Version über der installierten – sonst gäbe es kein Update. */
    private val neuereVersion: String = BuildConfig.VERSION_NAME.split('.').let { t ->
        "${t[0]}.${(t.getOrNull(1)?.toIntOrNull() ?: 0) + 1}.0"
    }

    private val beispielUpdate = VerfuegbaresUpdate(
        version = neuereVersion,
        titel = "Version $neuereVersion",
        hinweise = "• Neue Statistik nach Wochentagen\n• Schnellere Suche in der Einsatzliste\n• Kleine Verbesserungen",
        seite = "https://github.com/beispiel/app/tree/HEAD/updates",
        download = "https://raw.githubusercontent.com/beispiel/app/HEAD/updates/Einsatz-App-$neuereVersion.apk",
        sha256 = "ab".repeat(32),
        groesse = 2_000_000L,
    )

    /** Die neuere Version wurde eben gefunden (also nicht gleich wieder im Internet nachsehen). */
    private fun updateGefunden() {
        TestEinstellungen.werte["update_gefunden"] = Aktualisierung.alsJson(beispielUpdate)
        TestEinstellungen.werte["update_geprueft"] = System.currentTimeMillis()
    }

    /** Zeigt Seite [nr] eines [seiten]-mal so hohen Bildschirms – wie nach dem Scrollen. */
    @Composable
    private fun Seite(nr: Int, seiten: Int, inhalt: @Composable () -> Unit) = Seite(nr.toFloat(), seiten, inhalt)

    /** Wie oben, aber auch zwischen zwei Seiten (z. B. 2.85 = kurz vor Seite 3). */
    @Composable
    private fun Seite(nr: Float, seiten: Int, inhalt: @Composable () -> Unit) {
        val hoehe = LocalConfiguration.current.screenHeightDp.dp
        Box(
            Modifier
                .fillMaxSize()
                .clipToBounds(),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .requiredHeight(hoehe * seiten)
                    .offset(y = -(hoehe * nr)),
            ) { inhalt() }
        }
    }

    private fun seiten(name: String, anzahl: Int, dunkel: Boolean = true, inhalt: @Composable () -> Unit) {
        for (nr in 0 until anzahl) {
            paparazzi.snapshot("${name}_s$nr") { Rahmen(dunkel) { Seite(nr, anzahl, inhalt) } }
        }
    }

    @Composable
    private fun Rahmen(
        dunkel: Boolean = true,
        nacht: Boolean = false,
        gross: Boolean = false,
        festlich: Boolean = false,
        inhalt: @Composable () -> Unit,
    ) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val zurueck = object : OnBackPressedDispatcherOwner {
            override val lifecycle = lifecycle
            override val onBackPressedDispatcher = OnBackPressedDispatcher()
        }
        val ergebnisse = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(
                    requestCode: Int,
                    contract: ActivityResultContract<I, O>,
                    input: I,
                    options: ActivityOptionsCompat?,
                ) = Unit
            }
        }
        CompositionLocalProvider(
            LocalOnBackPressedDispatcherOwner provides zurueck,
            LocalActivityResultRegistryOwner provides ergebnisse,
            // Wie in der Vorschau: Diagramme sind sofort ausgewachsen (Bildschirmfotos zeigen nur ein Bild).
            LocalInspectionMode provides true,
        ) {
            EinsatzTheme(dunkel = dunkel, nacht = nacht, grosseKnoepfe = gross, festlich = festlich, content = inhalt)
        }
    }

    @Test
    fun einsaetze() {
        paparazzi.snapshot("einsaetze") { Rahmen { Geruest(Bereich.EINSAETZE) { EinsaetzeScreen(daten, {}, {}, SnackbarHostState()) } } }
    }

    @Test
    fun einsaetzeHell() {
        paparazzi.snapshot("einsaetze_hell") {
            Rahmen(dunkel = false) { Geruest(Bereich.EINSAETZE) { EinsaetzeScreen(daten, {}, {}, SnackbarHostState()) } }
        }
    }

    @Test
    fun einsaetzeLeer() {
        paparazzi.snapshot("einsaetze_leer") {
            Rahmen { Geruest(Bereich.EINSAETZE) { EinsaetzeScreen(AppDaten.mitVorgaben(), {}, {}, SnackbarHostState()) } }
        }
    }

    @Test
    fun editor() {
        val vm = vm()
        val e = daten.einsaetze.last { it.rth.isBlank() && it.krankenhaus.isNotBlank() }
        seiten("editor", 4) { EinsatzEditor(vm, daten, e, SnackbarHostState()) }
    }

    @Test
    fun editorHandy() {
        val vm = vm()
        paparazzi.snapshot("editor") { Rahmen { EinsatzEditor(vm, daten, daten.einsaetze.last(), SnackbarHostState()) } }
    }

    @Test
    fun statistik() {
        for (i in 0..8) seiten("statistik_$i", 4) { Geruest(Bereich.STATISTIK) { StatistikScreen(daten, startBereich = i) } }
    }

    @Test
    fun statistikHandy() {
        paparazzi.snapshot("statistik_handy_0") { Rahmen { Geruest(Bereich.STATISTIK) { StatistikScreen(daten, startBereich = 0) } } }
        paparazzi.snapshot("statistik_handy_1") { Rahmen { Geruest(Bereich.STATISTIK) { StatistikScreen(daten, startBereich = 1) } } }
    }

    @Test
    fun statistikHell() {
        for (i in listOf(0, 1, 2)) seiten("statistik_hell_$i", 3, dunkel = false) { Geruest(Bereich.STATISTIK) { StatistikScreen(daten, startBereich = i) } }
    }

    @Test
    fun statistikLeer() {
        paparazzi.snapshot("statistik_leer") { Rahmen { Geruest(Bereich.STATISTIK) { StatistikScreen(AppDaten.mitVorgaben()) } } }
    }

    @Test
    fun stammdaten() {
        val vm = vm()
        paparazzi.snapshot("stammdaten") { Rahmen { Geruest(Bereich.STAMMDATEN) { StammdatenScreen(vm, daten, SnackbarHostState()) } } }
        paparazzi.snapshot("stammdaten_besatzung") {
            Rahmen { Geruest(Bereich.STAMMDATEN) { StammdatenScreen(vm, daten, SnackbarHostState(), startSeite = "besatzung") } }
        }
        paparazzi.snapshot("stammdaten_hlr") { Rahmen { Geruest(Bereich.STAMMDATEN) { StammdatenScreen(vm, daten, SnackbarHostState(), startSeite = "hlr") } } }
        paparazzi.snapshot("stammdaten_stichworte") {
            Rahmen { Geruest(Bereich.STAMMDATEN) { StammdatenScreen(vm, daten, SnackbarHostState(), startSeite = "stichworte") } }
        }
        paparazzi.snapshot("stammdaten_kliniken_leer") {
            Rahmen { Geruest(Bereich.STAMMDATEN) { StammdatenScreen(vm, AppDaten.mitVorgaben(), SnackbarHostState(), startSeite = "kliniken") } }
        }
    }

    /** „Mehr“: Übersicht mit Kacheln, Suche und alle Unterseiten. */
    @Test
    fun mehr() {
        val vm = vm()
        val seite: @Composable () -> Unit = { Geruest(Bereich.MEHR) { MehrScreen(vm, daten, SnackbarHostState()) } }
        paparazzi.snapshot("mehr") { Rahmen(inhalt = seite) }
        paparazzi.snapshot("mehr_hell") { Rahmen(dunkel = false, inhalt = seite) }
        paparazzi.snapshot("mehr_nacht") { Rahmen(nacht = true, inhalt = seite) }
        paparazzi.snapshot("mehr_gross") { Rahmen(gross = true, inhalt = seite) }
        listOf("schrift", "backup", "bakcup", "fingerabdruck", "pizza").forEach {
            vm.mehrSuche = it
            paparazzi.snapshot("mehr_suche_$it") { Rahmen(inhalt = seite) }
        }
        vm.mehrUebersicht()
        MehrSeite.entries.filter { it != MehrSeite.CLOUD }.forEach {
            vm.mehrSeiteOeffnen(it)
            seiten("mehr_${it.name.lowercase()}", 2, inhalt = seite)
        }
        vm.mehrKarteOeffnen(MehrKarte.GROESSE)
        paparazzi.snapshot("mehr_treffer") { Rahmen(inhalt = seite) }
    }

    @Test
    fun updateWirdGeladen() {
        updateGefunden()
        val vm = vm()
        check(vm.update?.version == neuereVersion && vm.updateDirekt)
        vm.aktualisieren()
        check(vm.updateLaedt && vm.updateFortschritt == 0.42f)
        check(vm.updateBalkenOffen && !vm.updateDialogOffen)
        paparazzi.snapshot("mehr_update_streifen") { Rahmen { Geruest(Bereich.MEHR, mehrPunkt = true) { MehrScreen(vm, daten, SnackbarHostState()) } } }
        vm.mehrSeiteOeffnen(MehrSeite.UPDATES)
        paparazzi.snapshot("mehr_update_laedt") { Rahmen { Geruest(Bereich.MEHR, mehrPunkt = true) { MehrScreen(vm, daten, SnackbarHostState()) } } }
        paparazzi.snapshot("mehr_update_laedt_hell") { Rahmen(dunkel = false) { Geruest(Bereich.MEHR, mehrPunkt = true) { MehrScreen(vm, daten, SnackbarHostState()) } } }
    }

    /** Fenster mit dem Balken nach „Aktualisieren“ und der Hinweis auf der Einsatzliste. */
    @Test
    fun updateBalken() {
        updateGefunden()
        val vm = geladenesVm()
        vm.aktualisieren()
        check(vm.updateLaedt && vm.updateBalkenOffen)
        paparazzi.snapshot("update_laedt_dialog") { Rahmen { EinsatzApp(vm) } }
        vm.updateBalkenSchliessen()
        paparazzi.snapshot("update_laedt_liste") { Rahmen { EinsatzApp(vm) } }
        paparazzi.snapshot("update_balken") {
            Rahmen {
                Surface(Modifier.fillMaxSize()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
                    listOf(null to null, 0.08f to 14, 0.42f to 9, 0.97f to 1, 1f to null).forEach { (anteil, rest) ->
                        UpdateBalken(ladeanzeige(anteil, 9_800_000L, rest))
                    }
                } }
            }
        }
    }

    /** Android 12+ mit Erlaubnis: geladen, kommt beim Verlassen der App von selbst. */
    @Test
    fun updateKommtVonSelbst() {
        updateGefunden()
        TestUpdate.bereit = true
        val vm = geladenesVm()
        vm.appSichtbar()
        check(vm.updateBereit && vm.updateOhneNachfrage && !vm.updateDialogOffen)
        paparazzi.snapshot("update_bereit_liste") { Rahmen { EinsatzApp(vm) } }
        vm.mehrSeiteOeffnen(MehrSeite.UPDATES)
        paparazzi.snapshot("mehr_update_bereit") { Rahmen { Geruest(Bereich.MEHR, mehrPunkt = true) { MehrScreen(vm, daten, SnackbarHostState()) } } }
    }

    /** Ohne Erlaubnis „Apps installieren“: einmal fragen, und unter „Mehr“ das Erlauben anbieten. */
    @Test
    fun updateMitNachfrage() {
        updateGefunden()
        TestUpdate.bereit = true
        TestUpdate.erlaubnisFehlt = true
        val vm = geladenesVm()
        vm.appSichtbar()
        check(vm.updateBereit && vm.updateDialogOffen && vm.updateErlaubnisZeigen)
        paparazzi.snapshot("update_bereit_dialog") { Rahmen { EinsatzApp(vm) } }
        vm.updateDialogSchliessen()
        vm.mehrSeiteOeffnen(MehrSeite.UPDATES)
        seiten("mehr_update_erlauben", 2) { Geruest(Bereich.MEHR, mehrPunkt = true) { MehrScreen(vm, daten, SnackbarHostState()) } }
        vm.neuigkeitenOeffnen()
        paparazzi.snapshot("neuigkeiten_erlauben") { Rahmen { EinsatzApp(vm) } }
    }

    @Test
    fun rechtliches() {
        seiten("datenschutz", 5) { RechtsSeiteAnzeige(RechtsSeite.DATENSCHUTZ, "android", "beispiel/einsatz-app") {} }
        seiten("datenschutz_ios", 4, dunkel = false) { RechtsSeiteAnzeige(RechtsSeite.DATENSCHUTZ, "ios", "beispiel/einsatz-app") {} }
        seiten("nutzung", 3) { RechtsSeiteAnzeige(RechtsSeite.NUTZUNG, "android", "beispiel/einsatz-app") {} }
        seiten("lizenzen", 2) { RechtsSeiteAnzeige(RechtsSeite.LIZENZEN, "android", "beispiel/einsatz-app") {} }
        seiten("lizenzen_ios", 2, dunkel = false) { RechtsSeiteAnzeige(RechtsSeite.LIZENZEN, "ios", "beispiel/einsatz-app") {} }
    }

    @Test
    fun zustimmungNachUpdate() {
        // Wer schon mit 1.2.0 registriert war, wird einmal nach der Zustimmung gefragt.
        angemeldet(konto = kontoOhneZustimmung)
        val vm = geladenesVm()
        check(vm.zustimmungNoetig)
        paparazzi.snapshot("zustimmung") { Rahmen { EinsatzApp(vm) } }
        vm.rechtsSeiteOeffnen(RechtsSeite.DATENSCHUTZ)
        paparazzi.snapshot("zustimmung_lesen") { Rahmen { EinsatzApp(vm) } }
        vm.rechtsSeiteSchliessen()
        vm.zustimmen()
        check(!vm.zustimmungNoetig && vm.konto?.rechtsstand == Rechtliches.STAND && (vm.konto?.zugestimmt ?: 0L) > 0L)
        paparazzi.snapshot("zustimmung_erledigt") { Rahmen { EinsatzApp(vm) } }

        // Wer einer älteren Fassung zugestimmt hat, liest, dass die Texte ergänzt sind.
        angemeldet(konto = beispielKonto.copy(rechtsstand = "2026-12-10"))
        val ergaenzt = geladenesVm()
        check(ergaenzt.zustimmungNoetig && ergaenzt.zustimmungErneut)
        paparazzi.snapshot("zustimmung_ergaenzt") { Rahmen { EinsatzApp(ergaenzt) } }
    }

    @Test
    fun allesLoeschen() {
        val ordner = Files.createTempDirectory("einsatz").toFile()
        Speicher(ordner.toOkioPath()).speichern(daten)
        Speicher(ordner.toOkioPath()).entwurfSpeichern(Entwurf(laufenderEinsatz(), neu = true, laufend = true))
        TestEinstellungen.werte["darstellung"] = "hell"
        val vm = AppViewModel(TestPlattform(ordner))
        var bis = System.currentTimeMillis() + 10_000
        while (!vm.geladen && System.currentTimeMillis() < bis) Thread.sleep(10)
        check(vm.geladen && vm.daten.value.einsaetze.isNotEmpty() && vm.angemeldet && vm.entwurfLaeuft)

        vm.allesLoeschen()
        val datenDateien = { ordner.listFiles().orEmpty().filter { it.name.startsWith("einsatzdaten") || it.name.startsWith("entwurf") } }
        bis = System.currentTimeMillis() + 10_000
        while (datenDateien().isNotEmpty() && System.currentTimeMillis() < bis) Thread.sleep(10)
        check(datenDateien().isEmpty()) { "Dateien sind noch da: ${datenDateien().map { it.name }}" }
        check(vm.daten.value.einsaetze.isEmpty()) { "Einsätze sollen gelöscht sein" }
        check(!vm.angemeldet && vm.konto == null && !vm.entwurfLaeuft) { "Konto und laufender Einsatz sollen weg sein" }
        check(listOf("konto", "angemeldet", "darstellung").none { it in TestEinstellungen.werte })
        paparazzi.snapshot("alles_geloescht") { Rahmen { EinsatzApp(vm) } }
    }
    /** Bildschirm mit der echten unteren Leiste der App. */
    @Composable
    private fun Geruest(bereich: Bereich, mehrPunkt: Boolean = false, inhalt: @Composable () -> Unit) {
        AppGeruest(bereich = bereich, onBereich = {}, mehrPunkt = mehrPunkt) { inhalt() }
    }

    // ------------------------------------------------------------------ Neu in 1.9.0

    @Composable
    private fun Start(d: AppDaten, jetzt: LocalDateTime) = Geruest(Bereich.START) {
        StartScreen(d, "Max", SnackbarHostState(), StartAktionen(), jetzt = jetzt)
    }

    @Test
    fun startseite() {
        val mitDienst = daten.copy(dienste = listOf(Dienst(beginn = "2026-12-05T18:00", ende = "2026-12-06T06:30")))
        val dezember = LocalDateTime(2026, 12, 9, 19, 30)
        val neujahr = LocalDateTime(2027, 1, 1, 9, 5)
        paparazzi.snapshot("v19_start") { Rahmen { Start(mitDienst, dezember) } }
        paparazzi.snapshot("v19_start_hell") { Rahmen(dunkel = false) { Start(mitDienst, dezember) } }
        paparazzi.snapshot("v19_start_nacht") { Rahmen(nacht = true) { Start(mitDienst, dezember) } }
        paparazzi.snapshot("v19_start_gross") { Rahmen(gross = true) { Start(mitDienst, dezember) } }
        paparazzi.snapshot("v19_start_neujahr") { Rahmen(festlich = true) { Start(mitDienst, neujahr) } }
        paparazzi.snapshot("v19_start_neujahr_hell") { Rahmen(dunkel = false, festlich = true) { Start(mitDienst, neujahr) } }
        paparazzi.snapshot("v19_start_silvester") { Rahmen(festlich = true) { Start(mitDienst, LocalDateTime(2026, 12, 31, 18, 0)) } }
        paparazzi.snapshot("v19_start_leer") { Rahmen(festlich = true) { Start(AppDaten.mitVorgaben(), neujahr) } }
    }

    @Test
    fun aussehen() {
        val liste: @Composable () -> Unit = { Geruest(Bereich.EINSAETZE) { EinsaetzeScreen(daten, {}, {}, SnackbarHostState(), onFilter = {}) } }
        paparazzi.snapshot("v19_liste_nacht") { Rahmen(nacht = true, inhalt = liste) }
        paparazzi.snapshot("v19_liste_gross") { Rahmen(gross = true, inhalt = liste) }
        paparazzi.snapshot("v19_statistik_nacht") { Rahmen(nacht = true) { Geruest(Bereich.STATISTIK) { StatistikScreen(daten, startBereich = 0) } } }
        val vm = vm()
        vm.nachtmodusSetzen(Nachtmodus.AUTO)
        paparazzi.snapshot("v19_formular_gross") { Rahmen(gross = true) { EinsatzEditor(vm, daten, daten.einsaetze.last(), SnackbarHostState()) } }
        vm.mehrSeiteOeffnen(MehrSeite.AUSSEHEN)
        seiten("v19_darstellung", 2) { Geruest(Bereich.MEHR) { MehrScreen(vm, daten, SnackbarHostState()) } }
        paparazzi.snapshot("v19_laden_neujahr") { Rahmen(festlich = true) { LadeBildschirm() } }
    }

    // ------------------------------------------------------------------ Neu in 1.10.0

    @Test
    fun erfolgeZieleKalender() {
        val dezember = LocalDateTime(2026, 12, 9, 19, 30)
        val heute = dezember.date
        val d = daten.copy(
            dienste = listOf(Dienst(beginn = "2026-12-05T18:00", ende = "2026-12-06T06:30"), Dienst(beginn = "2026-11-05T18:00", ende = "2026-11-06T06:30")),
            ziele = Ziele(stundenMonat = 40, einsaetzeMonat = 3, einsaetzeJahr = 100),
        )
        val vm = vm()
        val erfolge: @Composable () -> Unit = { ErfolgeSeite(d, "Max Mustermann", {}, dezember) }
        paparazzi.snapshot("v110_erfolge") { Rahmen(inhalt = erfolge) }
        paparazzi.snapshot("v110_erfolge_hell") { Rahmen(dunkel = false, inhalt = erfolge) }
        paparazzi.snapshot("v110_erfolge_nacht") { Rahmen(nacht = true, inhalt = erfolge) }
        val karten: @Composable () -> Unit = {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ErfolgeKarte(erfolge(d, "Max Mustermann", dezember)) {}
                ZieleKarte(zielStaende(d, dezember)) {}
            }
        }
        paparazzi.snapshot("v110_karten") { Rahmen(inhalt = karten) }
        paparazzi.snapshot("v110_karten_hell") { Rahmen(dunkel = false, inhalt = karten) }
        val kalender: @Composable () -> Unit = { Column(Modifier.padding(16.dp)) { JahreskalenderKarte(einsaetzeJeTag(d), heute) } }
        paparazzi.snapshot("v110_kalender") { Rahmen(inhalt = kalender) }
        paparazzi.snapshot("v110_kalender_hell") { Rahmen(dunkel = false, inhalt = kalender) }
        paparazzi.snapshot("v110_kalender_nacht") { Rahmen(nacht = true, inhalt = kalender) }
        paparazzi.snapshot("v110_bild") { Rahmen { BildTeilenSeite(vm, d, SnackbarHostState()) {} } }
        paparazzi.snapshot("v110_bild_jahr") {
            Rahmen(dunkel = false) {
                Column(Modifier.padding(24.dp)) { StatistikBildAnsicht(statistikBild(d, BerichtZeitraum(2026), dezember), BildFarbe.NACHT) }
            }
        }
        // Kleine Vorschau oben, darunter die Aufzeichnung für das geteilte Bild (1080 × 1350 Pixel).
        paparazzi.snapshot("v110_bild_aufnahme") {
            Rahmen {
                val ebene = rememberGraphicsLayer()
                Column {
                    StatistikBildAnsicht(statistikBild(d, BerichtZeitraum(2026), dezember), BildFarbe.GRUEN, Modifier.width(140.dp).bildAufzeichnen(ebene))
                    Canvas(Modifier.fillMaxSize()) { drawLayer(ebene) }
                }
            }
        }
        paparazzi.snapshot("v110_start_ziele") { Rahmen { Start(d, dezember) } }
        paparazzi.snapshot("v110_ziele_dialog") { Rahmen { ZieleDialog(d.ziele, {}, {}) } }
        paparazzi.snapshot("v110_statistik") {
            Rahmen { Geruest(Bereich.STATISTIK) { StatistikScreen(d, onBericht = {}, onDienste = {}, onFilter = {}, onRueckblick = {}, onErfolge = {}, onBild = {}, onZiele = {}, onTag = {}) } }
        }
    }

    // ------------------------------------------------------------------ Neu in 1.11.0

    @Test
    fun spracheChecklistenMaterialFristen() {
        val jetzt = LocalDateTime(2026, 12, 9, 19, 30)
        val heute = jetzt.date
        val check = CHECKLISTEN_VORSCHLAEGE.first().alsListe().let { l ->
            l.copy(id = "l1", punkte = l.punkte.mapIndexed { i, p -> p.copy(erledigt = i < 3) }, verlauf = listOf(LocalDateTime(2026, 12, 5, 18, 10).alsMillis()))
        }
        val d = daten.copy(
            einsaetze = daten.einsaetze.mapIndexed { i, e ->
                when (i) {
                    0 -> e.copy(material = listOf(Verbrauch("Handschuhe (Paar)", 4), Verbrauch("Kompressen", 2)))
                    1 -> e.copy(material = listOf(Verbrauch("Handschuhe (Paar)", 2), Verbrauch("AED-Pads", 1), Verbrauch("Rettungsdecke", 1, aufgefuellt = true)))
                    else -> e
                }
            },
            dienste = listOf(Dienst(beginn = "2026-12-09T18:00", fahrzeug = "RTW 1")),
            checklisten = listOf(check, CHECKLISTEN_VORSCHLAEGE[2].alsListe().copy(id = "l2")),
            nachweise = listOf(
                Nachweis(id = "1", titel = "Führerschein-Kontrolle", datum = "2026-06-20", gueltigBis = "2026-12-20"),
                Nachweis(id = "2", titel = "Betriebsärztliche Untersuchung", datum = "2023-12-01", gueltigBis = "2026-12-01"),
                Nachweis(id = "3", titel = "Rettungsdienst-Fortbildung", datum = "2026-10-10", stunden = 30.0, gueltigBis = "2027-10-10", notiz = "Schwerpunkt Kindernotfälle"),
                Nachweis(id = "4", titel = "Reanimationstraining", datum = "2026-11-14", stunden = 2.5),
            ),
        )
        val leer = d.copy(checklisten = emptyList(), nachweise = emptyList(), einsaetze = emptyList(), dienste = emptyList())
        val vm = vm()
        val s = SnackbarHostState()
        val listen: @Composable () -> Unit = { ChecklistenSeite(vm, d, s, {}) }
        paparazzi.snapshot("v111_listen") { Rahmen(inhalt = listen) }
        paparazzi.snapshot("v111_listen_hell") { Rahmen(dunkel = false, inhalt = listen) }
        paparazzi.snapshot("v111_listen_leer") { Rahmen { ChecklistenSeite(vm, leer, s, {}) } }
        val material: @Composable () -> Unit = { MaterialSeite(vm, d, s, {}) }
        paparazzi.snapshot("v111_material") { Rahmen(inhalt = material) }
        paparazzi.snapshot("v111_material_hell") { Rahmen(dunkel = false, inhalt = material) }
        paparazzi.snapshot("v111_material_leer") { Rahmen { MaterialSeite(vm, leer, s, {}) } }
        val fristen: @Composable () -> Unit = { FristenSeite(vm, d, s, {}, heute) }
        paparazzi.snapshot("v111_fristen") { Rahmen(inhalt = fristen) }
        paparazzi.snapshot("v111_fristen_hell") { Rahmen(dunkel = false, inhalt = fristen) }
        paparazzi.snapshot("v111_fristen_nacht") { Rahmen(nacht = true, inhalt = fristen) }
        paparazzi.snapshot("v111_fristen_leer") { Rahmen { FristenSeite(vm, leer, s, {}, heute) } }
        paparazzi.snapshot("v111_felder") {
            Rahmen {
                Column(Modifier.padding(16.dp)) {
                    AbschnittKarte("Material", untertitel = "Verbrauchtes – daraus wird die Liste zum Auffüllen") {
                        MaterialFelder(d.einsaetze[1].material, d.einsaetze) {}
                    }
                }
            }
        }
        val gesagt = sprachBeispiel(d) + ", Transport ins Krankenhaus, übergeben an NEF"
        paparazzi.snapshot("v111_sprache") { Rahmen { SpracheDialog(false, sprachBeispiel(d), { spracheErkennen(it, d, heute) }, {}, {}, gesagt) } }
        paparazzi.snapshot("v111_sprache_leer") { Rahmen(dunkel = false) { SpracheDialog(false, sprachBeispiel(d), { spracheErkennen(it, d, heute) }, {}, {}) } }
        paparazzi.snapshot("v111_nachweis_neu") { Rahmen { NachweisDialog(Nachweis(id = "x", titel = "", datum = "2026-12-09"), true, heute, { null }, {}, {}) } }
        paparazzi.snapshot("v111_nachweis") { Rahmen(dunkel = false) { NachweisDialog(d.nachweise[0], false, heute, { null }, {}, {}) } }
        paparazzi.snapshot("v111_liste_dialog") { Rahmen { ChecklisteDialog(check, false, { null }, {}, {}) } }
        paparazzi.snapshot("v111_start") { Rahmen { Start(d, jetzt) } }
        paparazzi.snapshot("v111_start_hell") { Rahmen(dunkel = false) { Start(d, jetzt) } }
        paparazzi.snapshot("v111_start_gross") { Rahmen(gross = true) { Start(d, jetzt) } }
        paparazzi.snapshot("v111_start_leer") { Rahmen { Start(leer, jetzt) } }
    }

    // ------------------------------------------------------------------ Neu in 1.6.0

    @Test
    fun listeMitFilter() {
        paparazzi.snapshot("v16_liste_filter") {
            Rahmen {
                Geruest(Bereich.EINSAETZE) {
                    EinsaetzeScreen(
                        daten, {}, {}, SnackbarHostState(),
                        filter = EinsatzFilter(ort = Beispieldaten.ORTE[0], einsatzart = "Internistisch"),
                        onFilter = {},
                        sortierung = Sortierung.DAUER,
                        onSortierung = {},
                        onKopieren = {},
                        onLoeschen = {},
                    )
                }
            }
        }
    }

    @Test
    fun statistikNeu() {
        seiten("v16_statistik", 3) { Geruest(Bereich.STATISTIK) { StatistikScreen(daten, startBereich = 0, onFilter = {}, onRueckblick = {}) } }
        seiten("v16_einsatz_uhr", 2) { Geruest(Bereich.STATISTIK) { StatistikScreen(daten, startBereich = 1, onFilter = {}) } }
        paparazzi.snapshot("v16_statistik_gefiltert") {
            Rahmen(dunkel = false) {
                Geruest(Bereich.STATISTIK) {
                    StatistikScreen(daten, filter = EinsatzFilter(einsatzart = "Internistisch"), onFilter = {}, onRueckblick = {})
                }
            }
        }
        paparazzi.snapshot("v16_rueckblick") { Rahmen { Jahresrueckblick(daten, 2026, Beispieldaten.BESATZUNG[0].name) {} } }
    }

    @Test
    fun cockpit() {
        paparazzi.snapshot("v16_cockpit") { Rahmen { EinsatzCockpit(laufenderEinsatz(), GpsStand(meter = 3_400.0), {}, {}, {}) } }
        paparazzi.snapshot("v16_cockpit_hell") { Rahmen(dunkel = false) { EinsatzCockpit(laufenderEinsatz(), null, {}, {}, {}) } }
    }

    @Test
    fun datenPflege() {
        val tag = 24L * 60 * 60 * 1000
        val jetzt = System.currentTimeMillis()
        val letzter = daten.einsaetze.last()
        val d = daten.copy(
            einsaetze = daten.einsaetze +
                letzter.copy(id = "doppelt", stichwort = "") +
                daten.einsaetze[daten.einsaetze.size - 2].let { it.copy(ort = it.ort.lowercase()) }.copy(id = "klein") +
                letzter.copy(id = "fremd", nummer = "999", datum = "2026-11-30", ort = "Neudorf"),
            papierkorb = daten.einsaetze.take(3).mapIndexed { i, e -> Geloescht(e, jetzt - i * 13 * tag) },
            vorlagen = listOf(
                Vorlage(
                    name = "Sanitätsdienst Sportplatz",
                    werte = vorlagenWerte(
                        Einsatz(
                            einsatzart = "Traumatologisch",
                            ort = Beispieldaten.ORTE[1],
                            eigenesFahrzeug = letzter.eigenesFahrzeug,
                            person1 = Beispieldaten.BESATZUNG[0].name,
                            person2 = Beispieldaten.BESATZUNG[1].name,
                            stichwort = "Sturz",
                        ),
                    ),
                ),
                Vorlage(name = "Nachtdienst", werte = vorlagenWerte(Einsatz(eigenesFahrzeug = letzter.eigenesFahrzeug, alarmierung = "ILS"))),
            ),
        )
        val vm = geladenesVm(d = d)
        paparazzi.snapshot("v16_papierkorb") { Rahmen { PapierkorbSeite(vm, d, SnackbarHostState()) {} } }
        seiten("v16_daten_check", 2) { DatenCheckSeite(vm, d, SnackbarHostState(), {}, {}) }
        paparazzi.snapshot("v16_vorlagen") { Rahmen(dunkel = false) { VorlagenSeite(vm, d, SnackbarHostState()) {} } }
    }

    @Test
    fun laufenderEinsatzUndUpdateHinweis() {
        updateGefunden()
        val vm = geladenesVm(Entwurf(laufenderEinsatz(), neu = true, laufend = true))
        check(vm.entwurfLaeuft && !vm.editorSichtbar)
        paparazzi.snapshot("einsaetze_laufend") { Rahmen { EinsatzApp(vm) } }
        paparazzi.snapshot("einsaetze_laufend_hell") { Rahmen(dunkel = false) { EinsatzApp(vm) } }
    }

    @Test
    fun laufenderEinsatzBeendet() {
        val e = laufenderEinsatz().let { it.copy(ende = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))) }
        val vm = geladenesVm(Entwurf(e, neu = true, laufend = true))
        paparazzi.snapshot("einsaetze_beendet") { Rahmen { EinsatzApp(vm) } }
    }

    @Test
    fun editorLaufend() {
        val e = laufenderEinsatz()
        val vm = geladenesVm(Entwurf(e, neu = true, laufend = true))
        vm.editorOeffnen()
        check(vm.editorSichtbar)
        paparazzi.snapshot("editor_laufend") { Rahmen { EinsatzEditor(vm, daten, vm.entwurf!!, SnackbarHostState()) } }
        seiten("editor_laufend_hell", 2, dunkel = false) { EinsatzEditor(vm, daten, vm.entwurf!!, SnackbarHostState()) }
    }

    /** Beispieldaten mit Bereitschaftsdiensten: jeden dritten Abend 18–6 Uhr, dazu ein laufender Dienst. */
    private fun mitDiensten(): AppDaten {
        val heute = LocalDate.now()
        val fahrzeug = daten.einsaetze.last().eigenesFahrzeug
        val namen = daten.besatzung.map { it.name }
        val vorbei = (1..45).map { i ->
            val tag = heute.minusDays(i * 3L)
            Dienst(
                beginn = "${tag}T18:00",
                ende = "${tag.plusDays(1)}T06:00",
                fahrzeug = fahrzeug,
                besatzung = listOf(namen[i % namen.size], namen[(i + 3) % namen.size]),
            )
        }
        val beginn = java.time.LocalDateTime.now().minusHours(3).withSecond(0).withNano(0)
        val laeuft = Dienst(
            beginn = beginn.format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")),
            fahrzeug = fahrzeug,
            besatzung = namen.take(2),
        )
        return daten.copy(dienste = (vorbei + laeuft).sortedBy { it.beginn })
    }

    @Test
    fun dienste() {
        val d = mitDiensten()
        val vm = geladenesVm(d = d)
        seiten("dienste", 3) { DiensteSeite(vm, d, SnackbarHostState()) {} }
        paparazzi.snapshot("dienste_hell") { Rahmen(dunkel = false) { DiensteSeite(vm, d, SnackbarHostState()) {} } }
        seiten("statistik_dienste", 3) { Geruest(Bereich.STATISTIK) { StatistikScreen(d, startBereich = 0, onBericht = {}, onDienste = {}) } }
        paparazzi.snapshot("einsaetze_dienst") { Rahmen { EinsatzApp(vm) } }
    }

    @Test
    fun editorMitNotizUndGps() {
        val e = laufenderEinsatz().let {
            it.copy(
                status4 = LocalTime.now().minusMinutes(9).format(DateTimeFormatter.ofPattern("HH:mm")),
                notiz = "Zweiter RTW nachgefordert, Übergabe an den Notarzt.",
            )
        }
        val gps = GpsStand(meter = 6240.0, ort = "Musterdorf", adresse = "Hauptstraße 12", fertig = true)
        val vm = geladenesVm(Entwurf(e, neu = true, laufend = true, gps = gps))
        seiten("editor_gps", 4) { EinsatzEditor(vm, daten, vm.entwurf!!, SnackbarHostState()) }
    }

    @Test
    fun sperre() {
        TestEinstellungen.werte[Schalter.SPERRE] = true
        val vm = geladenesVm()
        check(vm.gesperrt)
        paparazzi.snapshot("sperre") { Rahmen { EinsatzApp(vm) } }
        paparazzi.snapshot("sperre_hell") { Rahmen(dunkel = false) { EinsatzApp(vm) } }
    }

    @Test
    fun ladebildschirm() {
        paparazzi.snapshot("laden") { Rahmen { LadeBildschirm() } }
        paparazzi.snapshot("laden_hell") { Rahmen(dunkel = false) { LadeBildschirm() } }
    }

    @Test
    fun willkommen() {
        angemeldet(an = false, konto = null)
        val vm = vm()
        paparazzi.snapshot("willkommen") { Rahmen { AnmeldeBereich(vm, SnackbarHostState()) } }
        paparazzi.snapshot("willkommen_hell") { Rahmen(dunkel = false) { AnmeldeBereich(vm, SnackbarHostState()) } }
    }

    @Test
    fun registrieren() {
        angemeldet(an = false, konto = null)
        val vm = vm()
        paparazzi.snapshot("registrieren") {
            Rahmen { AnmeldeBereich(vm, SnackbarHostState(), startSeite = "registrieren", vorbelegt = kontoOhneZustimmung) }
        }
        check(vm.codeSenden(beispielKonto.telefon) == null)
        val code = checkNotNull(vm.angezeigterCode)
        check(code.length == 6)
        paparazzi.snapshot("registrieren_code") {
            Rahmen { AnmeldeBereich(vm, SnackbarHostState(), startSeite = "registrieren", vorbelegt = beispielKonto) }
        }
        // Ohne Zustimmung keine Registrierung, falscher Code wird abgelehnt, richtiger Code meldet an.
        check(vm.registrieren("Max", "Mustermann", "max.mustermann@beispiel.de", "0171 2345678", code, zugestimmt = false) == ZUSTIMMUNG_FEHLT)
        check(!vm.angemeldet)
        check(vm.registrieren("Max", "Mustermann", "max.mustermann@beispiel.de", "0171 2345678", "000000".takeIf { it != code } ?: "111111", zugestimmt = true) != null)
        check(vm.registrieren("Max", "Mustermann", "max.mustermann@beispiel.de", "+49 171 2345678", code, zugestimmt = true) == null)
        check(vm.angemeldet && vm.konto?.vorname == "Max")
        check(vm.konto?.rechtsstand == Rechtliches.STAND && (vm.konto?.zugestimmt ?: 0L) > 0L && !vm.zustimmungNoetig)
    }

    @Test
    fun anmelden() {
        angemeldet(an = false)
        val vm = vm()
        check(!vm.angemeldet)
        check(vm.codeSenden(beispielKonto.telefon) == null)
        paparazzi.snapshot("anmelden_code") {
            Rahmen(dunkel = false) { AnmeldeBereich(vm, SnackbarHostState(), startSeite = "anmelden", vorbelegt = beispielKonto) }
        }
        check(vm.anmelden("0049 171 2345678", vm.angezeigterCode!!) == null)
        check(vm.angemeldet)
    }

    @Test
    fun listeWaehlen() {
        val vm = vm()
        paparazzi.snapshot("liste_waehlen") { Rahmen { ListeWaehlenScreen(vm, SnackbarHostState()) } }
    }

    @Test
    fun einladenMitCode() {
        val vm = geladenesVm()
        paparazzi.snapshot("v17_kollegen_karte") {
            Rahmen {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    Column(Modifier.padding(16.dp)) { KollegenKarte(vm, daten) }
                }
            }
        }
        val nachricht = vm.einladungsNachricht(mitBesatzung = true)
        vm.einladungsCodeOeffnen()
        paparazzi.snapshot("v17_code_leer") { Rahmen { EinsatzApp(vm) } }
        vm.einladungsCodeOeffnen(nachricht)
        paparazzi.snapshot("v17_code_erkannt") { Rahmen { EinsatzApp(vm) } }
        vm.einladungsCodeOeffnen(nachricht.dropLast(8))
        paparazzi.snapshot("v17_code_fehler") { Rahmen(dunkel = false) { EinsatzApp(vm) } }
        vm.einladungsCodeSchliessen()
        check(vm.einladungsCodeUebernehmen(vm.einladungsNachricht(mitBesatzung = false)))
        paparazzi.snapshot("v17_vorschau") { Rahmen { EinsatzApp(vm) } }
    }

    @Test
    fun ersterStartNachRegistrierung() {
        angemeldet(an = false, konto = null)
        val ordner = Files.createTempDirectory("einsatz").toFile()
        val vm = AppViewModel(TestPlattform(ordner))
        val bis = System.currentTimeMillis() + 10_000
        while (!vm.geladen && System.currentTimeMillis() < bis) Thread.sleep(10)
        check(vm.geladen && !vm.angemeldet && !vm.listeWaehlen)
        vm.codeSenden("0171 2345678")
        check(vm.registrieren("Max", "Mustermann", "max@beispiel.de", "0171 2345678", vm.angezeigterCode!!, zugestimmt = true) == null)
        check(vm.listeWaehlen) { "Nach der ersten Registrierung soll die Liste gewählt werden" }
        paparazzi.snapshot("erster_start_liste") { Rahmen { EinsatzApp(vm) } }
    }

    /** „Cloud & KI“: noch nicht verbunden, dann verbunden mit zwei KI-Assistenten und angezeigtem Kopplungscode. */
    @Test
    fun cloudUndKi() {
        val vm = geladenesVm()
        seiten("v18_cloud", 2) { CloudSeite(vm, SnackbarHostState()) {} }

        TestServer.an = true
        vm.cloud.verbinden("https://einsatz.beispiel.de/#beispiel-schluessel-1234")
        warten("verbunden") { vm.cloud.zugang != null && !vm.cloud.verbindet && !vm.cloud.laeuft }
        check(vm.cloud.verbindenFehler == null) { vm.cloud.verbindenFehler!! }
        vm.cloud.kiLaden()
        warten("KI geladen") { vm.cloud.kiProtokoll != null && !vm.cloud.arbeitet }
        vm.cloud.kiCodeAnfordern()
        warten("Kopplungscode") { vm.cloud.kiCode != null && !vm.cloud.arbeitet }
        check(vm.cloud.stand.ausstehend == 0 && vm.cloud.stand.fehler == null) { vm.cloud.stand.toString() }
        seiten("v18_cloud_verbunden", 3) { CloudSeite(vm, SnackbarHostState()) {} }
        paparazzi.snapshot("v18_mehr_cloud") {
            Rahmen { Geruest(Bereich.MEHR) { MehrScreen(vm, daten, SnackbarHostState()) } }
        }
    }

    private fun warten(was: String, bedingung: () -> Boolean) {
        val bis = System.currentTimeMillis() + 10_000
        while (!bedingung() && System.currentTimeMillis() < bis) Thread.sleep(10)
        check(bedingung()) { "Nicht erreicht: $was" }
    }

    @Test
    fun wasIstNeu() {
        paparazzi.snapshot("neuigkeiten") {
            Rahmen {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    NeuigkeitenInhalt(BuildConfig.VERSION_NAME, Modifier.padding(24.dp))
                }
            }
        }
    }
}

/** Plattform ohne Gerät: Daten im Temp-Ordner, Einstellungen im Speicher, keine Benachrichtigungen. */
private class TestPlattform(ordner: File) : Plattform {
    override val datenOrdner: Path = ordner.toOkioPath()
    override val tempOrdner: Path = File(ordner, "tmp").toOkioPath()
    override val einstellungen: Einstellungen = TestEinstellungen
    override val system: String = "android"
    override val versionName: String = BuildConfig.VERSION_NAME
    override val versionNummer: Int = BuildConfig.VERSION_CODE
    override val updateRepo: String = ""
    override val updateDatei: String = ".apk"
    override val istUpdate: Boolean = false
    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) = Unit
    override suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort = throw IOException("Kein Internet im Test")
    override suspend fun http(methode: String, url: String, kopfzeilen: Map<String, String>, inhalt: String?): HttpAntwort =
        TestServer.antwort(methode, url, inhalt)

    // Wie auf einem Android-12-Handy: „Aktualisieren“ lädt direkt. Im Test bleibt der Download bei 42 % stehen.
    override val kannUpdateInstallieren: Boolean = true
    override val updateStillMoeglich: Boolean = true
    override val updateErlaubnisFehlt: Boolean get() = TestUpdate.erlaubnisFehlt
    override suspend fun updateBereit(update: VerfuegbaresUpdate): Boolean = TestUpdate.bereit
    override suspend fun updateLaden(update: VerfuegbaresUpdate, fortschritt: (Float?) -> Unit) {
        fortschritt(0.42f)
        awaitCancellation()
    }
    override suspend fun updateInstallieren(update: VerfuegbaresUpdate, still: Boolean) = Unit

    // Handy-Funktionen wie auf einem Android-Handy (die Karten unter „Mehr“ erscheinen).
    override val gpsMoeglich: Boolean = true
    override val alarmKopplungMoeglich: Boolean = true
    override val widgetMoeglich: Boolean = true
    override val kalenderMoeglich: Boolean = true
    override val sicherungStandardOrt: String = "Download › Einsatz-App"
}

/** Antwortet wie der eigene Server – nur was die Seite „Cloud & KI“ braucht. Aus: kein Internet. */
private object TestServer {
    var an = false
    private var version = 0L

    fun antwort(methode: String, url: String, inhalt: String?): HttpAntwort {
        if (!an) throw IOException("Kein Internet im Test")
        val pfad = "/" + url.substringAfter("://").substringAfter('/', "")
        val tag = 86_400_000L
        val heute = LocalDate.now().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val text = when (pfad) {
            "/api/v1/konten" -> """{"konto":"kbeispielkontoabcdefghijkl","token":"ea_kbeispielkontoabcdefghijkl_${"A".repeat(43)}"}"""
            "/api/v1/abgleich" -> {
                val angenommen = Regex("\"schluessel\":\"([^\"]+)\"").findAll(inhalt.orEmpty()).joinToString(",") {
                    version++
                    """{"schluessel":"${it.groupValues[1]}","version":$version}"""
                }
                """{"stand":$version,"angenommen":[$angenommen],"abgelehnt":[],"datensaetze":[],"mehr":false}"""
            }
            "/api/v1/konto" -> """{"konto":"kbeispielkontoabcdefghijkl","ki_sensibel":false,"zeitzone":"Europe/Berlin","anzahl":{"einsaetze":240}}"""
            "/api/v1/ki/verbindungen" -> """{"verbindungen":[""" +
                """{"id":"g1","client":"Claude","schreiben":true,"erstellt":${heute - 12 * tag},"ablauf":null},""" +
                """{"id":"g2","client":"ChatGPT","schreiben":false,"erstellt":${heute - 3 * tag},"ablauf":null}]}"""
            "/api/v1/ki/protokoll" -> """{"eintraege":[""" +
                """{"nr":4,"zeit":${heute + 9 * 3_600_000L + 12 * 60_000L},"ki":"Claude","werkzeug":"einsatz_aendern","text":"Einsatz 241 geändert: kilometer, transport"},""" +
                """{"nr":3,"zeit":${heute + 8 * 3_600_000L + 55 * 60_000L},"ki":"Claude","werkzeug":"einsatz_anlegen","text":"Einsatz 241 angelegt"},""" +
                """{"nr":2,"zeit":${heute - tag + 19 * 3_600_000L},"ki":"Claude","werkzeug":"dienst_speichern","text":"Dienst 10.12.2026 18:00 eingetragen"},""" +
                """{"nr":1,"zeit":${heute - 2 * tag + 7 * 3_600_000L},"ki":"Claude","werkzeug":"stammdaten_aendern","text":"Besatzung: Carla Fremd hinzugefügt"}]}"""
            "/api/v1/ki/kopplungscode" -> """{"code":"48213906","gueltig_bis":${System.currentTimeMillis() + 10 * 60_000L}}"""
            else -> return HttpAntwort(404, """{"fehler":"nicht_gefunden","meldung":"$methode $pfad"}""")
        }
        return HttpAntwort(200, text)
    }
}

/** Stand des Updates im Test: schon geladen? Fehlt die Erlaubnis „Apps installieren“? */
private object TestUpdate {
    var bereit = false
    var erlaubnisFehlt = false
}

private object TestEinstellungen : Einstellungen {
    val werte = HashMap<String, Any?>()
    override fun text(name: String, sonst: String): String = werte[name] as? String ?: sonst
    override fun zahl(name: String, sonst: Long): Long = (werte[name] as? Number)?.toLong() ?: sonst
    override fun wahr(name: String, sonst: Boolean): Boolean = werte[name] as? Boolean ?: sonst
    override fun setzen(werte: Map<String, Any?>) {
        werte.forEach { (k, v) -> if (v == null) this.werte.remove(k) else this.werte[k] = v }
    }
}
