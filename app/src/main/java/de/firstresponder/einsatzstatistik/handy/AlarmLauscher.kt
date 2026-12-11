package de.firstresponder.einsatzstatistik.handy

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import de.firstresponder.einsatzstatistik.AndroidPlattform
import de.firstresponder.einsatzstatistik.Schnellstart
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.plattform.AlarmApp
import de.firstresponder.einsatzstatistik.plattform.Schalter
import de.firstresponder.einsatzstatistik.plattform.setzen
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * „Alarm-App koppeln“: Liest – nur mit ausdrücklicher Erlaubnis („Benachrichtigungszugriff“) – die
 * Benachrichtigungen der gewählten Alarm-App (z. B. DIVERA 24/7, Alamos). Kommt ein Alarm, startet
 * ein laufender Einsatz mit Alarmzeit; Alarmierung, Stichwort und Einsatznummer werden übernommen,
 * wenn sie in den eigenen Listen stehen. Der Alarmtext selbst wird nicht gespeichert.
 *
 * Für die Auswahl merkt sich die App nur, welche Apps zuletzt Benachrichtigungen geschickt haben
 * (Name und Zeitpunkt), nie deren Inhalt. Ist die Kopplung ausgeschaltet, schaut sie gar nicht hin –
 * auch wenn der Zugriff noch erlaubt ist.
 */
class AlarmLauscher : NotificationListenerService() {

    override fun onListenerConnected() {
        runCatching { activeNotifications?.forEach { merken(it) } }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return
        merken(sbn)
        pruefen(sbn)
    }

    /** Merkt sich die App als mögliche Alarm-App (höchstens einmal pro Stunde je App). */
    private fun merken(sbn: StatusBarNotification) {
        val paket = sbn.packageName ?: return
        if (paket == packageName) return
        if (!AndroidPlattform(this).einstellungen.wahr(Schalter.ALARM, false)) return
        val jetzt = System.currentTimeMillis()
        val vorher = zuletztGemerkt[paket]
        if (vorher != null && jetzt - vorher < 60 * 60 * 1000L) return
        zuletztGemerkt[paket] = jetzt
        val name = appName(this, paket, sbn.notification)
        arbeiter.execute {
            synchronized(SPERRE) {
                val prefs = AndroidPlattform(this).einstellungen
                val liste = kandidatenLesen(prefs.text(Schalter.ALARM_KANDIDATEN, ""))
                    .filterNot { it.paket == paket }
                val neu = (listOf(AlarmApp(paket, name, jetzt)) + liste).take(MAX_KANDIDATEN)
                prefs.setzen(Schalter.ALARM_KANDIDATEN to kandidatenText(neu))
            }
        }
    }

