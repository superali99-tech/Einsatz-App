package de.firstresponder.einsatzstatistik.plattform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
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
import javax.net.ssl.SSLException

/**
 * „Aktualisieren“ auf Android: lädt die neue APK in den privaten Zwischenspeicher der App und
 * öffnet danach die Installation von Android (dort noch einmal „Aktualisieren“ tippen).
 *
 * Vorher wird geprüft, ob die Datei wirklich zu dieser App gehört, nicht älter ist und mit
 * demselben Schlüssel signiert wurde – sonst würde Android die Installation ohnehin ablehnen.
 * Fehler kommen als [IOException] mit verständlichem Text.
 */
suspend fun apkLadenUndInstallieren(
    ctx: Context,
    url: String,
    version: String,
    userAgent: String,
    fortschritt: (Float?) -> Unit,
) {
    val app = ctx.applicationContext ?: ctx
    val datei = withContext(Dispatchers.IO) {
        val ordner = File(app.cacheDir, "update")
        ordner.mkdirs()
        val name = "Einsatz-App-" + version.filter { it.isLetterOrDigit() || it == '.' || it == '-' } + ".apk"
        val ziel = File(ordner, name)
        // Schon geladen (z. B. weil erst die Installation erlaubt werden musste)? Dann nicht noch einmal laden.
        if (ziel.isFile && apkPruefen(app, ziel) == null) {
            fortschritt(1f)
            return@withContext ziel
        }
        ordner.listFiles()?.forEach { it.delete() }
        val tmp = File(ordner, "$name.laden")
        try {
            laden(url, tmp, userAgent, fortschritt)
            apkPruefen(app, tmp)?.let { throw IOException(it) }
            if (!tmp.renameTo(ziel)) throw IOException("Die neue Version konnte nicht gespeichert werden.")
        } finally {
            tmp.delete()
        }
        ziel
    }
    val uri = FileProvider.getUriForFile(app, app.packageName + ".dateien", datei)
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        app.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        throw IOException("Die Installation konnte nicht geöffnet werden.")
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
private fun apkPruefen(app: Context, datei: File): String? {
    val pm = app.packageManager
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else 0
    val neu = pm.getPackageArchiveInfo(datei.path, flags) ?: return "Die geladene Datei ist keine gültige App."
    if (neu.packageName != app.packageName) return "Die geladene Datei gehört zu einer anderen App."
    val alt = runCatching { pm.getPackageInfo(app.packageName, flags) }.getOrNull() ?: return null
    if (versionsNummer(neu) < versionsNummer(alt)) return "Die geladene Version ist älter als die installierte."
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
