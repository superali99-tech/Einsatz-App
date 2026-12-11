package de.firstresponder.einsatzstatistik.plattform

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import de.firstresponder.einsatzstatistik.update.UpdateSchluessel
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import javax.net.ssl.SSLException

/*
 * Updates auf Android: Die neue APK wird in den privaten Zwischenspeicher der App geladen und
 * geprüft – gehört sie zu dieser App, ist sie neuer, mit demselben Schlüssel signiert und stimmt
 * die Prüfsumme? Danach gibt es zwei Wege:
 *
 *  • mit Nachfrage: Die Installation von Android öffnet sich (einmal „Aktualisieren“ tippen,
 *    am Ende „Öffnen“). So beim Tippen auf „Aktualisieren“ und vor Android 12.
 *  • ohne Nachfrage: Ab Android 12 darf eine App sich selbst aktualisieren, ohne zu fragen –
 *    wenn ihr „Apps installieren“ erlaubt wurde. Das passiert, wenn man die App verlässt.
 *
 * Fehler kommen als [IOException] mit verständlichem Text.
 */

/** Name der Einstellungen-Datei der App (SharedPreferences). */
const val EINSTELLUNGEN_DATEI = "einstellungen"

private const val APK_TYP = "application/vnd.android.package-archive"
private const val EXTRA_VERSION = "de.firstresponder.einsatzstatistik.UPDATE_VERSION"

private fun updateOrdner(app: Context) = File(app.cacheDir, "update")

private fun updateDatei(app: Context, version: String) =
    File(updateOrdner(app), "Einsatz-App-" + version.filter { it.isLetterOrDigit() || it == '.' || it == '-' } + ".apk")

/** Kann diese Android-Version eigene Updates ohne Nachfrage installieren? (Ab Android 12) */
val stillesUpdateMoeglich: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Hat der Nutzer der App „Apps installieren“ erlaubt? */
fun installierenErlaubt(ctx: Context): Boolean = runCatching { ctx.packageManager.canRequestPackageInstalls() }.getOrDefault(false)

/** Öffnet die Einstellung „Apps installieren“ für diese App. */
fun installierenErlaubenOeffnen(ctx: Context) {
    val app = ctx.applicationContext ?: ctx
    val gezielt = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + app.packageName))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        app.startActivity(gezielt)
    } catch (_: ActivityNotFoundException) {
        runCatching { app.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

/** Ist die Datei für [u] schon geladen und in Ordnung? */
suspend fun apkBereit(ctx: Context, u: VerfuegbaresUpdate): Boolean = withContext(Dispatchers.IO) {
    val app = ctx.applicationContext ?: ctx
    val datei = updateDatei(app, u.version)
    datei.isFile && dateiPruefen(app, datei, u) == null
}

/** Lädt die neue Version (falls noch nicht geladen) und prüft sie. */
suspend fun apkLaden(ctx: Context, u: VerfuegbaresUpdate, userAgent: String, fortschritt: (Float?) -> Unit) {
    val app = ctx.applicationContext ?: ctx
    val url = u.download ?: throw IOException("Für diese Version gibt es keine Android-Datei.")
    withContext(Dispatchers.IO) {
        val ordner = updateOrdner(app)
        ordner.mkdirs()
        val ziel = updateDatei(app, u.version)
        // Schon geladen (z. B. weil erst die Installation erlaubt werden musste)? Dann nicht noch einmal laden.
        if (ziel.isFile && dateiPruefen(app, ziel, u) == null) {
            fortschritt(1f)
            return@withContext
        }
        // Ältere Updates und abgebrochene Downloads wegräumen.
        ordner.listFiles()?.forEach { it.delete() }
        val tmp = File(ordner, ziel.name + ".laden")
        try {
            laden(url, tmp, userAgent, fortschritt)
            dateiPruefen(app, tmp, u)?.let { throw IOException(it) }
            if (!tmp.renameTo(ziel)) throw IOException("Die neue Version konnte nicht gespeichert werden.")
        } finally {
            tmp.delete()
        }
    }
}

/** Geladene Updates löschen (nach dem Update werden die Dateien nicht mehr gebraucht). */
fun apkUpdatesEntfernen(ctx: Context) {
    runCatching { updateOrdner(ctx.applicationContext ?: ctx).deleteRecursively() }
}

/**
 * Öffnet die Installation von Android für die geladene Version: Android fragt einmal nach und
 * bietet danach „Öffnen“ an. Beim ersten Mal fragt Android außerdem, ob die App Apps installieren darf.
 */
fun apkInstallationOeffnen(ctx: Context, u: VerfuegbaresUpdate) {
    val app = ctx.applicationContext ?: ctx
    val datei = updateDatei(app, u.version)
    if (!datei.isFile) throw IOException("Die neue Version ist nicht mehr da – bitte noch einmal „Aktualisieren“ tippen.")
    val uri = FileProvider.getUriForFile(app, app.packageName + ".dateien", datei)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, APK_TYP)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        app.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        throw IOException("Die Installation konnte nicht geöffnet werden.")
    }
}

