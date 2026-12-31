package de.firstresponder.einsatzstatistik.logik

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.uuid.Uuid

/** Heutiges Datum in der Zeitzone des Handys. */
fun heute(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

/** Aktuelle Uhrzeit, auf die Minute genau. */
fun jetztZeit(): LocalTime {
    val t = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).time
    return LocalTime(t.hour, t.minute)
}

/** Millisekunden seit 1970 (für Zeitstempel). */
fun jetztMillis(): Long = Clock.System.now().toEpochMilliseconds()

/** Zufällige, eindeutige Kennung. */
fun neueId(): String = Uuid.random().toString()

fun LocalDate.plusTage(tage: Int): LocalDate = plus(DatePeriod(days = tage))

/** Wochentag 1 = Montag … 7 = Sonntag (wie WOCHENTAG(…;2) in Excel). */
val LocalDate.wochentagNummer: Int get() = dayOfWeek.isoDayNumber

/** Jahr der ISO-Kalenderwoche (wie JAHR(Datum - WOCHENTAG(Datum;2) + 4)). */
fun isoJahrVon(d: LocalDate): Int = d.plusTage(4 - d.wochentagNummer).year

/** ISO-Kalenderwoche (wie KALENDERWOCHE(Datum; 21)). */
fun kwVon(d: LocalDate): Int {
    val donnerstag = d.plusTage(4 - d.wochentagNummer)
    return (donnerstag.dayOfYear - 1) / 7 + 1
}

/** Millisekunden → "05.12.2026, 14:30" (Zeitzone des Handys). */
fun zeitpunktDeutsch(millis: Long): String {
    val t = kotlin.time.Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${t.date.alsDeutsch()}, ${LocalTime(t.hour, t.minute).alsText()}"
}

/** Anzahl der ISO-Kalenderwochen eines Jahres (52 oder 53). */
fun wochenImJahr(isoJahr: Int): Int = kwVon(LocalDate(isoJahr, 12, 28))

/** Monat 1–12. */
val LocalDate.monatNummer: Int get() = month.number

/** Ortszeit des Handys → Millisekunden seit 1970. */
fun LocalDateTime.alsMillis(): Long = toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

/** Millisekunden seit 1970 → Ortszeit des Handys. */
fun ortszeit(millis: Long): LocalDateTime =
    kotlin.time.Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())
