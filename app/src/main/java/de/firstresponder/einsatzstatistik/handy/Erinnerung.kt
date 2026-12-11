package de.firstresponder.einsatzstatistik.handy

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.firstresponder.einsatzstatistik.AndroidPlattform
import de.firstresponder.einsatzstatistik.MainActivity
import de.firstresponder.einsatzstatistik.R
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.logik.erinnerungText
import de.firstresponder.einsatzstatistik.logik.erinnerungTitel
import de.firstresponder.einsatzstatistik.logik.fehlendeAngaben
import de.firstresponder.einsatzstatistik.plattform.Schalter
import kotlin.concurrent.thread

/**
 * „Erinnerung bei Lücken“: Fehlen bei einem gespeicherten Einsatz noch wichtige Angaben
 * (z. B. Krankenhaus, Stichwort, Status 4), meldet sich die App etwas später noch einmal.
 */
object Erinnerung {
    const val KANAL = "erinnerungen"
    const val EXTRA_EINSATZ = "de.firstresponder.einsatzstatistik.EINSATZ"
    private const val TAG = "erinnerung"

    fun planen(ctx: Context, einsatzId: String, nachMinuten: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val wann = System.currentTimeMillis() + nachMinuten.coerceAtLeast(1) * 60_000L
        runCatching { am.set(AlarmManager.RTC_WAKEUP, wann, ausloeser(ctx, einsatzId)) }
    }

    fun entfernen(ctx: Context, einsatzId: String) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        runCatching { am?.cancel(ausloeser(ctx, einsatzId)) }
        runCatching { NotificationManagerCompat.from(ctx).cancel(TAG, einsatzId.hashCode()) }
    }

    private fun ausloeser(ctx: Context, einsatzId: String): PendingIntent = PendingIntent.getBroadcast(
        ctx,
        0,
        Intent(ctx, ErinnerungEmpfaenger::class.java)
            .setAction("de.firstresponder.einsatzstatistik.ERINNERUNG")
            .setData(Uri.parse("einsatz-erinnerung://$einsatzId"))
            .putExtra(EXTRA_EINSATZ, einsatzId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Zeigt die Erinnerung – aber nur, wenn beim Einsatz wirklich noch etwas fehlt. */
    internal fun zeigen(ctx: Context, einsatzId: String) {
        val plattform = AndroidPlattform(ctx)
        if (!plattform.einstellungen.wahr(Schalter.ERINNERUNG, true)) return
        val e = runCatching { Speicher(plattform.datenOrdner).laden() }.getOrNull()
            ?.einsaetze?.firstOrNull { it.id == einsatzId } ?: return
        if (e.fehlendeAngaben().isEmpty()) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = NotificationManagerCompat.from(ctx)
        nm.createNotificationChannel(
            NotificationChannelCompat.Builder(KANAL, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                .setName("Erinnerung bei Lücken")
                .setDescription("Hinweis, wenn bei einem gespeicherten Einsatz noch Angaben fehlen")
                .build(),
        )
        val oeffnen = PendingIntent.getActivity(
            ctx,
            0,
            Intent(ctx, MainActivity::class.java)
                .setData(Uri.parse("einsatz-oeffnen://$einsatzId"))
                .putExtra(EXTRA_EINSATZ, einsatzId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = erinnerungText(e)
        val n = NotificationCompat.Builder(ctx, KANAL)
            .setSmallIcon(R.drawable.ic_stat_einsatz)
            .setColor(ContextCompat.getColor(ctx, R.color.benachrichtigung))
            .setContentTitle(erinnerungTitel(e))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(oeffnen)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(ctx, KANAL)
                    .setSmallIcon(R.drawable.ic_stat_einsatz)
                    .setContentTitle("Einsatz vervollständigen")
                    .setContentText("Zum Anzeigen entsperren")
                    .build(),
            )
            .build()
        @Suppress("MissingPermission") // direkt davor geprüft
        runCatching { nm.notify(TAG, einsatzId.hashCode(), n) }
    }
}

/** Weckt die App zur geplanten Erinnerung. */
class ErinnerungEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(Erinnerung.EXTRA_EINSATZ) ?: return
        val app = context.applicationContext
        val ausstehend = goAsync()
        thread(name = "erinnerung") {
            try {
                Erinnerung.zeigen(app, id)
            } finally {
                ausstehend.finish()
            }
        }
    }
}
