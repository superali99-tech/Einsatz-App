package de.firstresponder.einsatzstatistik.handy

import android.annotation.SuppressLint
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import de.firstresponder.einsatzstatistik.AndroidPlattform
import de.firstresponder.einsatzstatistik.Entwuerfe
import de.firstresponder.einsatzstatistik.benachrichtigung.EinsatzBenachrichtigung
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.GpsStand
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.logik.GpsPunkt
import de.firstresponder.einsatzstatistik.logik.StreckenMesser
import de.firstresponder.einsatzstatistik.logik.adresseAus
import de.firstresponder.einsatzstatistik.logik.einsatzMeldung
import de.firstresponder.einsatzstatistik.logik.gpsAbschliessen
import de.firstresponder.einsatzstatistik.logik.gpsAbschlussNoetig
import de.firstresponder.einsatzstatistik.logik.gpsMessen
import de.firstresponder.einsatzstatistik.logik.gpsZwischenstand
import de.firstresponder.einsatzstatistik.plattform.Schalter
import de.firstresponder.einsatzstatistik.plattform.standortErlaubt
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Misst mit GPS die Anfahrt von Status 3 bis Status 4 (nur mit „GPS: Kilometer & Ort“). Läuft als
 * Vordergrund-Dienst mit der Einsatz-Benachrichtigung, damit die Messung auch bei ausgeschaltetem
 * Bildschirm weitergeht. Bei Status 4 werden Kilometer, Ort und Adresse vorgeschlagen. Gespeichert
 * wird nur das Ergebnis – kein Standortverlauf.
 */
class GpsDienst : Service() {
    private var manager: LocationManager? = null
    private var messer: StreckenMesser? = null
    private var letzter: Location? = null
    private var gemeldetKm = -1.0
    private var wirdBeendet = false

    private val zuhoerer = LocationListener { l -> punkt(l) }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val ablage = Entwuerfe.ablage(AndroidPlattform(this))
        val z = ablage.laden()
        // Gestartet wird mit startService (nicht startForegroundService): Lehnt Android den
        // Vordergrund ab (z. B. App im Hintergrund), endet der Dienst einfach – ohne Absturz.
        if (!vordergrund(z)) {
            laeuft = false
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ABSCHLIESSEN) {
            abschliessen()
        } else if (messer == null && !wirdBeendet) {
            starten(z)
        }
        return START_NOT_STICKY
    }

    private fun vordergrund(z: Entwurf?): Boolean = try {
        val n = EinsatzBenachrichtigung.fuerDienst(this, z)
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(EinsatzBenachrichtigung.ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(EinsatzBenachrichtigung.ID, n)
        }
        true
    } catch (_: Exception) {
        false
    }

    @SuppressLint("MissingPermission") // standortErlaubt() wird direkt davor geprüft
    private fun starten(z: Entwurf?) {
        if (!gpsMessen(z) || !standortErlaubt(this)) {
            beenden(z)
            return
        }
        val m = StreckenMesser(z?.gps?.meter ?: 0.0)
        val lm = getSystemService(LocationManager::class.java)
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2_000L, 0f, zuhoerer, Looper.getMainLooper())
        } catch (_: Exception) {
            beenden(z)
            return
        }
        manager = lm
        messer = m
        letzter = null
        gemeldetKm = -1.0
        Entwuerfe.ablage(AndroidPlattform(this)).aendern { e -> if (gpsMessen(e) && e.gps == null) e.copy(gps = GpsStand()) else e }
    }

    private fun punkt(l: Location) {
        val m = messer ?: return
        val genau = if (l.hasAccuracy()) l.accuracy.toDouble() else 999.0
        if (m.punkt(GpsPunkt(l.latitude, l.longitude, genau, l.time))) letzter = l
        val km = m.kilometer
        if (km != gemeldetKm) {
            gemeldetKm = km
            val meter = m.meter
            Entwuerfe.ablage(AndroidPlattform(this)).aendern { e -> gpsZwischenstand(e, meter) }
        }
    }

    /** Status 4 (oder Ende): Messung beenden, Ort bestimmen, Ergebnis eintragen. */
    private fun abschliessen() {
        if (wirdBeendet) return
        wirdBeendet = true
        manager?.removeUpdates(zuhoerer)
        val m = messer
        messer = null
        val ablage = Entwuerfe.ablage(AndroidPlattform(this))
        val z = ablage.laden()
        if (m == null || !gpsAbschlussNoetig(z)) {
            beenden(z)
            return
        }
        val ort = letzter
        val meter = m.meter
        val app = applicationContext
        thread(name = "gps-ort") {
            var namen = emptyList<String>()
            var adresse = ""
            if (ort != null && Geocoder.isPresent()) {
                try {
                    @Suppress("DEPRECATION")
                    val a = Geocoder(app, Locale.GERMANY).getFromLocation(ort.latitude, ort.longitude, 1)?.firstOrNull()
                    if (a != null) {
                        namen = listOfNotNull(a.subLocality, a.locality, a.subAdminArea)
                        adresse = adresseAus(a.thoroughfare, a.subThoroughfare)
                    }
                } catch (_: Exception) {
                    // Ohne Internet gibt es keinen Ortsnamen – die Kilometer zählen trotzdem.
                }
            }
            val orte = runCatching { Speicher(AndroidPlattform(app).datenOrdner).laden().liste(ListenTyp.ORTE) }.getOrDefault(emptyList())
            ablage.aendern { e -> gpsAbschliessen(e, meter, namen, adresse, orte) }
            Handler(Looper.getMainLooper()).post { beenden(ablage.zustand) }
        }
    }

    private fun beenden(z: Entwurf?) {
        manager?.removeUpdates(zuhoerer)
        manager = null
        messer = null
        laeuft = false
        val behalten = einsatzMeldung(z) != null
        stopForeground(if (behalten) STOP_FOREGROUND_DETACH else STOP_FOREGROUND_REMOVE)
        stopSelf()
        if (behalten) EinsatzBenachrichtigung.aktualisieren(applicationContext, z, erzwingen = true)
    }

    override fun onDestroy() {
        manager?.removeUpdates(zuhoerer)
        laeuft = false
        super.onDestroy()
    }

    companion object {
        private const val ABSCHLIESSEN = "de.firstresponder.einsatzstatistik.GPS_ABSCHLIESSEN"

        @Volatile
        private var laeuft = false

        /** Startet oder beendet die Messung passend zum Entwurf (bei jeder Änderung aufgerufen). */
        fun abgleichen(ctx: Context, entwurf: Entwurf?) {
            val an = AndroidPlattform(ctx).einstellungen.wahr(Schalter.GPS, false) && standortErlaubt(ctx)
            val messen = an && gpsMessen(entwurf)
            try {
                when {
                    messen && !laeuft -> {
                        laeuft = true
                        ctx.startService(Intent(ctx, GpsDienst::class.java))
                    }
                    !messen && laeuft -> ctx.startService(Intent(ctx, GpsDienst::class.java).setAction(ABSCHLIESSEN))
                }
            } catch (_: Exception) {
                // Android erlaubt den Start gerade nicht (App im Hintergrund) – beim nächsten Öffnen.
                if (messen) laeuft = false
            }
        }
    }
}
