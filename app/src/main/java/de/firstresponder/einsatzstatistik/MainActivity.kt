package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.handy.Fristen
import de.firstresponder.einsatzstatistik.SCHNELL_FRISTEN
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.firstresponder.einsatzstatistik.benachrichtigung.EinsatzBenachrichtigung
import de.firstresponder.einsatzstatistik.handy.Erinnerung
import de.firstresponder.einsatzstatistik.plattform.uriEingabe
import de.firstresponder.einsatzstatistik.ui.EinsatzApp
import de.firstresponder.einsatzstatistik.ui.EinsatzTheme
import de.firstresponder.einsatzstatistik.ui.uhrAussehen

private const val SCHNELL_PRAEFIX = "de.firstresponder.einsatzstatistik.SCHNELL_"

/** Längster Text, der aus „Teilen“ angenommen wird (eine Einladung kann ein paar Tausend Zeichen haben). */
private const val TEXT_HOECHSTENS_ZEICHEN = 200_000

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels {
        viewModelFactory { initializer { AppViewModel(AndroidPlattform(application)) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Startbildschirm: nur so lange, bis die Daten geladen sind, dann schnell ausblenden.
        val start = installSplashScreen()
        start.setKeepOnScreenCondition { !vm.geladen }
        start.setOnExitAnimationListener { sicht ->
            try {
                sicht.iconView.animate().scaleX(1.3f).scaleY(1.3f).setDuration(200).start()
                sicht.view.animate().alpha(0f).setDuration(200).withEndAction { sicht.remove() }.start()
            } catch (_: Exception) {
                sicht.remove()
            }
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            ausBenachrichtigung(intent)
            schnellaktionAusIntent(intent)
            if (!textAusIntent(intent)) dateiAusIntent(intent)
            vm.neuigkeitenPruefen()
        }
        setContent {
            val systemDunkel = isSystemInDarkTheme()
            val uhr = uhrAussehen(vm)
            val dunkel = uhr.nacht || when (vm.darstellung) {
                Darstellung.DUNKEL -> true
                Darstellung.HELL -> false
                Darstellung.SYSTEM -> systemDunkel
            }
            DisposableEffect(dunkel) {
                val stil = if (dunkel) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = stil, navigationBarStyle = stil)
                onDispose { }
            }
            EinsatzTheme(
                dunkel = dunkel,
                akzent = vm.akzent,
                schrift = vm.schrift,
                nacht = uhr.nacht,
                grosseKnoepfe = vm.grosseKnoepfe,
                bunteKarten = vm.bunteKarten,
                festlich = uhr.festlich,
            ) {
                EinsatzApp(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        ausBenachrichtigung(intent)
        schnellaktionAusIntent(intent)
        if (!textAusIntent(intent)) dateiAusIntent(intent)
    }

    /** Hat die App selbst eine andere App geöffnet (Datei wählen, Teilen, Link)? */
    private var andereAppGeoeffnet = false

    override fun onStart() {
        super.onStart()
        andereAppGeoeffnet = false
        vm.appSichtbar()
    }

    override fun onStop() {
        super.onStop()
        // Wer die App verlässt, bekommt ein geladenes Update jetzt installiert – nicht aber, wenn die
        // App gerade selbst etwas geöffnet hat (Datei wählen, Teilen …) oder sich nur dreht.
        vm.appVerlassen(extern = andereAppGeoeffnet || isChangingConfigurations)
    }

    /** Alle Starts anderer Seiten aus der App laufen hier durch (auch Dateiauswahl und Teilen). */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        andereAppGeoeffnet = true
        super.startActivityForResult(intent, requestCode, options)
    }

    /** Antippen der Einsatz-Benachrichtigung öffnet direkt das Formular. */
    private fun ausBenachrichtigung(intent: Intent?) {
        if (intent?.getBooleanExtra(EinsatzBenachrichtigung.EXTRA_EDITOR, false) == true) {
            vm.editorOeffnen()
            intent.removeExtra(EinsatzBenachrichtigung.EXTRA_EDITOR)
        }
    }

    /**
     * App-Symbol gedrückt halten → „Neuer Einsatz“, „Status 3“, … (Aktion …SCHNELL_START usw.)
     * oder Antippen einer Erinnerung an fehlende Angaben (Einsatz zum Bearbeiten öffnen).
     */
    private fun schnellaktionAusIntent(intent: Intent?) {
        val aktion = intent?.action
        if (aktion != null && aktion.startsWith(SCHNELL_PRAEFIX)) {
            vm.schnellaktion(aktion.removePrefix(SCHNELL_PRAEFIX).lowercase())
            intent.action = null
        }
        val einsatz = intent?.getStringExtra(Erinnerung.EXTRA_EINSATZ)
        if (einsatz != null) {
            vm.schnellaktion(SCHNELL_BEARBEITEN + einsatz)
            intent.removeExtra(Erinnerung.EXTRA_EINSATZ)
        }
        if (intent?.getBooleanExtra(Fristen.EXTRA_FRISTEN, false) == true) {
            vm.schnellaktion(SCHNELL_FRISTEN)
            intent.removeExtra(Fristen.EXTRA_FRISTEN)
        }
    }

    /**
     * Text, der per „Teilen“ an die App geschickt wurde: eine Einladung (mit Einladungscode, z. B. aus
     * WhatsApp) oder ein Alarmtext (z. B. aus der Alarm-App oder einer SMS). Der Text selbst wird nicht
     * gespeichert.
     */
    private fun textAusIntent(intent: Intent?): Boolean {
        if (intent?.action != Intent.ACTION_SEND || intent.type?.startsWith("text/plain") != true) return false
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (text.isEmpty()) return false
        vm.textEmpfangen(text.take(TEXT_HOECHSTENS_ZEICHEN))
        intent.action = null
        return true
    }

    /** Einladung, Backup oder Excel-Datei, die mit der App geöffnet oder an sie geteilt wurde. */
    private fun dateiAusIntent(intent: Intent?) {
        val uri: Uri? = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        if (uri != null) {
            vm.dateiEmpfangen(uriEingabe(applicationContext, uri))
            intent?.action = null
        }
    }
}
