@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.logik.FristErinnerung
import de.firstresponder.einsatzstatistik.logik.monatNummer
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.Foundation.NSDateComponents
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.plattform.DATEISYSTEM
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.IosEinstellungen
import de.firstresponder.einsatzstatistik.plattform.KALENDER_SPEICHER
import de.firstresponder.einsatzstatistik.plattform.KalenderInfo
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.plattform.STANDORT
import de.firstresponder.einsatzstatistik.plattform.Schalter
import de.firstresponder.einsatzstatistik.plattform.aufHauptthread
import de.firstresponder.einsatzstatistik.plattform.kalenderErlaubt
import de.firstresponder.einsatzstatistik.plattform.setzen
import de.firstresponder.einsatzstatistik.plattform.zuBytes
import de.firstresponder.einsatzstatistik.plattform.zuNSData
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okio.Path
import okio.Path.Companion.toPath
import platform.EventKit.EKCalendar
import platform.EventKit.EKEntityType
import platform.EventKit.EKEvent
import platform.EventKit.EKSpan
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSError
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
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

    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) {
        IosBenachrichtigung.aktualisieren(entwurf, erzwingen)
        val gps = einstellungen.wahr(Schalter.GPS, false)
        aufHauptthread { STANDORT.abgleichen(entwurf, gps) }
    }

    override fun einstellungenGeaendert() {
        aufHauptthread { IosBenachrichtigung.einrichten() }
    }

    // ------------------------------------------------------------------ GPS

    override val gpsMoeglich: Boolean = true

    // ------------------------------------------------------------------ Automatische Sicherung

    private val dokumente: Path =
        ((NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).firstOrNull() as? String)
            ?: NSTemporaryDirectory()).toPath()

    override val sicherungStandardOrt: String = "Dateien-App › Auf meinem iPhone › Einsatz-App › Sicherung"

    override suspend fun sicherungSchreiben(inhalt: ByteArray, name: String, monatsName: String) = withContext(Dispatchers.IO) {
        val ordner = dokumente / "Sicherung"
        DATEISYSTEM.createDirectories(ordner)
        for (n in listOf(name, monatsName)) {
            val ziel = ordner / n
            val temp = ordner / "$n.neu"
            DATEISYSTEM.write(temp) { write(inhalt) }
            DATEISYSTEM.atomicMove(temp, ziel)
        }
    }

    // ------------------------------------------------------------------ Kalender

    override val kalenderMoeglich: Boolean = true

    override suspend fun kalenderListe(): List<KalenderInfo> = withContext(Dispatchers.Main) {
        if (!kalenderErlaubt()) return@withContext emptyList()
        KALENDER_SPEICHER.calendarsForEntityType(EKEntityType.EKEntityTypeEvent)
            .mapNotNull { it as? EKCalendar }
            .filter { it.allowsContentModifications }
            .map { KalenderInfo(it.calendarIdentifier, it.title, it.source?.title.orEmpty()) }
    }

    override suspend fun kalenderEintragen(
        kalenderId: String,
        bisherige: String?,
        titel: String,
        ort: String,
        beschreibung: String,
        beginnMillis: Long,
        endeMillis: Long,
    ): String? = withContext(Dispatchers.Main) {
        if (!kalenderErlaubt()) return@withContext null
        val speicher = KALENDER_SPEICHER
        val kalender = speicher.calendarWithIdentifier(kalenderId) ?: throw IllegalStateException("Der gewählte Kalender fehlt")
        val termin = bisherige?.let { speicher.eventWithIdentifier(it) } ?: EKEvent.eventWithEventStore(speicher)
        termin.setTitle(titel)
        termin.setLocation(ort.ifBlank { null })
        termin.setNotes(beschreibung)
        termin.setStartDate(NSDate.dateWithTimeIntervalSince1970(beginnMillis / 1000.0))
        termin.setEndDate(NSDate.dateWithTimeIntervalSince1970(endeMillis / 1000.0))
        termin.setCalendar(kalender)
        memScoped {
            val fehler = alloc<ObjCObjectVar<NSError?>>()
            if (!speicher.saveEvent(termin, EKSpan.EKSpanThisEvent, true, fehler.ptr)) {
                throw IllegalStateException(fehler.value?.localizedDescription ?: "Eintragen fehlgeschlagen")
            }
        }
        termin.eventIdentifier
    }

    override suspend fun kalenderEntfernen(eintrag: String) = withContext(Dispatchers.Main) {
        if (!kalenderErlaubt()) return@withContext
        val speicher = KALENDER_SPEICHER
        val termin = speicher.eventWithIdentifier(eintrag) ?: return@withContext
        memScoped {
            val fehler = alloc<ObjCObjectVar<NSError?>>()
            speicher.removeEvent(termin, EKSpan.EKSpanThisEvent, true, fehler.ptr)
        }
        Unit
    }

    // ------------------------------------------------------------------ Erinnerung bei Lücken

    override fun erinnerungPlanen(einsatzId: String, titel: String, text: String, nachMinuten: Int) {
        val inhalt = UNMutableNotificationContent()
        inhalt.setTitle(titel)
        inhalt.setBody(text)
        inhalt.setSound(UNNotificationSound.defaultSound)
        inhalt.setUserInfo(mapOf<Any?, Any>(IosBenachrichtigung.ERINNERUNG_EINSATZ to einsatzId))
        val ausloeser = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(nachMinuten.coerceAtLeast(1) * 60.0, repeats = false)
        val anfrage = UNNotificationRequest.requestWithIdentifier(
            IosBenachrichtigung.ERINNERUNG + einsatzId,
            content = inhalt,
            trigger = ausloeser,
        )
        UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(anfrage, withCompletionHandler = null)
    }

    override fun erinnerungEntfernen(einsatzId: String) {
        val z = UNUserNotificationCenter.currentNotificationCenter()
        val k = listOf(IosBenachrichtigung.ERINNERUNG + einsatzId)
        z.removePendingNotificationRequestsWithIdentifiers(k)
        z.removeDeliveredNotificationsWithIdentifiers(k)
    }

    override fun fristenPlanen(erinnerungen: List<FristErinnerung>) {
        val zentrale = UNUserNotificationCenter.currentNotificationCenter()
        zentrale.getPendingNotificationRequestsWithCompletionHandler { alle ->
            val alte = alle.orEmpty().mapNotNull { (it as? UNNotificationRequest)?.identifier }.filter { it.startsWith(IosBenachrichtigung.FRIST) }
            if (alte.isNotEmpty()) zentrale.removePendingNotificationRequestsWithIdentifiers(alte)
            erinnerungen.forEach { f ->
                val inhalt = UNMutableNotificationContent()
                inhalt.setTitle(f.titel)
                inhalt.setBody(f.text)
                inhalt.setSound(UNNotificationSound.defaultSound)
                val wann = NSDateComponents()
                wann.setYear(f.am.year.toLong())
                wann.setMonth(f.am.date.monatNummer.toLong())
                wann.setDay(f.am.day.toLong())
                wann.setHour(f.am.hour.toLong())
                wann.setMinute(f.am.minute.toLong())
                val ausloeser = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(wann, repeats = false)
                val anfrage = UNNotificationRequest.requestWithIdentifier(IosBenachrichtigung.FRIST + f.id, content = inhalt, trigger = ausloeser)
                zentrale.addNotificationRequest(anfrage, withCompletionHandler = null)
            }
        }
    }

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

    override suspend fun http(methode: String, url: String, kopfzeilen: Map<String, String>, inhalt: String?): HttpAntwort =
        suspendCancellableCoroutine { k ->
            val adresse = NSURL.URLWithString(url)
            if (adresse == null) {
                k.resumeWithException(IllegalArgumentException("Ungültige Adresse"))
                return@suspendCancellableCoroutine
            }
            val anfrage = NSMutableURLRequest.requestWithURL(adresse)
            anfrage.setHTTPMethod(methode)
            anfrage.setTimeoutInterval(30.0)
            kopfzeilen.forEach { (name, wert) -> anfrage.setValue(wert, forHTTPHeaderField = name) }
            if (inhalt != null) anfrage.setHTTPBody(inhalt.encodeToByteArray().zuNSData())
            val aufgabe = NSURLSession.sharedSession.dataTaskWithRequest(anfrage) { daten, antwort, fehler ->
                if (fehler != null) {
                    k.resumeWithException(IllegalStateException(fehler.localizedDescription))
                } else {
                    val status = (antwort as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
                    k.resume(HttpAntwort(status, daten?.zuBytes()?.decodeToString().orEmpty()))
                }
            }
            k.invokeOnCancellation { aufgabe.cancel() }
            aufgabe.resume()
        }

    private companion object {
        const val P_VERSION = "installierte_version"
    }
}
