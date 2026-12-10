package de.firstresponder.einsatzstatistik.plattform

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/** Größte Datei, die eingelesen wird (Schutz vor riesigen Dateien). */
private const val MAX_DATEI = 64L * 1024 * 1024

@Composable
actual fun rememberSpeichernUnter(mimeTyp: String, gewaehlt: (Ausgabe) -> Unit): (dateiname: String) -> Unit {
    val ctx = LocalContext.current.applicationContext
    val aktuell by rememberUpdatedState(gewaehlt)
    val starter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mimeTyp)) { uri ->
        if (uri != null) {
            aktuell(
                Ausgabe { inhalt ->
                    withContext(Dispatchers.IO) { schreiben(ctx, uri, inhalt) }
                    true
                },
            )
        }
    }
    return remember(starter) { { name -> starter.launch(name) } }
}

/** "wt" leert eine vorhandene Datei; nicht jeder Speicheranbieter kennt den Modus, dann "w". */
private fun schreiben(ctx: Context, uri: Uri, inhalt: ByteArray) {
    val strom = try {
        ctx.contentResolver.openOutputStream(uri, "wt")
    } catch (_: Exception) {
        null
    } ?: ctx.contentResolver.openOutputStream(uri, "w")
    (strom ?: error("Datei kann nicht geschrieben werden")).use { it.write(inhalt) }
}

@Composable
actual fun rememberDateiOeffnen(gewaehlt: (Eingabe) -> Unit): () -> Unit {
    val ctx = LocalContext.current.applicationContext
    val aktuell by rememberUpdatedState(gewaehlt)
    val starter = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) aktuell(uriEingabe(ctx, uri))
    }
    return remember(starter) { { starter.launch(arrayOf("*/*")) } }
}

/** Liest eine Datei, die per Auswahl, "Öffnen mit" oder "Teilen" an die App ging. */
fun uriEingabe(ctx: Context, uri: Uri): Eingabe = Eingabe {
    withContext(Dispatchers.IO) {
        val strom = ctx.contentResolver.openInputStream(uri) ?: error("Datei kann nicht geöffnet werden")
        strom.use { it.begrenztLesen(MAX_DATEI) }
    }
}

private fun InputStream.begrenztLesen(max: Long): ByteArray {
    val aus = ByteArrayOutputStream()
    val puffer = ByteArray(64 * 1024)
    var gesamt = 0L
    while (true) {
        val n = read(puffer)
        if (n < 0) break
        gesamt += n
        if (gesamt > max) error("Datei ist zu groß")
        aus.write(puffer, 0, n)
    }
    return aus.toByteArray()
}

@Composable
actual fun rememberTeilen(fehler: (String) -> Unit): (Teilen) -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val aktuellerFehler by rememberUpdatedState(fehler)
    return remember(ctx, scope) {
        { t ->
            scope.launch {
                try {
                    val intent = withContext(Dispatchers.IO) { teilenIntent(ctx, t) }
                    ctx.startActivity(Intent.createChooser(intent, t.betreff))
                } catch (ex: Exception) {
                    aktuellerFehler("Teilen nicht möglich: ${ex.message ?: ex::class.simpleName}")
                }
            }
        }
    }
}

private fun teilenIntent(ctx: Context, t: Teilen): Intent {
    val ordner = File(ctx.cacheDir, "teilen")
    ordner.deleteRecursively()
    ordner.mkdirs()
    val autoritaet = ctx.packageName + ".dateien"
    val uris = ArrayList<Uri>()
    val typen = ArrayList<String>()
    t.dateien.forEach { d ->
        val f = File(ordner, d.name)
        f.writeBytes(d.inhalt)
        uris += FileProvider.getUriForFile(ctx, autoritaet, f)
        typen += d.mimeTyp
    }
    if (t.appMitsenden) {
        val ziel = File(ordner, "Einsatz-App.apk")
        File(ctx.applicationInfo.sourceDir).copyTo(ziel, overwrite = true)
        uris += FileProvider.getUriForFile(ctx, autoritaet, ziel)
        typen += "application/vnd.android.package-archive"
    }
    val intent = when (uris.size) {
        0 -> Intent(Intent.ACTION_SEND).setType("text/plain")
        1 -> Intent(Intent.ACTION_SEND).setType(typen[0]).putExtra(Intent.EXTRA_STREAM, uris[0])
        else -> Intent(Intent.ACTION_SEND_MULTIPLE)
            .setType(if (typen.distinct().size == 1) typen[0] else "*/*")
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    }
    if (uris.isNotEmpty()) {
        val clip = ClipData.newRawUri(t.betreff, uris[0])
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        intent.clipData = clip
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    intent.putExtra(Intent.EXTRA_SUBJECT, t.betreff)
    intent.putExtra(Intent.EXTRA_TEXT, t.text)
    return intent
}

/** Darf die App gerade Benachrichtigungen zeigen? (Ab Android 13 nur mit Erlaubnis.) */
fun benachrichtigungenErlaubt(ctx: Context): Boolean = runCatching {
    val berechtigt = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    berechtigt && NotificationManagerCompat.from(ctx).areNotificationsEnabled()
}.getOrDefault(true)

fun benachrichtigungsEinstellungenOeffnen(ctx: Context) {
    runCatching {
        ctx.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

@Composable
actual fun rememberBenachrichtigungsErlaubnis(): BenachrichtigungsErlaubnis {
    val ctx = LocalContext.current
    val zustand = remember { mutableStateOf(benachrichtigungenErlaubt(ctx)) }
    val rueckmeldung = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    LifecycleResumeEffect(Unit) {
        zustand.value = benachrichtigungenErlaubt(ctx)
        onPauseOrDispose { }
    }
    val starter = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        zustand.value = benachrichtigungenErlaubt(ctx)
        val r = rueckmeldung[0]
        rueckmeldung[0] = null
        r?.invoke(ok && zustand.value)
    }
    return remember(ctx, starter) {
        object : BenachrichtigungsErlaubnis {
            override val erlaubt: Boolean get() = zustand.value

            override fun anfragen(ergebnis: (Boolean) -> Unit) {
                if (benachrichtigungenErlaubt(ctx)) {
                    zustand.value = true
                    ergebnis(true)
                } else if (Build.VERSION.SDK_INT >= 33) {
                    rueckmeldung[0] = ergebnis
                    starter.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    benachrichtigungsEinstellungenOeffnen(ctx)
                }
            }

            override fun einstellungenOeffnen() = benachrichtigungsEinstellungenOeffnen(ctx)
        }
    }
}

@Composable
actual fun ZurueckTaste(aktiv: Boolean, aktion: () -> Unit) {
    BackHandler(enabled = aktiv, onBack = aktion)
}
