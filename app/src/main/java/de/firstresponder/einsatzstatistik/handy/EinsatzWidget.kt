package de.firstresponder.einsatzstatistik.handy

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import de.firstresponder.einsatzstatistik.AndroidPlattform
import de.firstresponder.einsatzstatistik.Entwuerfe
import de.firstresponder.einsatzstatistik.MainActivity
import de.firstresponder.einsatzstatistik.R
import de.firstresponder.einsatzstatistik.SCHNELL_START
import de.firstresponder.einsatzstatistik.benachrichtigung.EinsatzAktionEmpfaenger
import de.firstresponder.einsatzstatistik.benachrichtigung.EinsatzBenachrichtigung
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
import de.firstresponder.einsatzstatistik.logik.einsatzMeldung

/**
 * Widget für den Startbildschirm: „Einsatz starten“ mit einem Tipp, danach Status 3, Status 4 und
 * Einsatzende – ohne die App zu öffnen. Es zeigt immer den Stand des laufenden Einsatzes.
 */
class EinsatzWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val entwurf = runCatching { Entwuerfe.ablage(AndroidPlattform(context)).laden() }.getOrNull()
        runCatching { appWidgetManager.updateAppWidget(appWidgetIds, ansicht(context, entwurf)) }
    }

    companion object {
        /** Zeigt den aktuellen Stand in allen Widgets (bei jeder Änderung des Entwurfs). */
        fun aktualisieren(ctx: Context, entwurf: Entwurf?) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(ctx) ?: return
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, EinsatzWidget::class.java))
                if (ids.isNotEmpty()) mgr.updateAppWidget(ids, ansicht(ctx, entwurf))
            }
        }

        /** Bittet den Startbildschirm, das Widget anzulegen. False, wenn er das nicht kann. */
        fun anheften(ctx: Context): Boolean = runCatching {
            val mgr = AppWidgetManager.getInstance(ctx)
            mgr.isRequestPinAppWidgetSupported &&
                mgr.requestPinAppWidget(ComponentName(ctx, EinsatzWidget::class.java), null, null)
        }.getOrDefault(false)

        private fun ansicht(ctx: Context, entwurf: Entwurf?): RemoteViews {
            val v = RemoteViews(ctx.packageName, R.layout.widget_einsatz)
            val oeffnen = PendingIntent.getActivity(
                ctx,
                40,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val editor = PendingIntent.getActivity(
                ctx,
                41,
                Intent(ctx, MainActivity::class.java)
                    .putExtra(EinsatzBenachrichtigung.EXTRA_EDITOR, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            v.setOnClickPendingIntent(R.id.widget_wurzel, oeffnen)
            listOf(R.id.widget_start, R.id.widget_s3, R.id.widget_s4, R.id.widget_ende, R.id.widget_oeffnen)
                .forEach { v.setViewVisibility(it, View.GONE) }
            v.setViewVisibility(R.id.widget_uhr, View.GONE)

            val meldung = einsatzMeldung(entwurf)
            when {
                entwurf == null -> {
                    v.setTextViewText(R.id.widget_titel, "Kein Einsatz läuft")
                    v.setTextViewText(R.id.widget_text, "Ein Tipp bei Alarm: Datum, Alarmzeit, Fahrzeug und Besatzung stehen sofort drin.")
                    v.setViewVisibility(R.id.widget_start, View.VISIBLE)
                    v.setOnClickPendingIntent(R.id.widget_start, aktion(ctx, SCHNELL_START, 42))
                }
                meldung == null -> {
                    // Ein Einsatz wird gerade in der App erfasst (nicht laufend).
                    v.setTextViewText(R.id.widget_titel, "Einsatz wird erfasst")
                    v.setTextViewText(R.id.widget_text, "Noch nicht gespeichert – in der App fertig erfassen.")
                    v.setViewVisibility(R.id.widget_oeffnen, View.VISIBLE)
                    v.setOnClickPendingIntent(R.id.widget_oeffnen, editor)
                }
                !meldung.beendet -> {
                    v.setTextViewText(R.id.widget_titel, meldung.titel)
                    v.setTextViewText(R.id.widget_text, meldung.zeilen.drop(1).take(2).joinToString("\n"))
                    meldung.beginnMillis?.let { beginn ->
                        val basis = SystemClock.elapsedRealtime() - (System.currentTimeMillis() - beginn)
                        v.setChronometer(R.id.widget_uhr, basis, null, true)
                        v.setViewVisibility(R.id.widget_uhr, View.VISIBLE)
                    }
                    meldung.aktionen.forEach { a ->
                        val id = when (a) {
                            EinsatzAktion.STATUS3 -> R.id.widget_s3
                            EinsatzAktion.STATUS4 -> R.id.widget_s4
                            EinsatzAktion.ENDE -> R.id.widget_ende
                        }
                        v.setViewVisibility(id, View.VISIBLE)
                        v.setOnClickPendingIntent(id, aktion(ctx, a.schluessel, 43 + a.ordinal))
                    }
                }
                else -> {
                    v.setTextViewText(R.id.widget_titel, meldung.titel)
                    v.setTextViewText(R.id.widget_text, meldung.text + "\nNoch nicht gespeichert")
                    v.setViewVisibility(R.id.widget_oeffnen, View.VISIBLE)
                    v.setOnClickPendingIntent(R.id.widget_oeffnen, editor)
                }
            }
            return v
        }

        private fun aktion(ctx: Context, schluessel: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
            ctx,
            code,
            Intent(ctx, EinsatzAktionEmpfaenger::class.java)
                .setAction("de.firstresponder.einsatzstatistik.WIDGET_$schluessel")
                .putExtra(EinsatzBenachrichtigung.EXTRA_AKTION, schluessel),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
