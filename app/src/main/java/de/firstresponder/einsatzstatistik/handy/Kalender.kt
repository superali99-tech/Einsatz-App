package de.firstresponder.einsatzstatistik.handy

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import de.firstresponder.einsatzstatistik.plattform.KalenderInfo
import de.firstresponder.einsatzstatistik.plattform.kalenderErlaubt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.TimeZone

/** Einsätze als Termine im Kalender des Handys (nur mit Erlaubnis und gewähltem Kalender). */
object Kalender {
    /** Kalender, in die man schreiben darf. */
    suspend fun liste(ctx: Context): List<KalenderInfo> = withContext(Dispatchers.IO) {
        if (!kalenderErlaubt(ctx)) return@withContext emptyList()
        val spalten = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.VISIBLE,
        )
        ctx.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            spalten,
            "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
            arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            null,
        )?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    if (c.getInt(3) == 0) continue
                    add(KalenderInfo(c.getLong(0).toString(), c.getString(1) ?: "Kalender", c.getString(2).orEmpty()))
                }
            }
        } ?: emptyList()
    }

    /** Trägt den Termin ein oder ändert den früheren Eintrag [bisherige]. Liefert die Kennung. */
    suspend fun eintragen(
        ctx: Context,
        kalenderId: String,
        bisherige: String?,
        titel: String,
        ort: String,
        beschreibung: String,
        beginnMillis: Long,
        endeMillis: Long,
    ): String? = withContext(Dispatchers.IO) {
        if (!kalenderErlaubt(ctx)) return@withContext null
        val kalender = kalenderId.toLongOrNull() ?: return@withContext null
        val werte = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, kalender)
            put(CalendarContract.Events.TITLE, titel)
            put(CalendarContract.Events.EVENT_LOCATION, ort)
            put(CalendarContract.Events.DESCRIPTION, beschreibung)
            put(CalendarContract.Events.DTSTART, beginnMillis)
            put(CalendarContract.Events.DTEND, endeMillis)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
        }
        val r = ctx.contentResolver
        val alt = bisherige?.toLongOrNull()
        if (alt != null) {
            val geaendert = runCatching {
                r.update(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, alt), werte, null, null)
            }.getOrDefault(0)
            if (geaendert > 0) return@withContext bisherige
        }
        r.insert(CalendarContract.Events.CONTENT_URI, werte)?.lastPathSegment
    }

    suspend fun entfernen(ctx: Context, eintrag: String) = withContext(Dispatchers.IO) {
        if (!kalenderErlaubt(ctx)) return@withContext
        val id = eintrag.toLongOrNull() ?: return@withContext
        runCatching { ctx.contentResolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), null, null) }
        Unit
    }
}
