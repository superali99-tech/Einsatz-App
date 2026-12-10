package de.firstresponder.einsatzstatistik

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
import de.firstresponder.einsatzstatistik.plattform.uriEingabe
import de.firstresponder.einsatzstatistik.ui.EinsatzApp
import de.firstresponder.einsatzstatistik.ui.EinsatzTheme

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
            dateiAusIntent(intent)
            vm.neuigkeitenPruefen()
        }
        setContent {
            val systemDunkel = isSystemInDarkTheme()
            val dunkel = when (vm.darstellung) {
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
            EinsatzTheme(dunkel = dunkel) {
                EinsatzApp(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        ausBenachrichtigung(intent)
        dateiAusIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        vm.updateAutomatischPruefen()
    }

    /** Antippen der Einsatz-Benachrichtigung öffnet direkt das Formular. */
    private fun ausBenachrichtigung(intent: Intent?) {
        if (intent?.getBooleanExtra(EinsatzBenachrichtigung.EXTRA_EDITOR, false) == true) {
            vm.editorOeffnen()
            intent.removeExtra(EinsatzBenachrichtigung.EXTRA_EDITOR)
        }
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
