package de.firstresponder.einsatzstatistik.plattform

import android.speech.RecognizerIntent
import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.OpenableColumns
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
                    // Die App nimmt selbst Texte und Dateien an – im Teilen-Menü soll sie sich nicht selbst anbieten.
                    val auswahl = Intent.createChooser(intent, t.betreff)
                        .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(ctx, EIGENE_AKTIVITAET)))
                    ctx.startActivity(auswahl)
                } catch (ex: Exception) {
                    aktuellerFehler("Teilen nicht möglich: ${ex.message ?: ex::class.simpleName}")
                }
            }
        }
    }
}

/** Die Aktivität der App, die geteilte Texte und Dateien annimmt (gleicher Name in Debug und Release). */
private const val EIGENE_AKTIVITAET = "de.firstresponder.einsatzstatistik.MainActivity"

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

// ------------------------------------------------------------------ App-Sperre

private fun Context.aktivitaet(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

private fun bildschirmsperreDa(ctx: Context): Boolean =
    runCatching { ctx.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true }.getOrDefault(false)

@Composable
actual fun rememberEntsperren(): Entsperren {
    val ctx = LocalContext.current
    val rueckmeldung = remember { arrayOfNulls<(Boolean, String?) -> Unit>(1) }
    val starter = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val f = rueckmeldung[0]
        rueckmeldung[0] = null
        f?.invoke(r.resultCode == Activity.RESULT_OK, if (r.resultCode == Activity.RESULT_OK) null else "Nicht bestätigt")
    }
    return remember(ctx, starter) {
        object : Entsperren {
            override val moeglich: Boolean get() = bildschirmsperreDa(ctx)

            override val art: String
                get() = if (ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)) {
                    "Fingerabdruck oder Displaysperre"
                } else {
                    "Displaysperre (PIN, Muster oder Passwort)"
                }

            override fun starten(ergebnis: (Boolean, String?) -> Unit) {
                if (!bildschirmsperreDa(ctx)) {
                    ergebnis(false, "Auf diesem Handy ist keine Displaysperre eingerichtet.")
                    return
                }
                try {
                    if (Build.VERSION.SDK_INT >= 29) {
                        biometrieStarten(ctx, ergebnis)
                    } else {
                        val km = ctx.getSystemService(KeyguardManager::class.java)
                        @Suppress("DEPRECATION")
                        val intent = km?.createConfirmDeviceCredentialIntent("Einsatz-App entsperren", "Bitte mit der Displaysperre bestätigen")
                        if (intent == null) {
                            ergebnis(true, null)
                        } else {
                            rueckmeldung[0] = ergebnis
                            starter.launch(intent)
                        }
                    }
                } catch (ex: Exception) {
                    ergebnis(false, ex.message ?: "Entsperren nicht möglich")
                }
            }
        }
    }
}

@androidx.annotation.RequiresApi(29)
private fun biometrieStarten(ctx: Context, ergebnis: (Boolean, String?) -> Unit) {
    val b = BiometricPrompt.Builder(ctx)
        .setTitle("Einsatz-App entsperren")
        .setSubtitle("Mit Fingerabdruck, Gesicht oder Displaysperre")
    if (Build.VERSION.SDK_INT >= 30) {
        b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
    } else {
        @Suppress("DEPRECATION")
        b.setDeviceCredentialAllowed(true)
    }
    var gemeldet = false
    fun melden(ok: Boolean, hinweis: String?) {
        if (gemeldet) return
        gemeldet = true
        ergebnis(ok, hinweis)
    }
    b.build().authenticate(
        CancellationSignal(),
        ctx.mainExecutor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = melden(true, null)

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) =
                melden(false, errString?.toString())
        },
    )
}

// ------------------------------------------------------------------ Erlaubnisse (Standort, Kalender)

