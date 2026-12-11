package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.logik.AlarmErkennung
import de.firstresponder.einsatzstatistik.logik.alarmErkennen
import de.firstresponder.einsatzstatistik.logik.einsatzJetzt
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.plattform.Schalter
import kotlinx.datetime.LocalDateTime

/**
 * „Einsatz starten“, ohne dass die App offen sein muss (Widget, Alarm-App). Die gespeicherten Daten
 * werden nur gelesen (Einsatznummer, Fahrzeug, Besatzung) – geändert wird allein der Entwurf, den
 * auch die Benachrichtigung benutzt. So geht nichts verloren, falls die App gerade offen ist.
 */
object Schnellstart {
    /** Startet einen laufenden Einsatz, wenn gerade keiner erfasst wird. True, wenn gestartet. */
    fun starten(
        plattform: Plattform,
        erkannt: AlarmErkennung? = null,
        jetzt: LocalDateTime = jetztLokal(),
        daten: AppDaten? = null,
    ): Boolean {
        val ablage = Entwuerfe.ablage(plattform)
        if (ablage.laden() != null) return false
        val d = daten ?: Speicher(plattform.datenOrdner).laden()
        val merken = plattform.einstellungen.wahr(Schalter.BESATZUNG_MERKEN, true)
        val e = einsatzJetzt(d, merken, jetzt, erkannt)
        return ablage.setzenWennLeer(Entwurf(e, neu = true, laufend = true))
    }

    /** Liest Alarmierung, Stichwort und Einsatznummer aus dem Text einer Alarm-Benachrichtigung. */
    fun alarmAuswerten(daten: AppDaten, text: String): AlarmErkennung =
        alarmErkennen(text, daten.liste(ListenTyp.ALARMIERUNG), daten.stichworte.map { it.stichwort })
}
