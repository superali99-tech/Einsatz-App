package de.firstresponder.einsatzstatistik.benachrichtigung

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import de.firstresponder.einsatzstatistik.MainActivity
import de.firstresponder.einsatzstatistik.R
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
import de.firstresponder.einsatzstatistik.logik.EinsatzMeldung
import de.firstresponder.einsatzstatistik.logik.einsatzMeldung
import de.firstresponder.einsatzstatistik.plattform.benachrichtigungenErlaubt
import java.util.concurrent.atomic.AtomicReference

/**
 * Benachrichtigung zum laufenden Einsatz: Datum, Alarmzeit, Fahrzeug und mitlaufende Dauer,
 * dazu Knöpfe für Status 3, Status 4 und Einsatzende. Nach dem Einsatzende zeigt sie
 * „von … bis …“, bis der Einsatz in der App gespeichert wird.
 */
object EinsatzBenachrichtigung {
    const val KANAL = "laufender_einsatz"
    const val EXTRA_EDITOR = "de.firstresponder.einsatzstatistik.EDITOR_OEFFNEN"
    const val EXTRA_AKTION = "de.firstresponder.einsatzstatistik.AKTION"
    const val ID = 1001
    private val UNBEKANNT = Any()

    /** Zuletzt gesendeter Inhalt – Unverändertes wird nicht erneut gesendet. */
    private val gesendet = AtomicReference<Any?>(UNBEKANNT)

    /** Darf die App gerade Benachrichtigungen zeigen? (Ab Android 13 nur mit Erlaubnis.) */
    fun erlaubt(ctx: Context): Boolean = benachrichtigungenErlaubt(ctx)

    /** Zeigt, ändert oder entfernt die Benachrichtigung passend zum Entwurf. */
    @SuppressLint("MissingPermission") // Erlaubnis wird unmittelbar davor geprüft
    fun aktualisieren(ctx: Context, entwurf: Entwurf?, erzwingen: Boolean = false) {
        val meldung = einsatzMeldung(entwurf)
        val vorher = gesendet.getAndSet(meldung)
        if (!erzwingen && vorher == meldung) return
        try {
            val nm = NotificationManagerCompat.from(ctx)
            if (meldung == null) {
                nm.cancel(ID)
                return
            }
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                gesendet.set(UNBEKANNT) // nach dem Erlauben erneut senden
                return
            }
            kanalAnlegen(ctx)
            nm.notify(ID, bauen(ctx, meldung))
        } catch (_: Exception) {
            gesendet.set(UNBEKANNT)
        }
    }

    private fun kanalAnlegen(ctx: Context) {
        NotificationManagerCompat.from(ctx).createNotificationChannel(
            NotificationChannelCompat.Builder(KANAL, NotificationManagerCompat.IMPORTANCE_LOW)
                .setName("Laufender Einsatz")
                .setDescription("Datum, Uhrzeit, Fahrzeug und Dauer des Einsatzes, der gerade läuft")
                .setShowBadge(false)
                .build(),
        )
    }

    /** Benachrichtigung für den GPS-Dienst (dieselbe wie sonst, damit es nur eine gibt). */
    fun fuerDienst(ctx: Context, entwurf: Entwurf?): Notification {
        kanalAnlegen(ctx)
        val m = einsatzMeldung(entwurf)
        if (m != null) {
            gesendet.set(m)
            return bauen(ctx, m)
        }
        return NotificationCompat.Builder(ctx, KANAL)
            .setSmallIcon(R.drawable.ic_stat_einsatz)
            .setContentTitle("GPS-Messung")
            .setSilent(true)
            .build()
    }

    private fun bauen(ctx: Context, m: EinsatzMeldung): Notification {
        val oeffnen = PendingIntent.getActivity(
            ctx,
            0,
            Intent(ctx, MainActivity::class.java)
                .putExtra(EXTRA_EDITOR, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val farbe = ContextCompat.getColor(ctx, R.color.benachrichtigung)

        fun grundgeruest() = NotificationCompat.Builder(ctx, KANAL)
            .setSmallIcon(R.drawable.ic_stat_einsatz)
            .setColor(farbe)
            .setContentIntent(oeffnen)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setOngoing(!m.beendet)
            .setAutoCancel(m.beendet)
            .setCategory(if (m.beendet) NotificationCompat.CATEGORY_STATUS else NotificationCompat.CATEGORY_STOPWATCH)
            .apply {
                val beginn = m.beginnMillis
                if (beginn != null) {
                    setWhen(beginn).setShowWhen(true).setUsesChronometer(true)
                } else {
                    setShowWhen(false)
                }
            }

        val sperrbildschirm = grundgeruest()
            .setContentTitle(m.oeffentlicherTitel)
            .setContentText(m.oeffentlicherText)
            .build()
        val b = grundgeruest()
            .setContentTitle(m.titel)
            .setContentText(m.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(m.zeilen.joinToString("\n")))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(sperrbildschirm)
        m.aktionen.forEach { a -> b.addAction(0, a.titel, aktionIntent(ctx, a)) }
        if (m.beendet) b.addAction(0, "Fertig erfassen", oeffnen)
        return b.build()
    }

    private fun aktionIntent(ctx: Context, a: EinsatzAktion): PendingIntent = PendingIntent.getBroadcast(
        ctx,
        10 + a.ordinal,
        Intent(ctx, EinsatzAktionEmpfaenger::class.java)
            .setAction("de.firstresponder.einsatzstatistik.EINSATZ_" + a.schluessel)
            .putExtra(EXTRA_AKTION, a.schluessel),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
