package de.firstresponder.einsatzstatistik.benachrichtigung

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import de.firstresponder.einsatzstatistik.AndroidPlattform
import de.firstresponder.einsatzstatistik.Entwuerfe
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
import de.firstresponder.einsatzstatistik.logik.aktionAnwenden
import de.firstresponder.einsatzstatistik.logik.jetztZeit

/**
 * Knöpfe der Einsatz-Benachrichtigung (Status 3, Status 4, Einsatzende): setzt die Uhrzeit
 * im laufenden Einsatz, ohne die App zu öffnen. Läuft die App, sieht sie die Änderung sofort.
 */
class EinsatzAktionEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val aktion = EinsatzAktion.aus(intent.getStringExtra(EinsatzBenachrichtigung.EXTRA_AKTION)) ?: return
        val ablage = Entwuerfe.ablage(AndroidPlattform(context))
        val ausstehend = goAsync()
        try {
            val vorher = ablage.laden()
            ablage.aendern { aktionAnwenden(it, aktion, jetztZeit()) }
            if (ablage.zustand == vorher) {
                // Nichts geändert (z. B. Einsatz schon gespeichert): Anzeige trotzdem auffrischen.
                EinsatzBenachrichtigung.aktualisieren(context.applicationContext, vorher, erzwingen = true)
            }
        } finally {
            ablage.nachDemSchreiben { ausstehend.finish() }
        }
    }
}
