package de.firstresponder.einsatzstatistik

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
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
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.ui.EinsaetzeScreen
import de.firstresponder.einsatzstatistik.ui.EinsatzEditor
import de.firstresponder.einsatzstatistik.ui.EinsatzTheme
import de.firstresponder.einsatzstatistik.ui.MehrScreen
import de.firstresponder.einsatzstatistik.ui.StammdatenScreen
import de.firstresponder.einsatzstatistik.ui.StatistikScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.nio.file.Files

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
    }

    @After
    fun aufraeumen() {
        Dispatchers.resetMain()
    }

    private fun vm(): AppViewModel = AppViewModel(TestAnwendung(paparazzi.context, Files.createTempDirectory("einsatz").toFile()))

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
        ) {
            EinsatzTheme(dunkel = dunkel, content = inhalt)
        }
    }

    private fun navigation(aktiv: Int): @Composable () -> Unit = {
        NavigationBar {
            listOf(
                "Einsätze" to Icons.AutoMirrored.Filled.ListAlt,
                "Statistik" to Icons.Filled.BarChart,
                "Stammdaten" to Icons.Filled.Tune,
                "Mehr" to Icons.Filled.MoreHoriz,
            ).forEachIndexed { i, (titel, icon) ->
                NavigationBarItem(selected = i == aktiv, onClick = {}, icon = { Icon(icon, null) }, label = { Text(titel) })
            }
        }
    }

    @Test
    fun einsaetze() {
        paparazzi.snapshot("einsaetze") { Rahmen { EinsaetzeScreen(daten, {}, {}, SnackbarHostState(), navigation(0)) } }
    }

    @Test
    fun einsaetzeHell() {
        paparazzi.snapshot("einsaetze_hell") { Rahmen(dunkel = false) { EinsaetzeScreen(daten, {}, {}, SnackbarHostState(), navigation(0)) } }
    }

    @Test
    fun einsaetzeLeer() {
        paparazzi.snapshot("einsaetze_leer") {
            Rahmen { EinsaetzeScreen(AppDaten.mitVorgaben(), {}, {}, SnackbarHostState(), navigation(0)) }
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
        for (i in 0..8) seiten("statistik_$i", 4) { StatistikScreen(daten, navigation(1), startBereich = i) }
    }

    @Test
    fun statistikHandy() {
        paparazzi.snapshot("statistik_handy_0") { Rahmen { StatistikScreen(daten, navigation(1), startBereich = 0) } }
        paparazzi.snapshot("statistik_handy_1") { Rahmen { StatistikScreen(daten, navigation(1), startBereich = 1) } }
    }

    @Test
    fun statistikHell() {
        for (i in listOf(0, 1, 2)) seiten("statistik_hell_$i", 3, dunkel = false) { StatistikScreen(daten, navigation(1), startBereich = i) }
    }

    @Test
    fun statistikLeer() {
        paparazzi.snapshot("statistik_leer") { Rahmen { StatistikScreen(AppDaten.mitVorgaben(), navigation(1)) } }
    }

    @Test
    fun stammdaten() {
        val vm = vm()
        paparazzi.snapshot("stammdaten") { Rahmen { StammdatenScreen(vm, daten, SnackbarHostState(), navigation(2)) } }
        paparazzi.snapshot("stammdaten_besatzung") {
            Rahmen { StammdatenScreen(vm, daten, SnackbarHostState(), navigation(2), startSeite = "besatzung") }
        }
        paparazzi.snapshot("stammdaten_hlr") { Rahmen { StammdatenScreen(vm, daten, SnackbarHostState(), navigation(2), startSeite = "hlr") } }
        paparazzi.snapshot("stammdaten_stichworte") {
            Rahmen { StammdatenScreen(vm, daten, SnackbarHostState(), navigation(2), startSeite = "stichworte") }
        }
        paparazzi.snapshot("stammdaten_kliniken_leer") {
            Rahmen { StammdatenScreen(vm, AppDaten.mitVorgaben(), SnackbarHostState(), navigation(2), startSeite = "kliniken") }
        }
    }

    @Test
    fun mehr() {
        val vm = vm()
        seiten("mehr", 3) { MehrScreen(vm, daten, SnackbarHostState(), navigation(3)) }
    }
}

/** Minimale Application für den ViewModel-Aufbau ohne Gerät. */
private class TestAnwendung(basis: Context, private val ordner: File) : Application() {
    init {
        attachBaseContext(basis)
    }

    override fun getFilesDir(): File = ordner
    override fun getApplicationContext(): Context = this
    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = TestEinstellungen
}

private object TestEinstellungen : SharedPreferences {
    private val werte = HashMap<String, Any?>()
    override fun getAll(): MutableMap<String, *> = werte
    override fun getString(key: String?, defValue: String?): String? = werte[key] as String? ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        werte[key] as MutableSet<String>? ?: defValues
    override fun getInt(key: String?, defValue: Int): Int = werte[key] as Int? ?: defValue
    override fun getLong(key: String?, defValue: Long): Long = werte[key] as Long? ?: defValue
    override fun getFloat(key: String?, defValue: Float): Float = werte[key] as Float? ?: defValue
    override fun getBoolean(key: String?, defValue: Boolean): Boolean = werte[key] as Boolean? ?: defValue
    override fun contains(key: String?): Boolean = werte.containsKey(key)
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String?, value: String?) = apply { werte[key!!] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { werte[key!!] = values }
        override fun putInt(key: String?, value: Int) = apply { werte[key!!] = value }
        override fun putLong(key: String?, value: Long) = apply { werte[key!!] = value }
        override fun putFloat(key: String?, value: Float) = apply { werte[key!!] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { werte[key!!] = value }
        override fun remove(key: String?) = apply { werte.remove(key) }
        override fun clear() = apply { werte.clear() }
        override fun commit(): Boolean = true
        override fun apply() = Unit
    }
}
