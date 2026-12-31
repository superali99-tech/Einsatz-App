package de.firstresponder.einsatzstatistik.handy

import de.firstresponder.einsatzstatistik.data.Nachweis
import de.firstresponder.einsatzstatistik.logik.fristText
import de.firstresponder.einsatzstatistik.logik.heute
import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.firstresponder.einsatzstatistik.AndroidPlattform
import de.firstresponder.einsatzstatistik.MainActivity
import de.firstresponder.einsatzstatistik.R
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.logik.FristErinnerung
import de.firstresponder.einsatzstatistik.logik.alsMillis
import de.firstresponder.einsatzstatistik.logik.fristErinnerungen
import de.firstresponder.einsatzstatistik.logik.ortszeit
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.plattform.Schalter
import kotlin.concurrent.thread

/**
 * Erinnerung an ablaufende Nachweise („Fortbildungen & Fristen“). Geplant ist immer nur der nächste
 * Zeitpunkt; danach (und nach einem Neustart des Handys) wird aus den gespeicherten Daten neu geplant.
 * War das Handy zu dieser Zeit aus, kommt die Erinnerung beim nächsten Einschalten.
 */
object Fristen {
    const val EXTRA_FRISTEN = "de.firstresponder.einsatzstatistik.FRISTEN"
    private const val KANAL = "fristen"
    private const val TAG = "frist"

    /** So lange zurück wird Verpasstes nachgeholt. */
    private const val NACHHOLEN_MS = 7 * 24 * 60 * 60_000L

    fun planen(ctx: Context, erinnerungen: List<FristErinnerung>) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val ausloeser = PendingIntent.getBroadcast(
            ctx,
            0,
            Intent(ctx, FristenEmpfaenger::class.java).setAction("de.firstresponder.einsatzstatistik.FRISTEN"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        runCatching { am.cancel(ausloeser) }
        val naechste = erinnerungen.minOfOrNull { it.am } ?: return
        val wann = naechste.alsMillis()
        runCatching { am.set(AlarmManager.RTC_WAKEUP, wann, ausloeser) }
    }

    /** Zeigt fällige Erinnerungen und plant die nächste. */
    internal fun pruefen(ctx: Context) {
        val plattform = AndroidPlattform(ctx)
        val nachweise = runCatching { Speicher(plattform.datenOrdner).laden() }.getOrNull()?.nachweise ?: return
        val jetzt = jetztLokal()
        val jetztMs = jetztMillis()
        val bis = plattform.einstellungen.zahl(Schalter.FRISTEN_BIS, 0L).coerceIn(jetztMs - NACHHOLEN_MS, jetztMs)
        nachweise.forEach { n ->
            // Was schon vor dem Eintragen fällig gewesen wäre, wird nicht nachgeholt.
            val seit = ortszeit(maxOf(bis, n.geaendert.coerceAtMost(jetztMs)))
            if (fristErinnerungen(listOf(n), seit).any { it.am <= jetzt }) zeigen(ctx, n)
        }
        plattform.einstellungen.setzen(mapOf(Schalter.FRISTEN_BIS to jetztMs))
        planen(ctx, fristErinnerungen(nachweise, jetzt))
    }

    private fun zeigen(ctx: Context, nachweis: Nachweis) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = NotificationManagerCompat.from(ctx)
        nm.createNotificationChannel(
            NotificationChannelCompat.Builder(KANAL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Fortbildungen & Fristen")
                .setDescription("Erinnerung, bevor ein Nachweis abläuft")
                .build(),
        )
        val oeffnen = PendingIntent.getActivity(
            ctx,
            3,
            Intent(ctx, MainActivity::class.java)
                .setAction("de.firstresponder.einsatzstatistik.FRISTEN_OEFFNEN")
                .putExtra(EXTRA_FRISTEN, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Der Text gilt für heute – auch wenn die Erinnerung später kommt als geplant.
        val text = fristText(nachweis, heute()) + ". Tippen, um deine Fristen zu sehen."
        val n = NotificationCompat.Builder(ctx, KANAL)
            .setSmallIcon(R.drawable.ic_stat_einsatz)
            .setColor(ContextCompat.getColor(ctx, R.color.benachrichtigung))
            .setContentTitle(nachweis.titel)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(oeffnen)
            .setAutoCancel(true)
            .build()
        @Suppress("MissingPermission") // direkt davor geprüft
        runCatching { nm.notify(TAG, nachweis.id.hashCode(), n) }
    }
}

/** Weckt die App zur nächsten Frist, nach einem Neustart des Handys und nach einem Update der App. */
class FristenEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val ausstehend = goAsync()
        thread(name = "fristen") {
            try {
                Fristen.pruefen(app)
            } finally {
                ausstehend.finish()
            }
        }
    }
}