    private fun pruefen(sbn: StatusBarNotification) {
        val plattform = AndroidPlattform(this)
        val prefs = plattform.einstellungen
        if (!prefs.wahr(Schalter.ALARM, false)) return
        val apps = prefs.text(Schalter.ALARM_APPS, "").split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (sbn.packageName !in apps) return
        val n = sbn.notification ?: return
        // Zusammenfassungen und dauerhafte Anzeigen („Alarm-App ist aktiv“) sind keine Alarme.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE) != 0) return
        val text = alarmText(n)
        if (text.isBlank()) return
        val kennung = sbn.key + "|" + n.`when`
        arbeiter.execute {
            synchronized(SPERRE) {
                val jetzt = System.currentTimeMillis()
                val zuletzt = prefs.text(Schalter.ALARM_ZULETZT, "")
                val zeit = zuletzt.substringBefore('|').toLongOrNull() ?: 0L
                // Dieselbe Meldung (nur aktualisiert) oder ein zweiter Ton desselben Alarms: nicht doppelt.
                if (zuletzt.substringAfter('|', "") == kennung) return@execute
                if (jetzt - zeit in 0 until SPERRFRIST_MS) return@execute
                val woerter = prefs.text(Schalter.ALARM_WOERTER, "")
                    .split(',', ';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
                if (woerter.isNotEmpty() && woerter.none { text.contains(it, ignoreCase = true) }) return@execute
                val daten = runCatching { Speicher(plattform.datenOrdner).laden() }.getOrNull() ?: return@execute
                val erkannt = Schnellstart.alarmAuswerten(daten, text)
                if (Schnellstart.starten(plattform, erkannt, daten = daten)) {
                    prefs.setzen(Schalter.ALARM_ZULETZT to "$jetzt|$kennung")
                }
            }
        }
    }

    companion object {
        private val SPERRE = Any()
        private val arbeiter = Executors.newSingleThreadExecutor()
        private val zuletztGemerkt = java.util.concurrent.ConcurrentHashMap<String, Long>()
        private const val MAX_KANDIDATEN = 25

        /** Nach einem Alarm werden weitere Meldungen so lange nicht als neuer Einsatz gewertet. */
        private const val SPERRFRIST_MS = 20 * 60 * 1000L

        fun zugriffErlaubt(ctx: Context): Boolean =
            runCatching { NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName) }.getOrDefault(false)

        fun einstellungenOeffnen(ctx: Context) {
            val detail = if (Build.VERSION.SDK_INT >= 30) {
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        ComponentName(ctx, AlarmLauscher::class.java).flattenToString(),
                    )
            } else {
                null
            }
            val allgemein = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
            for (i in listOfNotNull(detail, allgemein)) {
                val ok = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
                if (ok) return
            }
        }

        fun kandidaten(ctx: Context): List<AlarmApp> =
            kandidatenLesen(AndroidPlattform(ctx).einstellungen.text(Schalter.ALARM_KANDIDATEN, ""))

        private fun kandidatenLesen(text: String): List<AlarmApp> = try {
            if (text.isBlank()) {
                emptyList()
            } else {
                val a = JSONArray(text)
                (0 until a.length()).mapNotNull { i ->
                    val o = a.optJSONObject(i) ?: return@mapNotNull null
                    AlarmApp(paket = o.optString("p"), name = o.optString("n"), zuletzt = o.optLong("z"))
                }.filter { it.paket.isNotEmpty() }
            }
        } catch (_: Exception) {
            emptyList()
        }

        private fun kandidatenText(liste: List<AlarmApp>): String {
            val a = JSONArray()
            liste.forEach { k -> a.put(JSONObject().put("p", k.paket).put("n", k.name).put("z", k.zuletzt)) }
            return a.toString()
        }

        private fun appName(ctx: Context, paket: String, n: Notification?): String {
            val pm = ctx.packageManager
            val info: ApplicationInfo? = n?.extras?.let {
                @Suppress("DEPRECATION")
                it.get("android.appInfo") as? ApplicationInfo
            } ?: runCatching { pm.getApplicationInfo(paket, 0) }.getOrNull()
            return info?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }?.ifBlank { null } ?: paket
        }

        /** Alles Lesbare der Benachrichtigung: Titel, Text, ausgeklappter Text, Zeilen. */
        private fun alarmText(n: Notification): String {
            val x = n.extras ?: return ""
            val teile = mutableListOf<String>()
            listOf(
                Notification.EXTRA_TITLE,
                Notification.EXTRA_TITLE_BIG,
                Notification.EXTRA_TEXT,
                Notification.EXTRA_BIG_TEXT,
                Notification.EXTRA_SUB_TEXT,
                Notification.EXTRA_INFO_TEXT,
                Notification.EXTRA_SUMMARY_TEXT,
            ).forEach { k -> x.getCharSequence(k)?.toString()?.takeIf { it.isNotBlank() }?.let { teile += it } }
            x.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { z -> z?.toString()?.let { teile += it } }
            n.tickerText?.toString()?.takeIf { it.isNotBlank() }?.let { teile += it }
            return teile.distinct().joinToString("\n")
        }
    }
}

