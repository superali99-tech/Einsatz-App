package de.firstresponder.einsatzstatistik.update

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.firstresponder.einsatzstatistik.BuildConfig
import de.firstresponder.einsatzstatistik.MainActivity
import de.firstresponder.einsatzstatistik.R
import de.firstresponder.einsatzstatistik.plattform.EINSTELLUNGEN_DATEI
import de.firstresponder.einsatzstatistik.plattform.apkUpdatesEntfernen
import de.firstresponder.einsatzstatistik.plattform.benachrichtigungenErlaubt

/**
 * Nach einem Update der App (Android meldet „MY_PACKAGE_REPLACED“): geladene Update-Dateien
 * wegräumen und – wenn sich die App eben selbst ohne Nachfrage aktualisiert hat – kurz Bescheid geben.
 */
class NachUpdateEmpfaenger : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        apkUpdatesEntfernen(context)
        val prefs = context.getSharedPreferences(EINSTELLUNGEN_DATEI, Context.MODE_PRIVATE)
        val still = prefs.getString(UpdateSchluessel.STILL, null)
        prefs.edit()
            .remove(UpdateSchluessel.STILL)
            .remove(UpdateSchluessel.STILL_ZEIT)
            .remove(UpdateSchluessel.STILL_FEHLER)
            .apply()
        val version = BuildConfig.VERSION_NAME.substringBefore('-')
        if (still == version) hinweisZeigen(context, version)
    }

    @SuppressLint("MissingPermission") // Erlaubnis wird unmittelbar davor geprüft
    private fun hinweisZeigen(ctx: Context, version: String) {
        if (!benachrichtigungenErlaubt(ctx)) return
        runCatching {
            val nm = NotificationManagerCompat.from(ctx)
            nm.createNotificationChannel(
                NotificationChannelCompat.Builder(KANAL, NotificationManagerCompat.IMPORTANCE_LOW)
                    .setName("App-Updates")
                    .setDescription("Kurzer Hinweis, wenn sich die App selbst aktualisiert hat")
                    .setShowBadge(false)
                    .build(),
            )
            val oeffnen = PendingIntent.getActivity(
                ctx,
                2,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            nm.notify(
                ID,
                NotificationCompat.Builder(ctx, KANAL)
                    .setSmallIcon(R.drawable.ic_stat_einsatz)
                    .setColor(ContextCompat.getColor(ctx, R.color.benachrichtigung))
                    .setContentTitle("Einsatz-App aktualisiert")
                    .setContentText("Version $version ist installiert – antippen, um zu sehen, was neu ist.")
                    .setContentIntent(oeffnen)
                    .setAutoCancel(true)
                    .setSilent(true)
                    .setCategory(NotificationCompat.CATEGORY_STATUS)
                    .build(),
            )
        }
    }

    private companion object {
        const val KANAL = "app_updates"
        const val ID = 1002
    }
}
