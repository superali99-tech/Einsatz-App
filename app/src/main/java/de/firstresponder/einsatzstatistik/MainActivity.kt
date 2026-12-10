package de.firstresponder.einsatzstatistik

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import de.firstresponder.einsatzstatistik.benachrichtigung.EinsatzBenachrichtigung
import de.firstresponder.einsatzstatistik.ui.EinsatzApp
import de.firstresponder.einsatzstatistik.ui.EinsatzTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            ausBenachrichtigung(intent)
            vm.neuigkeitenPruefen(istUpdate())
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

    /** Wurde die App über eine ältere Version installiert? (Dann einmal "Was ist neu" zeigen.) */
    private fun istUpdate(): Boolean = runCatching {
        val info = packageManager.getPackageInfo(packageName, 0)
        info.firstInstallTime != info.lastUpdateTime
    }.getOrDefault(false)
}
