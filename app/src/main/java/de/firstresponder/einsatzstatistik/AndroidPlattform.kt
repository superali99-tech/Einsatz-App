package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.handy.Fristen
import de.firstresponder.einsatzstatistik.logik.FristErinnerung
import android.content.Context
import android.content.pm.PackageManager
import de.firstresponder.einsatzstatistik.benachrichtigung.EinsatzBenachrichtigung
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.handy.AlarmLauscher
import de.firstresponder.einsatzstatistik.handy.EinsatzWidget
import de.firstresponder.einsatzstatistik.handy.Erinnerung
import de.firstresponder.einsatzstatistik.handy.GpsDienst
import de.firstresponder.einsatzstatistik.handy.Kalender
import de.firstresponder.einsatzstatistik.handy.Sicherung
import de.firstresponder.einsatzstatistik.plattform.AlarmApp
import de.firstresponder.einsatzstatistik.plattform.AndroidEinstellungen
import de.firstresponder.einsatzstatistik.plattform.EINSTELLUNGEN_DATEI
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.KalenderInfo
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.plattform.apkBereit
import de.firstresponder.einsatzstatistik.plattform.apkInstallationOeffnen
import de.firstresponder.einsatzstatistik.plattform.apkLaden
import de.firstresponder.einsatzstatistik.plattform.apkStillInstallieren
import de.firstresponder.einsatzstatistik.plattform.installierenErlaubenOeffnen
import de.firstresponder.einsatzstatistik.plattform.installierenErlaubt
import de.firstresponder.einsatzstatistik.plattform.stillesUpdateMoeglich
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path
import okio.Path.Companion.toPath
import java.net.HttpURLConnection
import java.net.URL

/** Was die gemeinsame App auf Android braucht: Ordner, Einstellungen, Version, Benachrichtigung. */
class AndroidPlattform(ctx: Context) : Plattform {
    private val app = ctx.applicationContext ?: ctx

    override val datenOrdner: Path = app.filesDir.absolutePath.toPath()
    override val tempOrdner: Path = app.cacheDir.absolutePath.toPath()
    override val einstellungen: Einstellungen =
        AndroidEinstellungen(app.getSharedPreferences(EINSTELLUNGEN_DATEI, Context.MODE_PRIVATE))
    override val system: String = "android"
    override val versionName: String = BuildConfig.VERSION_NAME
    override val versionNummer: Int = BuildConfig.VERSION_CODE
    override val updateRepo: String = BuildConfig.UPDATE_REPO
    override val updateDatei: String = ".apk"

    override val istUpdate: Boolean
        get() = runCatching {
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            info.firstInstallTime != info.lastUpdateTime
        }.getOrDefault(false)

    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) {
        EinsatzBenachrichtigung.aktualisieren(app, entwurf, erzwingen)
        EinsatzWidget.aktualisieren(app, entwurf)
        GpsDienst.abgleichen(app, entwurf)
    }

    // ------------------------------------------------------------------ Handy-Funktionen (ab 1.5.0)

    override val gpsMoeglich: Boolean
        get() = app.packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)

    override val alarmKopplungMoeglich: Boolean = true
    override val alarmZugriffErlaubt: Boolean get() = AlarmLauscher.zugriffErlaubt(app)
    override fun alarmZugriffOeffnen() = AlarmLauscher.einstellungenOeffnen(app)
    override fun alarmKandidaten(): List<AlarmApp> = AlarmLauscher.kandidaten(app)

    override val widgetMoeglich: Boolean = true
    override fun widgetAnheften(): Boolean = EinsatzWidget.anheften(app)

    override val sicherungStandardOrt: String get() = Sicherung.standardOrt
    override suspend fun sicherungSchreiben(inhalt: ByteArray, name: String, monatsName: String) =
        Sicherung.schreiben(app, inhalt, name, monatsName)

    override val kalenderMoeglich: Boolean = true
    override suspend fun kalenderListe(): List<KalenderInfo> = Kalender.liste(app)
    override suspend fun kalenderEintragen(
        kalenderId: String,
        bisherige: String?,
        titel: String,
        ort: String,
        beschreibung: String,
        beginnMillis: Long,
        endeMillis: Long,
    ): String? = Kalender.eintragen(app, kalenderId, bisherige, titel, ort, beschreibung, beginnMillis, endeMillis)

    override suspend fun kalenderEntfernen(eintrag: String) = Kalender.entfernen(app, eintrag)

    override fun erinnerungPlanen(einsatzId: String, titel: String, text: String, nachMinuten: Int) =
        Erinnerung.planen(app, einsatzId, nachMinuten)

    override fun erinnerungEntfernen(einsatzId: String) = Erinnerung.entfernen(app, einsatzId)

    override fun fristenPlanen(erinnerungen: List<FristErinnerung>) = Fristen.planen(app, erinnerungen)

    override val kannUpdateInstallieren: Boolean = true

    override val updateStillMoeglich: Boolean get() = stillesUpdateMoeglich

    override val updateErlaubnisFehlt: Boolean get() = !installierenErlaubt(app)

    override fun updateErlaubnisOeffnen() = installierenErlaubenOeffnen(app)

    override suspend fun updateBereit(update: VerfuegbaresUpdate): Boolean = apkBereit(app, update)

    override suspend fun updateLaden(update: VerfuegbaresUpdate, fortschritt: (Float?) -> Unit) =
        apkLaden(app, update, "Einsatz-App/$versionName", fortschritt)

    override suspend fun updateInstallieren(update: VerfuegbaresUpdate, still: Boolean) {
        if (still) apkStillInstallieren(app, update) else apkInstallationOeffnen(app, update)
    }

    override suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort = withContext(Dispatchers.IO) {
        val v = URL(url).openConnection() as HttpURLConnection
        try {
            v.connectTimeout = 10_000
            v.readTimeout = 10_000
            kopfzeilen.forEach { (k, w) -> v.setRequestProperty(k, w) }
            val code = v.responseCode
            val text = if (code in 200..299) v.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } else ""
            HttpAntwort(code, text)
        } finally {
            v.disconnect()
        }
    }

    override suspend fun http(methode: String, url: String, kopfzeilen: Map<String, String>, inhalt: String?): HttpAntwort =
        withContext(Dispatchers.IO) {
            val v = URL(url).openConnection() as HttpURLConnection
            try {
                v.requestMethod = methode
                v.connectTimeout = 15_000
                v.readTimeout = 30_000
                v.instanceFollowRedirects = false
                v.useCaches = false
                kopfzeilen.forEach { (k, w) -> v.setRequestProperty(k, w) }
                if (inhalt != null) {
                    val bytes = inhalt.toByteArray(Charsets.UTF_8)
                    v.doOutput = true
                    v.setFixedLengthStreamingMode(bytes.size)
                    v.outputStream.use { it.write(bytes) }
                }
                val code = v.responseCode
                val strom = if (code in 200..299) v.inputStream else v.errorStream
                HttpAntwort(code, strom?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty())
            } finally {
                v.disconnect()
            }
        }
}
