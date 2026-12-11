@file:OptIn(ExperimentalForeignApi::class)

package de.firstresponder.einsatzstatistik.plattform

import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.GpsStand
import de.firstresponder.einsatzstatistik.logik.GpsPunkt
import de.firstresponder.einsatzstatistik.logik.StreckenMesser
import de.firstresponder.einsatzstatistik.logik.adresseAus
import de.firstresponder.einsatzstatistik.logik.gpsAbschliessen
import de.firstresponder.einsatzstatistik.logik.gpsMessen
import de.firstresponder.einsatzstatistik.logik.gpsZwischenstand
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreLocation.CLActivityTypeAutomotiveNavigation
import platform.CoreLocation.CLGeocoder
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.CLPlacemark
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.Foundation.NSError
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationState
import platform.darwin.NSObject

/**
 * GPS auf dem iPhone: fragt nach der Erlaubnis („Beim Verwenden der App“) und misst die Anfahrt
 * von Status 3 bis Status 4. Die Messung muss beginnen, während die App offen ist (so verlangt es
 * iOS); danach läuft sie auch mit gesperrtem Bildschirm weiter (blaue Anzeige oben).
 *
 * Gesteuert wird alles über [abgleichen], das bei jeder Änderung des laufenden Einsatzes kommt.
 */
class IosStandort : NSObject(), CLLocationManagerDelegateProtocol {
    private val manager = CLLocationManager()
    private val warten = mutableListOf<(Boolean) -> Unit>()

    /** Wie der Entwurf geändert wird (vom Plattform-Code gesetzt). */
    var entwurfAendern: (((Entwurf) -> Entwurf) -> Unit)? = null

    /** Ortsliste der App (für den Vorschlag „Ort“). */
    var orte: () -> List<String> = { emptyList() }

    private var messer: StreckenMesser? = null
    private var letzter: CLLocation? = null
    private var gemeldetKm = -1.0
    private var laeuft = false

    init {
        manager.delegate = this
    }

    val status: Int get() = manager.authorizationStatus

    fun erlaubnisAnfragen(ergebnis: (Boolean) -> Unit) {
        if (status != kCLAuthorizationStatusNotDetermined) {
            ergebnis(standortErlaubt(status))
            return
        }
        warten += ergebnis
        manager.requestWhenInUseAuthorization()
    }

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        val s = manager.authorizationStatus
        if (s == kCLAuthorizationStatusNotDetermined) return
        val w = warten.toList()
        warten.clear()
        w.forEach { it(standortErlaubt(s)) }
    }

    /** Startet oder beendet die Messung passend zum Entwurf. Nur auf dem Hauptthread aufrufen. */
    fun abgleichen(entwurf: Entwurf?, gpsAn: Boolean) {
        val messen = gpsAn && standortErlaubt(status) && gpsMessen(entwurf)
        when {
            messen && !laeuft && entwurf != null -> starten(entwurf)
            !messen && laeuft -> beenden(entwurf)
        }
    }

    private fun starten(entwurf: Entwurf) {
        // iOS erlaubt den Start nur, solange die App im Vordergrund ist; sonst beim nächsten Öffnen.
        if (UIApplication.sharedApplication.applicationState == UIApplicationState.UIApplicationStateBackground) return
        laeuft = true
        messer = StreckenMesser(entwurf.gps?.meter ?: 0.0)
        letzter = null
        gemeldetKm = -1.0
        manager.desiredAccuracy = -1.0 // kCLLocationAccuracyBest
        manager.distanceFilter = 10.0
        manager.activityType = CLActivityTypeAutomotiveNavigation
        manager.pausesLocationUpdatesAutomatically = false
        try {
            manager.allowsBackgroundLocationUpdates = true
            manager.showsBackgroundLocationIndicator = true
        } catch (_: Throwable) {
        }
        manager.startUpdatingLocation()
        entwurfAendern?.invoke { z -> if (gpsMessen(z) && z.gps == null) z.copy(gps = GpsStand()) else z }
    }

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val m = messer ?: return
        didUpdateLocations.forEach { o ->
            val l = o as? CLLocation ?: return@forEach
            val p = l.coordinate.useContents {
                GpsPunkt(latitude, longitude, l.horizontalAccuracy, (l.timestamp.timeIntervalSince1970 * 1000).toLong())
            }
            if (m.punkt(p)) letzter = l
        }
        val km = m.kilometer
        if (km != gemeldetKm) {
            gemeldetKm = km
            val meter = m.meter
            entwurfAendern?.invoke { z -> gpsZwischenstand(z, meter) }
        }
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) = Unit

    private fun beenden(entwurf: Entwurf?) {
        laeuft = false
        manager.stopUpdatingLocation()
        try {
            manager.allowsBackgroundLocationUpdates = false
        } catch (_: Throwable) {
        }
        val m = messer ?: return
        messer = null
        val ort = letzter
        letzter = null
        // Nur abschließen, wenn der Einsatz noch läuft und Status 4 bzw. das Ende gesetzt ist.
        val z = entwurf ?: return
        if (!z.neu || !z.laufend || z.gps?.fertig == true) return
        if (z.einsatz.status4.isBlank() && z.einsatz.ende.isBlank()) return
        val meter = m.meter
        if (ort == null) {
            entwurfAendern?.invoke { x -> gpsAbschliessen(x, meter, emptyList(), "", emptyList()) }
            return
        }
        CLGeocoder().reverseGeocodeLocation(ort) { marken, _ ->
            val pm = marken?.firstOrNull() as? CLPlacemark
            val namen = listOfNotNull(pm?.subLocality, pm?.locality, pm?.subAdministrativeArea)
            val adresse = adresseAus(pm?.thoroughfare, pm?.subThoroughfare)
            aufHauptthread {
                val liste = orte()
                entwurfAendern?.invoke { x -> gpsAbschliessen(x, meter, namen, adresse, liste) }
            }
        }
    }
}
