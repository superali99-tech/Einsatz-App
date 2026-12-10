package de.firstresponder.einsatzstatistik

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Box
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
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.Konto
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.ui.AnmeldeBereich
import de.firstresponder.einsatzstatistik.ui.AppGeruest
import de.firstresponder.einsatzstatistik.ui.Bereich
import de.firstresponder.einsatzstatistik.ui.EinsaetzeScreen
import de.firstresponder.einsatzstatistik.ui.EinsatzApp
import de.firstresponder.einsatzstatistik.ui.EinsatzEditor
import de.firstresponder.einsatzstatistik.ui.EinsatzTheme
import de.firstresponder.einsatzstatistik.ui.LadeBildschirm
import de.firstresponder.einsatzstatistik.ui.ListeWaehlenScreen
import de.firstresponder.einsatzstatistik.ui.MehrScreen
import de.firstresponder.einsatzstatistik.ui.NeuigkeitenInhalt
import de.firstresponder.einsatzstatistik.ui.StammdatenScreen
import de.firstresponder.einsatzstatistik.ui.StatistikScreen
import de.firstresponder.einsatzstatistik.update.Aktualisierung
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import okio.Path
import okio.Path.Companion.toOkioPath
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
        angemeldet()
    }

    private val beispielKonto = Konto("Max", "Mustermann", "max.mustermann@beispiel.de", "0171 2345678", 0L)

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
    private fun geladenesVm(entwurf: Entwurf? = null): AppViewModel {
        val ordner = Files.createTempDirectory("einsatz").toFile()
        Speicher(ordner.toOkioPath()).speichern(daten)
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

    private val beispielUpdate = VerfuegbaresUpdate(
        version = "1.3.0",
        titel = "Version 1.3.0",
        hinweise = "• Neue Statistik\n• Kleine Verbesserungen",
        seite = "https://github.com/beispiel/app/releases/tag/v1.3.0",
        download = "https://github.com/beispiel/app/releases/download/v1.3.0/app.apk",
    )

    private fun updateGefunden() {
        TestEinstellungen.werte["update_gefunden"] = Aktualisierung.alsJson(beispielUpdate)
    }

    /** Zeigt Seite [nr] eines [seiten]-mal so hohen Bildschirms – wie nach dem Scrollen. */
    @Composable
    private fun Seite(nr: Int, seiten: Int, inhalt: @Composable () -> Unit) {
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
    private fun Rahmen(dunkel: Boolean = true, inhalt: @Composable () -> Unit) {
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
            EinsatzTheme(dunkel = dunkel, content = inhalt)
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

    @Test
    fun mehr() {
        updateGefunden()
        val vm = vm()
        seiten("mehr", 6) { Geruest(Bereich.MEHR, mehrPunkt = true) { MehrScreen(vm, daten, SnackbarHostState()) } }
    }
    /** Bildschirm mit der echten unteren Leiste der App. */
    @Composable
    private fun Geruest(bereich: Bereich, mehrPunkt: Boolean = false, inhalt: @Composable () -> Unit) {
        AppGeruest(bereich = bereich, onBereich = {}, mehrPunkt = mehrPunkt) { inhalt() }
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
            Rahmen { AnmeldeBereich(vm, SnackbarHostState(), startSeite = "registrieren", vorbelegt = beispielKonto) }
        }
        check(vm.codeSenden(beispielKonto.telefon) == null)
        val code = checkNotNull(vm.angezeigterCode)
        check(code.length == 6)
        paparazzi.snapshot("registrieren_code") {
            Rahmen { AnmeldeBereich(vm, SnackbarHostState(), startSeite = "registrieren", vorbelegt = beispielKonto) }
        }
        // Falscher Code wird abgelehnt, richtiger Code meldet an.
        check(vm.registrieren("Max", "Mustermann", "max.mustermann@beispiel.de", "0171 2345678", "000000".takeIf { it != code } ?: "111111") != null)
        check(vm.registrieren("Max", "Mustermann", "max.mustermann@beispiel.de", "+49 171 2345678", code) == null)
        check(vm.angemeldet && vm.konto?.vorname == "Max")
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
    fun ersterStartNachRegistrierung() {
        angemeldet(an = false, konto = null)
        val ordner = Files.createTempDirectory("einsatz").toFile()
        val vm = AppViewModel(TestPlattform(ordner))
        val bis = System.currentTimeMillis() + 10_000
        while (!vm.geladen && System.currentTimeMillis() < bis) Thread.sleep(10)
        check(vm.geladen && !vm.angemeldet && !vm.listeWaehlen)
        vm.codeSenden("0171 2345678")
        check(vm.registrieren("Max", "Mustermann", "max@beispiel.de", "0171 2345678", vm.angezeigterCode!!) == null)
        check(vm.listeWaehlen) { "Nach der ersten Registrierung soll die Liste gewählt werden" }
        paparazzi.snapshot("erster_start_liste") { Rahmen { EinsatzApp(vm) } }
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
