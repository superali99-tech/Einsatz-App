package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/*
 * Bereitschaftsdienste: Zeitpunkte als Ortszeit "2026-12-05T18:00" (wie Datum + Uhrzeit beim Einsatz).
 */

private val BEZUG = LocalDate(2000, 1, 1)

/** "2026-12-05T18:00" (auch mit Leerzeichen statt T oder mit Sekunden) → Zeitpunkt; sonst null. */
fun zeitpunktAus(text: String): LocalDateTime? {
    val m = Regex("""^(\d{4}-\d{2}-\d{2})[T ](\d{1,2}:\d{2})""").find(text.trim()) ?: return null
    val d = datumAus(m.groupValues[1]) ?: return null
    val z = zeitAus(m.groupValues[2]) ?: return null
    return LocalDateTime(d, z)
}

/** Zeitpunkt → "2026-12-05T18:00". */
fun LocalDateTime.alsIsoMinute(): String = "${date.alsIso()}T${LocalTime(hour, minute).alsText()}"

/** "2026-12-05T18:00" → "05.12.2026, 18:00" (leer bleibt leer). */
fun zeitpunktText(iso: String): String {
    val t = zeitpunktAus(iso) ?: return iso
    return "${t.date.alsDeutsch()}, ${LocalTime(t.hour, t.minute).alsText()}"
}

/** Jetzt, auf die Minute genau, in Ortszeit. */
fun jetztLokal(): LocalDateTime {
    val t = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    return LocalDateTime(t.date, LocalTime(t.hour, t.minute))
}

/** Minuten seit einem festen Bezugstag – zum Rechnen mit Zeitspannen über Tage hinweg. */
fun LocalDateTime.minutenIndex(): Long = BEZUG.daysUntil(date).toLong() * 1440L + hour * 60L + minute

/** Gegenstück zu [minutenIndex]. */
fun ausMinutenIndex(index: Long): LocalDateTime {
    val tage = index.floorDiv(1440L)
    val rest = index.mod(1440L).toInt()
    return LocalDateTime(BEZUG.plus(tage, DateTimeUnit.DAY), LocalTime(rest / 60, rest % 60))
}

/** [minuten] später (oder früher bei negativen Werten). */
fun LocalDateTime.plusMinuten(minuten: Long): LocalDateTime = ausMinutenIndex(minutenIndex() + minuten)

/** Zeitpunkt des Alarms (Datum + Alarmzeit), falls beides gültig ist. */
fun Einsatz.alarmZeitpunkt(): LocalDateTime? {
    val d = datumWert() ?: return null
    val z = zeitAus(alarmzeit) ?: return null
    return LocalDateTime(d, z)
}

fun Dienst.beginnZeit(): LocalDateTime? = zeitpunktAus(beginn)
fun Dienst.endeZeit(): LocalDateTime? = zeitpunktAus(ende)

/** Dauer in Minuten; ein laufender Dienst zählt bis [jetzt]. Null bei ungültigen Zeiten. */
fun Dienst.dauerMin(jetzt: LocalDateTime = jetztLokal()): Long? {
    val a = beginnZeit() ?: return null
    val b = (if (laeuft) jetzt else endeZeit()) ?: return null
    val d = b.minutenIndex() - a.minutenIndex()
    return if (d < 0) null else d
}

/** Fand der Einsatz (Alarmzeit) während dieses Dienstes statt? */
fun Dienst.umfasst(e: Einsatz, jetzt: LocalDateTime = jetztLokal()): Boolean {
    val t = e.alarmZeitpunkt()?.minutenIndex() ?: return false
    val a = beginnZeit()?.minutenIndex() ?: return false
    val b = (if (laeuft) jetzt else endeZeit())?.minutenIndex() ?: return false
    return t in a..b
}

/** "12 h 30 min", "45 min" – für Dienstdauern. */
fun dauerText(minuten: Long?): String {
    if (minuten == null) return "–"
    val h = minuten / 60
    val m = minuten % 60
    return when {
        h == 0L -> "$m min"
        m == 0L -> "$h h"
        else -> "$h h $m min"
    }
}

/** Stunden als deutsche Zahl mit einer Nachkommastelle: 750 min → "12,5". */
fun stundenText(minuten: Long): String = zahlDeutsch(minuten / 60.0, 1)

