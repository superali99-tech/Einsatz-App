package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.Einsatz
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.temporal.IsoFields
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/*
 * Berechnete Spalten der Excel-Tabelle "EinsatzLog" (X bis AK), 1:1 nachgebaut:
 *   Ausrücken min = REST(Status3 - Alarmzeit; 1) * 1440
 *   Anfahrt min   = REST(Status4 - Status3; 1) * 1440
 *   Gesamt min    = REST(Ende - Alarmzeit; 1) * 1440
 *   ISO Jahr      = JAHR(Datum - WOCHENTAG(Datum;2) + 4)
 *   KW            = KALENDERWOCHE(Datum; 21)   (ISO-Woche)
 *   Wochentag     = WOCHENTAG(Datum; 2)         (1 = Montag … 7 = Sonntag)
 *   Alarmstunde   = STUNDE(Alarmzeit)
 *   Wochenart     = "Gerade" / "Ungerade" nach KW
 *   Qualifikation = SVERWEIS(Person; Besatzung; 2)
 */

val WOCHENTAGE = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
val WOCHENTAGE_KURZ = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
val MONATE = listOf(
    "Januar", "Februar", "März", "April", "Mai", "Juni",
    "Juli", "August", "September", "Oktober", "November", "Dezember",
)
val MONATE_KURZ = listOf("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez")

private val DE = Locale.GERMANY
private val DATUM_DE: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", DE)
/** Strenge Prüfung beim Einlesen: "31.02.2026" ist ungültig statt 28.02. */
private val DATUM_DE_LESEN: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d.M.uuuu", DE).withResolverStyle(ResolverStyle.STRICT)
private val ZEIT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", DE)

fun datumAus(iso: String): LocalDate? {
    if (iso.isBlank()) return null
    return try {
        LocalDate.parse(iso.trim())
    } catch (_: DateTimeParseException) {
        null
    }
}

fun zeitAus(text: String): LocalTime? {
    val t = text.trim()
    if (t.isEmpty()) return null
    val m = Regex("""^(\d{1,2})[:.](\d{2})(?:[:.](\d{2}))?$""").find(t) ?: return null
    val h = m.groupValues[1].toInt()
    val min = m.groupValues[2].toInt()
    if (h !in 0..23 || min !in 0..59) return null
    return LocalTime.of(h, min)
}

fun LocalDate.alsIso(): String = toString()
fun LocalTime.alsText(): String = format(ZEIT)

/** "2026-12-05" → "05.12.2026" */
fun datumDeutsch(iso: String): String = datumAus(iso)?.format(DATUM_DE) ?: iso

/** Versteht "05.12.2026", "5.12.2026" und "2026-12-05". */
fun datumAusText(text: String): LocalDate? {
    val t = text.trim()
    if (t.isEmpty()) return null
    datumAus(t)?.let { return it }
    return try {
        LocalDate.parse(t, DATUM_DE_LESEN)
    } catch (_: DateTimeParseException) {
        null
    }
}

/** Minuten von [von] bis [bis], über Mitternacht hinweg (REST(…;1)*1440). */
fun minutenZwischen(von: String, bis: String): Int? {
    val a = zeitAus(von) ?: return null
    val b = zeitAus(bis) ?: return null
    val diff = (b.toSecondOfDay() - a.toSecondOfDay()) / 60
    return Math.floorMod(diff, 1440)
}

fun Einsatz.ausrueckenMin(): Int? = minutenZwischen(alarmzeit, status3)
fun Einsatz.anfahrtMin(): Int? = minutenZwischen(status3, status4)
fun Einsatz.gesamtMin(): Int? = minutenZwischen(alarmzeit, ende)

fun Einsatz.datumWert(): LocalDate? = datumAus(datum)
fun Einsatz.jahr(): Int? = datumWert()?.year
fun Einsatz.monat(): Int? = datumWert()?.monthValue
fun Einsatz.isoJahr(): Int? = datumWert()?.get(IsoFields.WEEK_BASED_YEAR)
fun Einsatz.kw(): Int? = datumWert()?.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
fun Einsatz.wochentag(): Int? = datumWert()?.dayOfWeek?.value
fun Einsatz.alarmstunde(): Int? = zeitAus(alarmzeit)?.hour
fun Einsatz.wochenart(): String? = kw()?.let { if (it % 2 == 0) "Gerade" else "Ungerade" }

