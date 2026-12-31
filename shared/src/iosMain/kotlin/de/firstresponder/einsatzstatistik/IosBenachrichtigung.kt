package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
import de.firstresponder.einsatzstatistik.logik.EinsatzMeldung
import de.firstresponder.einsatzstatistik.logik.aktionAnwenden
import de.firstresponder.einsatzstatistik.logik.einsatzMeldung
import de.firstresponder.einsatzstatistik.logik.jetztZeit
import de.firstresponder.einsatzstatistik.plattform.Schalter
import de.firstresponder.einsatzstatistik.plattform.Sperre
import de.firstresponder.einsatzstatistik.plattform.aufHauptthread
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationAction
import platform.UserNotifications.UNNotificationActionOptionForeground
import platform.UserNotifications.UNNotificationActionOptionNone
import platform.UserNotifications.UNNotificationCategory
import platform.UserNotifications.UNNotificationCategoryOptionNone
import platform.UserNotifications.UNNotificationDefaultActionIdentifier
import platform.UserNotifications.UNNotificationInterruptionLevel
import platform.UserNotifications.UNNotificationPresentationOptionList
import platform.UserNotifications.UNNotificationPresentationOptions
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject

/**
 * Einsatz-Benachrichtigung auf dem iPhone: Datum, Alarmzeit, Fahrzeug und Knöpfe für
 * Status 3, Status 4 und Einsatzende. (Eine mitlaufende Uhr wie auf Android gibt es hier nicht.)
 */
object IosBenachrichtigung {
    private const val KENNUNG = "laufender-einsatz"

    /** Erinnerungen an fehlende Angaben: Kennung „erinnerung-<Einsatz-ID>“. */
    const val ERINNERUNG = "erinnerung-"
    const val ERINNERUNG_EINSATZ = "einsatz"
    const val FRIST = "frist-"
    private val sperre = Sperre()
    private var zuletzt: EinsatzMeldung? = null

    /** Je Kombination verbleibender Knöpfe eine Kategorie (iOS legt die Knöpfe pro Kategorie fest). */
    private val KOMBINATIONEN = listOf(
        listOf(EinsatzAktion.STATUS3, EinsatzAktion.STATUS4, EinsatzAktion.ENDE),
        listOf(EinsatzAktion.STATUS3, EinsatzAktion.ENDE),
        listOf(EinsatzAktion.STATUS4, EinsatzAktion.ENDE),
        listOf(EinsatzAktion.ENDE),
        emptyList(),
    )

    private fun kategorie(aktionen: List<EinsatzAktion>): String =
        "einsatz-" + aktionen.joinToString("-") { it.schluessel }.ifEmpty { "ohne" }

    /**
     * Beim Start (und nach Änderung der Einstellungen): Knöpfe anmelden und auf Antippen reagieren.
     * Mit „GPS: Kilometer & Ort“ öffnet „Status 3“ die App – nur dann darf iOS die Messung starten.
     */
    fun einrichten() {
        val zentrale = UNUserNotificationCenter.currentNotificationCenter()
        zentrale.delegate = empfaenger
        val gps = IosApp.plattform.einstellungen.wahr(Schalter.GPS, false)
        val kategorien = KOMBINATIONEN.map { aktionen ->
            UNNotificationCategory.categoryWithIdentifier(
                kategorie(aktionen),
                actions = aktionen.map {
                    val option = if (gps && it == EinsatzAktion.STATUS3) UNNotificationActionOptionForeground else UNNotificationActionOptionNone
                    UNNotificationAction.actionWithIdentifier(it.schluessel, title = it.titel, options = option)
                },
                intentIdentifiers = emptyList<String>(),
                options = UNNotificationCategoryOptionNone,
            )
        }
        zentrale.setNotificationCategories(kategorien.toSet())
    }

    fun aktualisieren(entwurf: Entwurf?, erzwingen: Boolean) = sperre.mit {
        val zentrale = UNUserNotificationCenter.currentNotificationCenter()
        val m = einsatzMeldung(entwurf)
        if (m == null) {
            if (zuletzt != null || erzwingen) {
                zentrale.removeDeliveredNotificationsWithIdentifiers(listOf(KENNUNG))
                zentrale.removePendingNotificationRequestsWithIdentifiers(listOf(KENNUNG))
            }
            zuletzt = null
            return@mit
        }
        if (!erzwingen && m == zuletzt) return@mit
        zuletzt = m
        val inhalt = UNMutableNotificationContent()
        inhalt.setTitle(m.titel)
        inhalt.setBody(m.zeilen.joinToString("\n"))
        inhalt.setCategoryIdentifier(kategorie(m.aktionen))
        inhalt.setThreadIdentifier("einsatz")
        // Leise: kein Ton und kein Aufleuchten bei jeder Änderung.
        inhalt.setInterruptionLevel(UNNotificationInterruptionLevel.UNNotificationInterruptionLevelPassive)
        val anfrage = UNNotificationRequest.requestWithIdentifier(KENNUNG, content = inhalt, trigger = null)
        zentrale.addNotificationRequest(anfrage, withCompletionHandler = null)
    }

    /** Knopf in der Benachrichtigung: Uhrzeit setzen, ohne die App zu öffnen. */
    private fun aktionAusfuehren(aktion: EinsatzAktion, fertig: () -> Unit) {
        val ablage = Entwuerfe.ablage(IosApp.plattform)
        val vorher = ablage.laden()
        ablage.aendern { aktionAnwenden(it, aktion, jetztZeit()) }
        if (ablage.zustand == vorher) aktualisieren(vorher, erzwingen = true)
        ablage.nachDemSchreiben { aufHauptthread(fertig) }
    }

    /** Fester Verweis: Die Mitteilungszentrale hält ihren Delegate nur schwach. */
    private val empfaenger = Empfaenger()

    private class Empfaenger : NSObject(), UNUserNotificationCenterDelegateProtocol {
        override fun userNotificationCenter(
            center: UNUserNotificationCenter,
            willPresentNotification: UNNotification,
            withCompletionHandler: (UNNotificationPresentationOptions) -> Unit,
        ) {
            // App ist offen: nur in die Mitteilungsliste, kein Banner über der App.
            withCompletionHandler(UNNotificationPresentationOptionList)
        }

        override fun userNotificationCenter(
            center: UNUserNotificationCenter,
            didReceiveNotificationResponse: UNNotificationResponse,
            withCompletionHandler: () -> Unit,
        ) {
            val kennung = didReceiveNotificationResponse.actionIdentifier
            val aktion = EinsatzAktion.aus(kennung)
            val anfrage = didReceiveNotificationResponse.notification.request.identifier
            when {
                anfrage.startsWith(ERINNERUNG) -> {
                    // Erinnerung an fehlende Angaben: den Einsatz zum Bearbeiten öffnen.
                    if (kennung == UNNotificationDefaultActionIdentifier) {
                        IosApp.vm.schnellaktion(SCHNELL_BEARBEITEN + anfrage.removePrefix(ERINNERUNG))
                    }
                    withCompletionHandler()
                }
                anfrage.startsWith(FRIST) -> {
                    if (kennung == UNNotificationDefaultActionIdentifier) IosApp.vm.schnellaktion(SCHNELL_FRISTEN)
                    withCompletionHandler()
                }
                aktion != null -> aktionAusfuehren(aktion, withCompletionHandler)
                kennung == UNNotificationDefaultActionIdentifier -> {
                    // Antippen öffnet das Einsatz-Formular.
                    IosApp.vm.editorOeffnen()
                    withCompletionHandler()
                }
                else -> withCompletionHandler()
            }
        }
    }
}