/** Auswertung der Dienste eines Jahres (oder aller Jahre, wenn [jahr] null ist). */
data class DienstAuswertung(
    val anzahl: Int,
    val minuten: Long,
    val mittelMin: Long?,
    val laengsterMin: Long?,
    /** Einsätze, deren Alarm in einen der Dienste fällt. */
    val einsaetzeImDienst: Int,
    /** Einsätze im selben Zeitraum außerhalb der eingetragenen Dienste. */
    val einsaetzeAusserhalb: Int,
    /** Einsätze je 24 Stunden Dienst (null ohne Dienstzeit). */
    val einsaetzeJe24h: Double?,
    /** Dienststunden je Monat (Januar … Dezember) – nur bei einem gewählten Jahr. */
    val minutenJeMonat: List<Long>,
)

fun dienstAuswertung(
    daten: AppDaten,
    jahr: Int?,
    jetzt: LocalDateTime = jetztLokal(),
): DienstAuswertung {
    val dienste = daten.dienste.filter { d ->
        val b = d.beginnZeit() ?: return@filter false
        jahr == null || b.year == jahr
    }
    val einsaetze = daten.einsaetze.filter { it.nummer.isNotBlank() && (jahr == null || it.jahr() == jahr) }
    val dauern = dienste.mapNotNull { it.dauerMin(jetzt) }
    val summe = dauern.sum()
    val imDienst = einsaetze.count { e -> dienste.any { it.umfasst(e, jetzt) } }
    val jeMonat = LongArray(12)
    if (jahr != null) {
        dienste.forEach { d ->
            val b = d.beginnZeit() ?: return@forEach
            jeMonat[b.date.monatNummer - 1] += d.dauerMin(jetzt) ?: 0L
        }
    }
    return DienstAuswertung(
        anzahl = dienste.size,
        minuten = summe,
        mittelMin = if (dauern.isEmpty()) null else summe / dauern.size,
        laengsterMin = dauern.maxOrNull(),
        einsaetzeImDienst = imDienst,
        einsaetzeAusserhalb = einsaetze.size - imDienst,
        einsaetzeJe24h = if (summe <= 0L) null else imDienst * 1440.0 / summe,
        minutenJeMonat = jeMonat.toList(),
    )
}

/**
 * „Besatzung merken“: Wer bei einem neuen Einsatz schon eingetragen wird. Läuft ein Dienst, kommen
 * Besatzung und Fahrzeug aus dem Dienst; sonst die Besatzung des letzten Einsatzes, wenn dessen
 * Alarm höchstens [stunden] Stunden zurückliegt.
 */
data class Vorbelegung(val personen: List<String>, val fahrzeug: String)

fun vorbelegung(
    daten: AppDaten,
    merken: Boolean,
    jetzt: LocalDateTime = jetztLokal(),
    stunden: Int = 12,
): Vorbelegung {
    val zuletzt = daten.einsaetze.maxByOrNull { it.sortierSchluessel() }
    val fahrzeugZuletzt = zuletzt?.eigenesFahrzeug.orEmpty()
    val dienst = daten.laufenderDienst
    if (dienst != null) {
        val personen = if (merken) dienst.besatzung.filter { it.isNotBlank() }.take(4) else emptyList()
        return Vorbelegung(personen, dienst.fahrzeug.ifBlank { fahrzeugZuletzt })
    }
    if (!merken || zuletzt == null) return Vorbelegung(emptyList(), fahrzeugZuletzt)
    val t = zuletzt.alarmZeitpunkt() ?: return Vorbelegung(emptyList(), fahrzeugZuletzt)
    val abstand = jetzt.minutenIndex() - t.minutenIndex()
    val personen = if (abstand in 0..stunden * 60L) zuletzt.personen.filter { it.isNotBlank() } else emptyList()
    return Vorbelegung(personen, fahrzeugZuletzt)
}

/** Wichtige Angaben, die bei einem Einsatz noch fehlen (für den Hinweis und die Erinnerung). */
fun Einsatz.fehlendeAngaben(): List<String> = buildList {
    if (alarmierung.isBlank()) add("Alarmierung")
    if (einsatzart.isBlank()) add("Einsatzart")
    if (status3.isBlank()) add("Status 3")
    if (status4.isBlank()) add("Status 4")
    if (ende.isBlank()) add("Einsatzende")
    if (ort.isBlank()) add("Ort")
    if (transport.isBlank()) add("Transport")
    if (transport.trim().equals("Ja", ignoreCase = true) && krankenhaus.isBlank()) add("Krankenhaus")
    if (stichwort.isBlank()) add("Stichwort")
}

/** "Krankenhaus, Stichwort und Status 4" */
fun aufzaehlung(teile: List<String>): String = when (teile.size) {
    0 -> ""
    1 -> teile[0]
    else -> teile.dropLast(1).joinToString(", ") + " und " + teile.last()
}
