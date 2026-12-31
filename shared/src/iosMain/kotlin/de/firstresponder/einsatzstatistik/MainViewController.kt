package de.firstresponder.einsatzstatistik

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.window.ComposeUIViewController
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.plattform.STANDORT
import de.firstresponder.einsatzstatistik.plattform.urlEingabe
import de.firstresponder.einsatzstatistik.ui.EinsatzApp
import de.firstresponder.einsatzstatistik.ui.EinsatzTheme
import de.firstresponder.einsatzstatistik.ui.uhrAussehen
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSURL
import platform.UIKit.UIStatusBarStyle
import platform.UIKit.UIStatusBarStyleDarkContent
import platform.UIKit.UIStatusBarStyleLightContent
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.UIKit.UIViewController
import platform.UIKit.addChildViewController
import platform.UIKit.didMoveToParentViewController

/** Gemeinsamer Zustand der iPhone-App (ein ViewModel für die ganze Laufzeit). */
object IosApp {
    val plattform: IosPlattform by lazy { IosPlattform() }
    val vm: AppViewModel by lazy { AppViewModel(plattform).also { it.neuigkeitenPruefen() } }
}

/** Aus Swift beim Start aufrufen (vor dem Ende von didFinishLaunching). */
fun appStart() {
    IosBenachrichtigung.einrichten()
    // GPS-Messung: Änderungen am laufenden Einsatz und die Ortsliste kommen aus der App.
    STANDORT.entwurfAendern = { f -> Entwuerfe.ablage(IosApp.plattform).aendern(f) }
    STANDORT.orte = { IosApp.vm.daten.value.liste(ListenTyp.ORTE) }
}

/**
 * Schnellaktion vom Home-Bildschirm (App-Symbol gedrückt halten), z. B.
 * „de.firstresponder.einsatzstatistik.start“ oder „….status3“.
 */
fun schnellaktion(typ: String) {
    IosApp.vm.schnellaktion(typ.substringAfterLast('.'))
}

/** Die App geht in den Hintergrund (wie onStop auf Android). */
fun imHintergrund() {
    IosApp.vm.appVerlassen()
}

/** Datei (Einladung, Backup, Excel), die mit der App geöffnet wurde. */
fun dateiOeffnen(url: NSURL) {
    IosApp.vm.dateiEmpfangen(urlEingabe(url))
}

/** Die App kommt in den Vordergrund (wie onStart auf Android). */
fun imVordergrund() {
    IosApp.vm.appSichtbar()
}

/**
 * Hülle um die Compose-Oberfläche, damit Statusleiste und System-Dialoge (Teilen, Dateien)
 * zur gewählten Darstellung (dunkel, hell, wie das System) passen.
 */
@OptIn(ExperimentalForeignApi::class)
private class Huelle : UIViewController(nibName = null, bundle = null) {
    var dunkel = true
        set(wert) {
            if (field != wert) {
                field = wert
                setNeedsStatusBarAppearanceUpdate()
            }
        }

    var darstellung: Darstellung = Darstellung.DUNKEL
        set(wert) {
            field = wert
            stilAnwenden()
        }

    private fun stilAnwenden() {
        val stil = when (darstellung) {
            Darstellung.DUNKEL -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
            Darstellung.HELL -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
            Darstellung.SYSTEM -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
        }
        view.window?.overrideUserInterfaceStyle = stil
    }

    override fun viewDidAppear(animated: Boolean) {
        super.viewDidAppear(animated)
        stilAnwenden()
    }

    private val inhalt: UIViewController = ComposeUIViewController {
        val vm = IosApp.vm
        val systemDunkel = isSystemInDarkTheme()
        val uhr = uhrAussehen(vm)
        // Im Nachtdienst-Modus sind auch Tastatur und Systemdialoge dunkel.
        val gewuenscht = if (uhr.nacht) Darstellung.DUNKEL else vm.darstellung
        val d = when (gewuenscht) {
            Darstellung.DUNKEL -> true
            Darstellung.HELL -> false
            Darstellung.SYSTEM -> systemDunkel
        }
        SideEffect {
            dunkel = d
            if (darstellung != gewuenscht) darstellung = gewuenscht
        }
        EinsatzTheme(
            dunkel = d,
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

    override fun viewDidLoad() {
        super.viewDidLoad()
        addChildViewController(inhalt)
        inhalt.view.setFrame(view.bounds)
        inhalt.view.autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
        view.addSubview(inhalt.view)
        inhalt.didMoveToParentViewController(this)
    }

    override fun preferredStatusBarStyle(): UIStatusBarStyle =
        if (dunkel) UIStatusBarStyleLightContent else UIStatusBarStyleDarkContent
}

/** Einstieg für Swift: der Haupt-ViewController der App. */
fun MainViewController(): UIViewController = Huelle()