/**
 * Installiert die geladene Version über den PackageInstaller – ab Android 12 ohne Nachfrage
 * (die App aktualisiert sich selbst, die Erlaubnis „Apps installieren“ ist da). Android beendet
 * dabei die App; beim nächsten Öffnen läuft die neue Version. Das Ergebnis kommt an
 * [UpdateStatusEmpfaenger]. Läuft auch zu Ende, wenn die App gerade geschlossen wird.
 */
suspend fun apkStillInstallieren(ctx: Context, u: VerfuegbaresUpdate) = withContext(NonCancellable + Dispatchers.IO) {
    val app = ctx.applicationContext ?: ctx
    val datei = updateDatei(app, u.version)
    if (!datei.isFile) throw IOException("Die neue Version ist nicht mehr da.")
    val installer = app.packageManager.packageInstaller
    val parameter = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
        setAppPackageName(app.packageName)
        setSize(datei.length())
        setInstallReason(PackageManager.INSTALL_REASON_USER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
    }
    val id = installer.createSession(parameter)
    var abgeschickt = false
    try {
        installer.openSession(id).use { sitzung ->
            sitzung.openWrite("Einsatz-App.apk", 0, datei.length()).use { aus ->
                datei.inputStream().use { it.copyTo(aus, 64 * 1024) }
                sitzung.fsync(aus)
            }
            sitzung.commit(statusEmpfaenger(app, id, u.version))
            abgeschickt = true
        }
    } catch (ex: Exception) {
        throw IOException(ex.message ?: "Die Installation konnte nicht gestartet werden.", ex)
    } finally {
        if (!abgeschickt) runCatching { installer.abandonSession(id) }
    }
}

private fun statusEmpfaenger(app: Context, sitzung: Int, version: String): IntentSender {
    val intent = Intent(app, UpdateStatusEmpfaenger::class.java)
        .setPackage(app.packageName)
        .putExtra(EXTRA_VERSION, version)
    // Android trägt das Ergebnis in den Intent ein, deshalb ab Android 12 ausdrücklich veränderbar.
    val flags = PendingIntent.FLAG_UPDATE_CURRENT or
        (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
    return PendingIntent.getBroadcast(app, sitzung, intent, flags).intentSender
}

/**
 * Ergebnis der Installation ohne Nachfrage. Bei Erfolg ist die App schon ersetzt – dann ist nichts
 * zu tun. Klappt es nicht, merkt sich die App den Grund und fragt beim nächsten Öffnen selbst.
 */
class UpdateStatusEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        if (status == PackageInstaller.STATUS_SUCCESS) return
        val version = intent.getStringExtra(EXTRA_VERSION).orEmpty()
        val grund = when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // Das Handy will doch nachfragen (z. B. Vorgabe des Herstellers). Nicht im Hintergrund
                // dazwischenfunken: Vorgang verwerfen, beim nächsten Öffnen fragt die App selbst.
                val sitzung = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
                if (sitzung >= 0) runCatching { context.packageManager.packageInstaller.abandonSession(sitzung) }
                "Android möchte vorher nachfragen"
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> "abgebrochen"
            PackageInstaller.STATUS_FAILURE_STORAGE -> "zu wenig Speicherplatz"
            PackageInstaller.STATUS_FAILURE_BLOCKED -> "vom Handy blockiert"
            else -> intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)?.takeIf { it.isNotBlank() }
                ?: "Fehler $status"
        }
        val prefs = context.getSharedPreferences(EINSTELLUNGEN_DATEI, Context.MODE_PRIVATE)
        // Der erste Grund zählt (nach dem Verwerfen meldet Android noch „abgebrochen“).
        if (prefs.getString(UpdateSchluessel.STILL_FEHLER, null)?.substringBefore('|') != version) {
            prefs.edit().putString(UpdateSchluessel.STILL_FEHLER, "$version|$grund").apply()
        }
    }
}