private fun appEinstellungenOeffnen(ctx: Context) {
    runCatching {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private fun hat(ctx: Context, recht: String): Boolean =
    ContextCompat.checkSelfPermission(ctx, recht) == PackageManager.PERMISSION_GRANTED

/** Genauer Standort erteilt? (Nur „ungefähr“ reicht für die Kilometer nicht.) */
fun standortErlaubt(ctx: Context): Boolean = hat(ctx, Manifest.permission.ACCESS_FINE_LOCATION)

fun kalenderErlaubt(ctx: Context): Boolean =
    hat(ctx, Manifest.permission.READ_CALENDAR) && hat(ctx, Manifest.permission.WRITE_CALENDAR)

@Composable
private fun rememberErlaubnis(rechte: Array<String>, pruefen: (Context) -> Boolean): Erlaubnis {
    val ctx = LocalContext.current
    val zustand = remember { mutableStateOf(pruefen(ctx)) }
    val rueckmeldung = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    LifecycleResumeEffect(Unit) {
        zustand.value = pruefen(ctx)
        onPauseOrDispose { }
    }
    val starter = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        val ok = pruefen(ctx)
        zustand.value = ok
        val r = rueckmeldung[0]
        rueckmeldung[0] = null
        if (!ok) {
            // Hat das Handy gar nicht mehr gefragt („Nicht mehr fragen“)? Dann helfen nur die Einstellungen.
            val akt = ctx.aktivitaet()
            val fragtNochmal = akt != null && rechte.any { akt.shouldShowRequestPermissionRationale(it) }
            if (!fragtNochmal) appEinstellungenOeffnen(ctx)
        }
        r?.invoke(ok)
    }
    return remember(ctx, starter) {
        object : Erlaubnis {
            override val erteilt: Boolean get() = zustand.value

            override fun anfragen(ergebnis: (Boolean) -> Unit) {
                if (pruefen(ctx)) {
                    zustand.value = true
                    ergebnis(true)
                    return
                }
                rueckmeldung[0] = ergebnis
                starter.launch(rechte)
            }

            override fun einstellungenOeffnen() = appEinstellungenOeffnen(ctx)
        }
    }
}

@Composable
actual fun rememberStandortErlaubnis(): Erlaubnis = rememberErlaubnis(
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
    ::standortErlaubt,
)

@Composable
actual fun rememberKalenderErlaubnis(): Erlaubnis = rememberErlaubnis(
    arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR),
    ::kalenderErlaubt,
)

// ------------------------------------------------------------------ Datei für die automatische Sicherung

@Composable
actual fun rememberSicherungsDateiWaehlen(gewaehlt: (ziel: String, name: String) -> Unit): (() -> Unit)? {
    val ctx = LocalContext.current.applicationContext
    val aktuell by rememberUpdatedState(gewaehlt)
    val starter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            aktuell(uri.toString(), dateiName(ctx, uri) ?: "gewählte Datei")
        }
    }
    return remember(starter) { { starter.launch("Einsatz-App-Sicherung.json") } }
}

private fun dateiName(ctx: Context, uri: Uri): String? = runCatching {
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }
}.getOrNull()

/**
 * Öffnet den Sprach-Dialog des Handys (meist von Google). Das Mikrofon benutzt dieser Dialog – die App
 * selbst braucht und hat keine Erlaubnis dafür und bekommt nur den erkannten Text.
 */
@Composable
actual fun rememberSpracheingabe(hinweis: String, text: (String) -> Unit): (() -> Unit)? {
    val ctx = LocalContext.current
    val aktuell by rememberUpdatedState(text)
    val frage = remember(hinweis) {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, hinweis)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }
    val vorhanden = remember(frage) { runCatching { frage.resolveActivity(ctx.packageManager) != null }.getOrDefault(false) }
    if (!vorhanden) return null
    val starter = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { ergebnis ->
        if (ergebnis.resultCode == Activity.RESULT_OK) {
            ergebnis.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
                ?.takeIf { it.isNotEmpty() }?.let { aktuell(it) }
        }
    }
    return remember(starter, frage) { { runCatching { starter.launch(frage) } } }
}

@Composable
actual fun BildschirmWachHalten() {
    val ansicht = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(ansicht) {
        ansicht.keepScreenOn = true
        onDispose { ansicht.keepScreenOn = false }
    }
}
