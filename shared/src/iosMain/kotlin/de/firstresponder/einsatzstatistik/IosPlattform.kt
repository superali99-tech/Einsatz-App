package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.plattform.DATEISYSTEM
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.IosEinstellungen
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.plattform.setzen
import de.firstresponder.einsatzstatistik.plattform.zuBytes
import kotlinx.coroutines.suspendCancellableCoroutine
import okio.Path
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.setValue
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Was die gemeinsame App auf dem iPhone braucht: Ordner, Einstellungen, Version, Benachrichtigung. */
class IosPlattform : Plattform {
    override val datenOrdner: Path =
        ((NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).firstOrNull() as? String)
            ?: NSTemporaryDirectory()).toPath() / "Einsatz-App"
    override val tempOrdner: Path = NSTemporaryDirectory().toPath()
    override val einstellungen: Einstellungen = IosEinstellungen()
    override val system: String = "ios"
    override val versionName: String =
        NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "1.0"
    override val versionNummer: Int =
        (NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleVersion") as? String)?.toIntOrNull() ?: 1
    override val updateRepo: String = "superali99-tech/Einsatz-App"

    /** Auf dem iPhone öffnet "Update" die Download-Seite (die App wird über den Computer installiert). */
    override val updateDatei: String? = null

    override val istUpdate: Boolean

    init {
        DATEISYSTEM.createDirectories(datenOrdner)
        val vorher = einstellungen.text(P_VERSION, "")
        istUpdate = vorher.isNotEmpty() && vorher != versionName
        if (vorher != versionName) einstellungen.setzen(P_VERSION to versionName)
    }

    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) =
        IosBenachrichtigung.aktualisieren(entwurf, erzwingen)

    override suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort =
        suspendCancellableCoroutine { k ->
            val adresse = NSURL.URLWithString(url)
            if (adresse == null) {
                k.resumeWithException(IllegalArgumentException("Ungültige Adresse"))
                return@suspendCancellableCoroutine
            }
            val anfrage = NSMutableURLRequest.requestWithURL(adresse)
            anfrage.setTimeoutInterval(10.0)
            kopfzeilen.forEach { (name, wert) -> anfrage.setValue(wert, forHTTPHeaderField = name) }
            val aufgabe = NSURLSession.sharedSession.dataTaskWithRequest(anfrage) { daten, antwort, fehler ->
                if (fehler != null) {
                    k.resumeWithException(IllegalStateException(fehler.localizedDescription))
                } else {
                    val status = (antwort as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
                    val text = if (status in 200..299) daten?.zuBytes()?.decodeToString().orEmpty() else ""
                    k.resume(HttpAntwort(status, text))
                }
            }
            k.invokeOnCancellation { aufgabe.cancel() }
            aufgabe.resume()
        }

    private companion object {
        const val P_VERSION = "installierte_version"
    }
}
