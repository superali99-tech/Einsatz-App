@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package de.firstresponder.einsatzstatistik.plattform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okio.Path
import okio.Path.Companion.toPath
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.dataWithContentsOfURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationOpenSettingsURLString
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusDenied
import platform.UserNotifications.UNAuthorizationStatusEphemeral
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNUserNotificationCenter
import platform.darwin.NSObject

private const val MAX_DATEI = 64L * 1024 * 1024

/** Inhalt einer Datei, die der Nutzer gewählt oder mit der App geöffnet hat. */
fun urlEingabe(url: NSURL): Eingabe = Eingabe {
    withContext(Dispatchers.IO) {
        val zugriff = url.startAccessingSecurityScopedResource()
        try {
            val daten = NSData.dataWithContentsOfURL(url) ?: throw IllegalStateException("Datei konnte nicht gelesen werden")
            if (daten.length.toLong() > MAX_DATEI) throw IllegalStateException("Die Datei ist zu groß")
            daten.zuBytes()
        } finally {
            if (zugriff) url.stopAccessingSecurityScopedResource()
        }
    }
}

/** Schreibt Dateien in einen eigenen Unterordner des Temp-Ordners (für das Teilen-Menü). */
private fun dateienAblegen(ordnerName: String, dateien: List<Pair<String, ByteArray>>): List<NSURL> {
    val basis: Path = platform.Foundation.NSTemporaryDirectory().toPath() / ordnerName
    DATEISYSTEM.deleteRecursively(basis, mustExist = false)
    DATEISYSTEM.createDirectories(basis)
    return dateien.map { (name, inhalt) ->
        val ziel = basis / name.replace('/', '_')
        DATEISYSTEM.write(ziel) { write(inhalt) }
        NSURL.fileURLWithPath(ziel.toString())
    }
}

/** Zeigt das Teilen-Menü (WhatsApp, Mail, „In Dateien sichern“ …); [fertig] meldet, ob geteilt wurde. */
private fun teilenZeigen(elemente: List<Any>, fertig: (Boolean) -> Unit) {
    val vc: UIViewController = obersterController() ?: run {
        fertig(false)
        return
    }
    val menue = UIActivityViewController(activityItems = elemente, applicationActivities = null)
    menue.completionWithItemsHandler = { _, erledigt, _, _ -> fertig(erledigt) }
    // iPad: Das Menü braucht einen Ankerpunkt.
    menue.popoverPresentationController?.let { pop ->
        pop.sourceView = vc.view
        vc.view.bounds.useContents { pop.sourceRect = CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0) }
    }
    vc.presentViewController(menue, animated = true, completion = null)
}

@Composable
actual fun rememberSpeichernUnter(mimeTyp: String, gewaehlt: (Ausgabe) -> Unit): (dateiname: String) -> Unit {
    return remember(mimeTyp) {
        { dateiname: String ->
            gewaehlt(
                Ausgabe { inhalt ->
                    val urls = withContext(Dispatchers.IO) { dateienAblegen("export", listOf(dateiname to inhalt)) }
                    val ergebnis = CompletableDeferred<Boolean>()
                    withContext(Dispatchers.Main) { teilenZeigen(urls) { ergebnis.complete(it) } }
                    ergebnis.await()
                },
            )
        }
    }
}

private class DateiAuswahl(val gewaehlt: (NSURL) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        (didPickDocumentsAtURLs.firstOrNull() as? NSURL)?.let(gewaehlt)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = Unit
}

@Composable
actual fun rememberDateiOeffnen(gewaehlt: (Eingabe) -> Unit): () -> Unit {
    // Der Dialog hält seinen Delegate nur schwach: hier festhalten.
    val auswahl = remember { DateiAuswahl { url -> gewaehlt(urlEingabe(url)) } }
    return remember {
        {
            val vc = obersterController()
            if (vc != null) {
                val dialog = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeItem), asCopy = true)
                dialog.delegate = auswahl
                dialog.allowsMultipleSelection = false
                vc.presentViewController(dialog, animated = true, completion = null)
            }
        }
    }
}

@Composable
actual fun rememberTeilen(fehler: (String) -> Unit): (Teilen) -> Unit {
    val scope = rememberCoroutineScope()
    return remember {
        { t: Teilen ->
            scope.launch {
                try {
                    val urls = withContext(Dispatchers.IO) { dateienAblegen("teilen", t.dateien.map { it.name to it.inhalt }) }
                    teilenZeigen(listOf<Any>(t.text) + urls) { }
                } catch (e: Exception) {
                    fehler("Teilen nicht möglich: ${e.message ?: "unbekannter Fehler"}")
                }
            }
        }
    }
}

/** Zuletzt bekannter Stand (damit beim Öffnen kein Hinweis aufblitzt). */
private var zuletztErlaubt = true

private fun erlaubnisAbfragen(ergebnis: (Boolean?) -> Unit) {
    UNUserNotificationCenter.currentNotificationCenter().getNotificationSettingsWithCompletionHandler { s ->
        val status = s?.authorizationStatus
        val erlaubt: Boolean? = when (status) {
            UNAuthorizationStatusAuthorized, UNAuthorizationStatusProvisional, UNAuthorizationStatusEphemeral -> true
            UNAuthorizationStatusDenied -> false
            else -> null // noch nicht gefragt
        }
        aufHauptthread { ergebnis(erlaubt) }
    }
}

fun benachrichtigungsEinstellungenOeffnen() {
    val url = NSURL.URLWithString(UIApplicationOpenSettingsURLString) ?: return
    UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>(), completionHandler = null)
}

@Composable
actual fun rememberBenachrichtigungsErlaubnis(): BenachrichtigungsErlaubnis {
    val zustand = remember { mutableStateOf(zuletztErlaubt) }
    LifecycleResumeEffect(Unit) {
        erlaubnisAbfragen { e ->
            // "Noch nicht gefragt" zählt als erlaubt: gefragt wird beim ersten laufenden Einsatz.
            zuletztErlaubt = e != false
            zustand.value = zuletztErlaubt
        }
        onPauseOrDispose { }
    }
    return remember {
        object : BenachrichtigungsErlaubnis {
            override val erlaubt: Boolean get() = zustand.value

            override fun anfragen(ergebnis: (Boolean) -> Unit) {
                erlaubnisAbfragen { e ->
                    when (e) {
                        true -> {
                            zustand.value = true
                            ergebnis(true)
                        }
                        false -> {
                            // Einmal abgelehnt: iOS fragt nicht erneut, nur die Einstellungen helfen.
                            benachrichtigungsEinstellungenOeffnen()
                            ergebnis(false)
                        }
                        null -> UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
                            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge,
                        ) { ja, _ ->
                            aufHauptthread {
                                zuletztErlaubt = ja
                                zustand.value = ja
                                ergebnis(ja)
                            }
                        }
                    }
                }
            }

            override fun einstellungenOeffnen() = benachrichtigungsEinstellungenOeffnen()
        }
    }
}

/** Das iPhone hat keine Zurück-Taste; jede Seite hat ihren eigenen Zurück-Pfeil. */
@Composable
actual fun ZurueckTaste(aktiv: Boolean, aktion: () -> Unit) = Unit

/** Auf dem iPhone wird mit dem Mikrofon der Tastatur diktiert. */
@Composable
actual fun rememberSpracheingabe(hinweis: String, text: (String) -> Unit): (() -> Unit)? = null

@Composable
actual fun BildschirmWachHalten() {
    androidx.compose.runtime.DisposableEffect(Unit) {
        UIApplication.sharedApplication.idleTimerDisabled = true
        onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
    }
}
