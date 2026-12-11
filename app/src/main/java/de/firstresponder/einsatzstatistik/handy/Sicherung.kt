package de.firstresponder.einsatzstatistik.handy

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import de.firstresponder.einsatzstatistik.AndroidPlattform
import de.firstresponder.einsatzstatistik.plattform.Schalter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Automatische Sicherung: nach jeder Änderung eine Sicherungsdatei (wie „Backup speichern“) –
 * entweder in eine selbst gewählte Datei (z. B. in Google Drive) oder in „Download/Einsatz-App“.
 * Dort liegt zusätzlich je Monat eine Fassung, damit auch ältere Stände erhalten bleiben.
 */
object Sicherung {
    private const val ORDNER = "Einsatz-App"

    /** Wird angezeigt, wenn keine eigene Datei gewählt ist (vor Android 10 gibt es den Standardort nicht). */
    val standardOrt: String get() = if (Build.VERSION.SDK_INT >= 29) "Download › $ORDNER" else ""

    suspend fun schreiben(ctx: Context, inhalt: ByteArray, name: String, monatsName: String) = withContext(Dispatchers.IO) {
        val ziel = AndroidPlattform(ctx).einstellungen.text(Schalter.SICHERUNG_ZIEL, "")
        if (ziel.isNotBlank()) {
            inDatei(ctx, Uri.parse(ziel), inhalt)
        } else if (Build.VERSION.SDK_INT >= 29) {
            inDownloads(ctx, name, inhalt)
            inDownloads(ctx, monatsName, inhalt)
        } else {
            error("Bitte zuerst eine Datei für die Sicherung wählen")
        }
    }

    private fun inDatei(ctx: Context, uri: Uri, inhalt: ByteArray) {
        val r = ctx.contentResolver
        val strom = try {
            r.openOutputStream(uri, "wt")
        } catch (_: Exception) {
            null
        } ?: try {
            r.openOutputStream(uri, "w")
        } catch (_: Exception) {
            null
        } ?: error("Die gewählte Datei ist nicht mehr erreichbar – bitte neu wählen")
        strom.use { it.write(inhalt) }
    }

    @RequiresApi(29)
    private fun inDownloads(ctx: Context, name: String, inhalt: ByteArray) {
        val r = ctx.contentResolver
        val pfad = Environment.DIRECTORY_DOWNLOADS + "/" + ORDNER + "/"
        val sammlung = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        // Eigene, schon vorhandene Datei ersetzen (andere Dateien sieht die App hier gar nicht).
        val vorhanden = r.query(
            sammlung,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME}=?",
            arrayOf(pfad, name),
            null,
        )?.use { c -> if (c.moveToFirst()) ContentUris.withAppendedId(sammlung, c.getLong(0)) else null }
        val uri = vorhanden ?: r.insert(
            sammlung,
            ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
                put(MediaStore.MediaColumns.RELATIVE_PATH, pfad)
            },
        ) ?: error("Die Sicherungsdatei konnte nicht angelegt werden")
        val strom = r.openOutputStream(uri, "wt") ?: error("Die Sicherungsdatei konnte nicht geschrieben werden")
        strom.use { it.write(inhalt) }
    }
}