/** Qualifikation 1–4: Nachschlagen der Person in der Besatzung (leer, wenn unbekannt). */
fun Einsatz.qualifikation(index: Int, quali: Map<String, String>): String {
    val name = personen[index]
    if (name.isBlank()) return ""
    return quali[name].orEmpty()
}

fun isoJahrVon(d: LocalDate): Int = d.get(IsoFields.WEEK_BASED_YEAR)
fun kwVon(d: LocalDate): Int = d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)

/** Sortierschlüssel: neueste Einsätze zuerst. */
fun Einsatz.sortierSchluessel(): String =
    (datum.ifBlank { "0000-00-00" }) + " " + (zeitAus(alarmzeit)?.alsText() ?: "00:00") + " " +
        erstellt.toString().padStart(15, '0')

// ---------------------------------------------------------------- Zahlenformat (deutsch)

/** 12.5 → "12,5"; 12.0 → "12" */
fun zahlDeutsch(wert: Double, nachkomma: Int = 1): String {
    if (wert.isNaN() || wert.isInfinite()) return ""
    val faktor = Math.pow(10.0, nachkomma.toDouble())
    val gerundet = (wert * faktor).roundToLong() / faktor
    return if (abs(gerundet - gerundet.roundToLong()) < 1e-9) {
        String.format(DE, "%,d", gerundet.roundToLong())
    } else {
        String.format(DE, "%,.${nachkomma}f", gerundet)
    }
}

/** 1234 → "1.234" */
fun zahlDeutsch(wert: Int): String = String.format(DE, "%,d", wert)

/** 0.4567 → "45,7 %" */
fun prozentDeutsch(anteil: Double?): String {
    if (anteil == null || anteil.isNaN()) return ""
    return zahlDeutsch(anteil * 100.0, 1) + " %"
}

/** Zahl für ein Eingabefeld, ohne Tausenderpunkte: 1234.5 → "1234,5" */
fun zahlEingabe(wert: Double): String {
    val gerundet = (wert * 100.0).roundToLong() / 100.0
    return if (abs(gerundet - gerundet.roundToLong()) < 1e-9) gerundet.roundToLong().toString()
    else gerundet.toBigDecimal().stripTrailingZeros().toPlainString().replace('.', ',')
}

/** "12,5" / "12.5" / "12" → 12.5; leer oder ungültig → null */
fun zahlAusText(text: String): Double? {
    val t = text.trim().replace(" ", "")
    if (t.isEmpty()) return null
    val normal = if (t.contains(',')) t.replace(".", "").replace(',', '.') else t
    return normal.toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() }
}

fun minutenText(min: Double?): String = if (min == null) "–" else zahlDeutsch(min, 1) + " min"

/**
 * Vorschlag für die nächste Einsatznummer: letzte Nummer + 1 (führende Nullen und
 * Präfixe wie "2026-" bleiben erhalten). Bereits vergebene Nummern werden übersprungen.
 */
fun naechsteEinsatznummer(einsaetze: List<Einsatz>): String {
    if (einsaetze.isEmpty()) return "1"
    val vorhanden = einsaetze.map { it.nummer.trim() }.toHashSet()
    val letzte = einsaetze.maxByOrNull { it.sortierSchluessel() }?.nummer?.trim().orEmpty()
    val m = Regex("""^(.*?)(\d+)$""").find(letzte) ?: return ""
    val praefix = m.groupValues[1]
    val ziffern = m.groupValues[2]
    var zahl = ziffern.toBigInteger()
    repeat(10_000) {
        zahl += java.math.BigInteger.ONE
        val kandidat = praefix + zahl.toString().padStart(ziffern.length, '0')
        if (kandidat !in vorhanden) return kandidat
    }
    return ""
}
