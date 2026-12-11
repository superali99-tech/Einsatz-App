package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.Einsatz
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.number
import kotlin.math.abs
import kotlin.math.pow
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

private fun zweistellig(n: Int): String = n.toString().padStart(2, '0')

fun datumAus(iso: String): LocalDate? {
    if (iso.isBlank()) return null
    val m = Regex("""^(\d{4})-(\d{2})-(\d{2})$""").find(iso.trim()) ?: return null
    return datumOderNull(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
}

/** Gültiges Datum oder null ("31.02." ist ungültig statt 28.02.). */
fun datumOderNull(jahr: Int, monat: Int, tag: Int): LocalDate? = try {
    LocalDate(jahr, monat, tag)
} catch (_: IllegalArgumentException) {
    null
}

fun zeitAus(text: String): LocalTime? {
    val t = text.trim()
    if (t.isEmpty()) return null
    val m = Regex("""^(\d{1,2})[:.](\d{2})(?:[:.](\d{2}))?$""").find(t) ?: return null
    val h = m.groupValues[1].toInt()
    val min = m.groupValues[2].toInt()
    if (h !in 0..23 || min !in 0..59) return null
    return LocalTime(h, min)
}

fun LocalDate.alsIso(): String = "${year.toString().padStart(4, '0')}-${zweistellig(month.number)}-${zweistellig(day)}"
fun LocalTime.alsText(): String = "${zweistellig(hour)}:${zweistellig(minute)}"

/** 05.12.2026 */
fun LocalDate.alsDeutsch(): String = "${zweistellig(day)}.${zweistellig(month.number)}.${year.toString().padStart(4, '0')}"

/** "2026-12-05" → "05.12.2026" */
fun datumDeutsch(iso: String): String = datumAus(iso)?.alsDeutsch() ?: iso

/** Versteht "05.12.2026", "5.12.2026" und "2026-12-05". */
fun datumAusText(text: String): LocalDate? {
    val t = text.trim()
    if (t.isEmpty()) return null
    datumAus(t)?.let { return it }
    val m = Regex("""^(\d{1,2})\.(\d{1,2})\.(\d{4})$""").find(t) ?: return null
    return datumOderNull(m.groupValues[3].toInt(), m.groupValues[2].toInt(), m.groupValues[1].toInt())
}

/** Minuten von [von] bis [bis], über Mitternacht hinweg (REST(…;1)*1440). */
fun minutenZwischen(von: String, bis: String): Int? {
    val a = zeitAus(von) ?: return null
    val b = zeitAus(bis) ?: return null
    val diff = (b.toSecondOfDay() - a.toSecondOfDay()) / 60
    return diff.mod(1440)
}

fun Einsatz.ausrueckenMin(): Int? = minutenZwischen(alarmzeit, status3)
fun Einsatz.anfahrtMin(): Int? = minutenZwischen(status3, status4)
fun Einsatz.gesamtMin(): Int? = minutenZwischen(alarmzeit, ende)

fun Einsatz.datumWert(): LocalDate? = datumAus(datum)
fun Einsatz.jahr(): Int? = datumWert()?.year
fun Einsatz.monat(): Int? = datumWert()?.month?.number
fun Einsatz.isoJahr(): Int? = datumWert()?.let { isoJahrVon(it) }
fun Einsatz.kw(): Int? = datumWert()?.let { kwVon(it) }
fun Einsatz.wochentag(): Int? = datumWert()?.wochentagNummer
fun Einsatz.alarmstunde(): Int? = zeitAus(alarmzeit)?.hour
fun Einsatz.wochenart(): String? = kw()?.let { if (it % 2 == 0) "Gerade" else "Ungerade" }

/** Qualifikation 1–4: Nachschlagen der Person in der Besatzung (leer, wenn unbekannt). */
fun Einsatz.qualifikation(index: Int, quali: Map<String, String>): String {
    val name = personen[index]
    if (name.isBlank()) return ""
    return quali[name].orEmpty()
}

/** Sortierschlüssel: neueste Einsätze zuerst. */
fun Einsatz.sortierSchluessel(): String =
    (datum.ifBlank { "0000-00-00" }) + " " + (zeitAus(alarmzeit)?.alsText() ?: "00:00") + " " +
        erstellt.toString().padStart(15, '0')

/**
 * Nach Datum und Alarmzeit sortiert (stabil). Der Schlüssel wird je Einsatz nur einmal gebildet –
 * nicht bei jedem Vergleich –, das hält auch Listen mit Tausenden Einsätzen schnell.
 */
fun List<Einsatz>.nachZeit(absteigend: Boolean = false): List<Einsatz> {
    val paare = map { it.sortierSchluessel() to it }
    val sortiert = if (absteigend) paare.sortedByDescending { it.first } else paare.sortedBy { it.first }
    return sortiert.map { it.second }
}

// ---------------------------------------------------------------- Zahlenformat (deutsch)

/** 12.5 → "12,5"; 12.0 → "12" */
fun zahlDeutsch(wert: Double, nachkomma: Int = 1): String {
    if (wert.isNaN() || wert.isInfinite()) return ""
    val faktor = 10.0.pow(nachkomma)
    val skaliert = (wert * faktor).roundToLong()
    val gerundet = skaliert / faktor
    return if (abs(gerundet - gerundet.roundToLong()) < 1e-9) {
        tausender(gerundet.roundToLong())
    } else {
        val teiler = 10.0.pow(nachkomma).roundToLong()
        val betrag = abs(skaliert)
        val vorne = tausender(betrag / teiler)
        val hinten = (betrag % teiler).toString().padStart(nachkomma, '0')
        (if (skaliert < 0) "-" else "") + vorne + "," + hinten
    }
}

/** 1234 → "1.234" */
fun zahlDeutsch(wert: Int): String = tausender(wert.toLong())

/** Ganze Zahl mit Tausenderpunkten: 1234567 → "1.234.567" */
private fun tausender(wert: Long): String {
    val ziffern = abs(wert).toString()
    val sb = StringBuilder()
    ziffern.forEachIndexed { i, c ->
        if (i > 0 && (ziffern.length - i) % 3 == 0) sb.append('.')
        sb.append(c)
    }
    return (if (wert < 0) "-" else "") + sb
}

/** 0.4567 → "45,7 %" */
fun prozentDeutsch(anteil: Double?): String {
    if (anteil == null || anteil.isNaN()) return ""
    return zahlDeutsch(anteil * 100.0, 1) + " %"
}

/** Zahl für ein Eingabefeld, ohne Tausenderpunkte: 1234.5 → "1234,5" */
fun zahlEingabe(wert: Double): String {
    val hundertstel = (wert * 100.0).roundToLong()
    val betrag = abs(hundertstel)
    val ganz = betrag / 100
    val rest = (betrag % 100).toString().padStart(2, '0').trimEnd('0')
    val vorzeichen = if (hundertstel < 0) "-" else ""
    return if (rest.isEmpty()) vorzeichen + ganz else "$vorzeichen$ganz,$rest"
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
    var zahl = ziffern
    repeat(10_000) {
        zahl = plusEins(zahl)
        val kandidat = praefix + zahl.padStart(ziffern.length, '0')
        if (kandidat !in vorhanden) return kandidat
    }
    return ""
}

/** Zählt eine Ziffernfolge beliebiger Länge um eins hoch: "0099" → "0100", "999" → "1000". */
private fun plusEins(ziffern: String): String {
    val z = ziffern.toCharArray()
    var i = z.size - 1
    while (i >= 0) {
        if (z[i] == '9') {
            z[i] = '0'
            i--
        } else {
            z[i] = z[i] + 1
            return z.concatToString()
        }
    }
    return "1" + z.concatToString()
}