private suspend fun laden(url: String, ziel: File, userAgent: String, fortschritt: (Float?) -> Unit) {
    val v = URL(url).openConnection() as HttpURLConnection
    try {
        v.instanceFollowRedirects = true
        v.connectTimeout = 15_000
        v.readTimeout = 30_000
        v.setRequestProperty("User-Agent", userAgent)
        val code = v.responseCode
        if (code !in 200..299) throw IOException("Download fehlgeschlagen (Code $code). Bitte später noch einmal versuchen.")
        val gesamt = v.contentLengthLong
        var geladen = 0L
        var zuletzt = -1
        fortschritt(if (gesamt > 0) 0f else null)
        v.inputStream.use { ein ->
            ziel.outputStream().use { aus ->
                val puffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = ein.read(puffer)
                    if (n < 0) break
                    aus.write(puffer, 0, n)
                    geladen += n
                    if (gesamt > 0) {
                        val prozent = (geladen * 100 / gesamt).toInt()
                        if (prozent != zuletzt) {
                            zuletzt = prozent
                            fortschritt(geladen.toFloat() / gesamt)
                        }
                    }
                }
            }
        }
        if (gesamt > 0 && geladen != gesamt) throw IOException("Der Download wurde unterbrochen. Bitte noch einmal versuchen.")
    } catch (ex: IOException) {
        throw when (ex) {
            is UnknownHostException, is ConnectException, is InterruptedIOException, is SSLException ->
                IOException("Keine Internetverbindung – bitte später noch einmal versuchen.")
            else -> ex
        }
    } finally {
        v.disconnect()
    }
}

/** null = alles in Ordnung, sonst der Grund, warum die Datei nicht installiert werden kann. */
private fun dateiPruefen(app: Context, datei: File, u: VerfuegbaresUpdate): String? {
    u.groesse?.let { if (datei.length() != it) return "Die geladene Datei ist unvollständig. Bitte noch einmal versuchen." }
    u.sha256?.let { if (!sha256(datei).equals(it, ignoreCase = true)) return "Die geladene Datei ist beschädigt. Bitte noch einmal versuchen." }
    return apkPruefen(app, datei)
}

/** SHA-256-Prüfsumme einer Datei, klein geschrieben. */
fun sha256(datei: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    datei.inputStream().use { ein ->
        val puffer = ByteArray(64 * 1024)
        while (true) {
            val n = ein.read(puffer)
            if (n < 0) break
            md.update(puffer, 0, n)
        }
    }
    return md.digest().joinToString("") { b -> (b.toInt() and 0xff).toString(16).padStart(2, '0') }
}

/** null = alles in Ordnung, sonst der Grund, warum die Datei nicht installiert werden kann. */
private fun apkPruefen(app: Context, datei: File): String? {
    val pm = app.packageManager
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else 0
    val neu = pm.getPackageArchiveInfo(datei.path, flags) ?: return "Die geladene Datei ist keine gültige App."
    if (neu.packageName != app.packageName) return "Die geladene Datei gehört zu einer anderen App."
    val alt = runCatching { pm.getPackageInfo(app.packageName, flags) }.getOrNull() ?: return null
    // Nur echte Updates: dieselbe Version noch einmal zu installieren, würde sich endlos wiederholen.
    if (versionsNummer(neu) <= versionsNummer(alt)) return "Die geladene Version ist nicht neuer als die installierte."
    if (Build.VERSION.SDK_INT >= 28) {
        val neueSignatur = neu.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet()
        val alteSignatur = alt.signingInfo?.apkContentsSigners?.map { it.toCharsString() }?.toSet()
        if (!neueSignatur.isNullOrEmpty() && !alteSignatur.isNullOrEmpty() && neueSignatur != alteSignatur) {
            return "Die neue Version ist anders signiert und kann nicht über diese App installiert werden. " +
                "Bitte die neue Version von der Download-Seite installieren."
        }
    }
    return null
}

@Suppress("DEPRECATION")
private fun versionsNummer(p: PackageInfo): Long =
    if (Build.VERSION.SDK_INT >= 28) p.longVersionCode else p.versionCode.toLong()
