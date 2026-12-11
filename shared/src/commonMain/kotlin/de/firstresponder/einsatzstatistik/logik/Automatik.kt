package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.GpsStand
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToLong

/*
 * Kleine Regeln für die Handy-Funktionen (GPS, Kalender, Erinnerung, Sicherung) – ohne Bezug zu
 * Android oder iPhone, damit sie sich testen lassen.
 */

// ------------------------------------------------------------------ GPS: Kilometer & Ort

/** Soll das Handy gerade die Anfahrt messen? (laufender Einsatz, Status 3 gesetzt, noch nicht angekommen) */
fun gpsMessen(entwurf: Entwurf?): Boolean {
    val z = entwurf ?: return false
    val e = z.einsatz
    return z.neu && z.laufend && e.status3.isNotBlank() && e.status4.isBlank() && e.ende.isBlank() &&
        z.gps?.fertig != true
}

/** Ist die Messung zu Ende (Status 4 oder Einsatzende), aber noch nicht ausgewertet? */
fun gpsAbschlussNoetig(entwurf: Entwurf?): Boolean {
    val z = entwurf ?: return false
    return z.neu && z.laufend && z.gps?.fertig != true &&
        (z.einsatz.status4.isNotBlank() || z.einsatz.ende.isNotBlank())
}

/** Zwischenstand der Messung eintragen (nur solange gemessen wird). */
fun gpsZwischenstand(entwurf: Entwurf, meter: Double): Entwurf =
    if (!gpsMessen(entwurf)) entwurf else entwurf.copy(gps = (entwurf.gps ?: GpsStand()).copy(meter = meter))

/** Gemessene Strecke in Kilometern mit einer Nachkommastelle; unter 100 m zählt nicht (null). */
fun gpsKilometer(meter: Double): Double? = if (meter < 100.0) null else (meter / 100.0).roundToLong() / 10.0

/**
 * Status 4 (oder Einsatzende) ist erreicht: Messung abschließen. Leere Felder werden ausgefüllt –
 * Kilometer (ab 100 m) und Ort (nur ein passender Eintrag der eigenen Ortsliste). Was schon
 * eingetragen ist, bleibt unverändert. Die Straße wird nur als Vorschlag gemerkt und kommt erst
 * nach Antippen in den Einsatz – genaue Adressen sollen nicht ungewollt gespeichert werden.
 */
fun gpsAbschliessen(
    entwurf: Entwurf,
    meter: Double,
    ortsnamen: List<String>,
    adresse: String,
    orte: List<String>,
): Entwurf {
    if (!entwurf.neu || !entwurf.laufend || entwurf.gps?.fertig == true) return entwurf
    val e = entwurf.einsatz
    val vorschlag = ortVorschlag(ortsnamen, orte)
    val neu = e.copy(
        kilometer = e.kilometer ?: gpsKilometer(meter),
        ort = e.ort.ifBlank { vorschlag.orEmpty() },
    )
    val ortText = vorschlag ?: ortsnamen.map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
    return entwurf.copy(einsatz = neu, gps = GpsStand(meter = meter, ort = ortText, adresse = adresse.trim(), fertig = true))
}

/** „Hauptstraße 12“ aus Straße und Hausnummer. */
fun adresseAus(strasse: String?, hausnummer: String?): String =
    listOfNotNull(strasse?.trim()?.ifEmpty { null }, hausnummer?.trim()?.ifEmpty { null }).joinToString(" ")

// ------------------------------------------------------------------ Kalender

/** Ein Termin im Kalender des Handys für einen Einsatz. */
data class KalenderTermin(
    val titel: String,
    val ort: String,
    val beschreibung: String,
    val beginn: LocalDateTime,
    val ende: LocalDateTime,
) {
    fun beginnMillis(zone: TimeZone = TimeZone.currentSystemDefault()): Long = beginn.toInstant(zone).toEpochMilliseconds()
    fun endeMillis(zone: TimeZone = TimeZone.currentSystemDefault()): Long = ende.toInstant(zone).toEpochMilliseconds()
}

/**
 * Termin zum Einsatz: von der Alarmzeit bis zum Einsatzende (über Mitternacht hinweg; ohne Ende
 * eine halbe Stunde). Bewusst sparsam – kein Patient, keine Adresse, keine Notiz, denn Kalender
 * werden oft mit einem Konto (Google, iCloud) abgeglichen.
 */
fun kalenderTermin(e: Einsatz): KalenderTermin? {
    val beginn = e.alarmZeitpunkt() ?: return null
    val endeZeit = zeitAus(e.ende)
    var ende = endeZeit?.let { LocalDateTime(beginn.date, it) }
    if (ende != null && ende.minutenIndex() < beginn.minutenIndex()) ende = ende.plusMinuten(1440)
    if (ende == null || ende.minutenIndex() - beginn.minutenIndex() < 5) ende = beginn.plusMinuten(30)
    val thema = e.stichwort.trim().ifEmpty { e.einsatzart.trim() }
    val zeiten = listOfNotNull(
        "Alarm ${e.alarmzeit.trim()}",
        e.status3.trim().takeIf { it.isNotEmpty() }?.let { "Status 3 $it" },
        e.status4.trim().takeIf { it.isNotEmpty() }?.let { "Status 4 $it" },
        e.ende.trim().takeIf { it.isNotEmpty() }?.let { "Ende $it" },
    ).joinToString(" · ")
    val beschreibung = listOfNotNull(
        e.nummer.trim().takeIf { it.isNotEmpty() }?.let { "Einsatznummer $it" },
        zeiten,
        e.eigenesFahrzeug.trim().takeIf { it.isNotEmpty() }?.let { "Fahrzeug: $it" },
        e.alarmierung.trim().takeIf { it.isNotEmpty() }?.let { "Alarmierung: $it" },
        "Eingetragen von der Einsatz-App",
    ).joinToString("\n")
    return KalenderTermin(
        titel = "Einsatz" + (if (thema.isNotEmpty()) " · $thema" else ""),
        ort = e.ort.trim(),
        beschreibung = beschreibung,
        beginn = beginn,
        ende = ende,
    )
}

/** Zuordnung Einsatz → Kalendereintrag (gespeichert als kleines JSON in den Einstellungen). */
fun zuordnungLesen(text: String): Map<String, String> = try {
    if (text.isBlank()) emptyMap() else Json.parseToJsonElement(text).jsonObject.mapValues { it.value.jsonPrimitive.content }
} catch (_: Exception) {
    emptyMap()
}

fun zuordnungText(werte: Map<String, String>): String = JsonObject(werte.mapValues { JsonPrimitive(it.value) }).toString()

// ------------------------------------------------------------------ Erinnerung bei Lücken

/**
 * In wie vielen Minuten an fehlende Angaben erinnert wird: nach [abstandMin] Minuten – fällt das in
 * die Nacht (22 bis 7 Uhr), erst am Morgen um halb acht.
 */
fun erinnerungInMinuten(jetzt: LocalDateTime, abstandMin: Int = 60): Int {
    val ziel = jetzt.plusMinuten(abstandMin.toLong())
    if (ziel.hour in 7..21) return abstandMin
    val morgen = if (ziel.hour >= 22) ziel.date.plusTage(1) else ziel.date
    val frueh = LocalDateTime(morgen, LocalTime(7, 30))
    return (frueh.minutenIndex() - jetzt.minutenIndex()).toInt()
}

/** Soll für diesen gespeicherten Einsatz erinnert werden? Nur bei frischen Einsätzen (bis 2 Tage alt). */
fun erinnerungNoetig(e: Einsatz, heute: LocalDate): Boolean {
    if (e.fehlendeAngaben().isEmpty()) return false
    val d = e.datumWert() ?: return false
    val tage = LocalDateTime(d, LocalTime(0, 0)).minutenIndex() / 1440 - LocalDateTime(heute, LocalTime(0, 0)).minutenIndex() / 1440
    return tage in -2..0
}

fun erinnerungText(e: Einsatz): String = "Es fehlen noch: ${aufzaehlung(e.fehlendeAngaben())}"

fun erinnerungTitel(e: Einsatz): String =
    "Einsatz ${e.nummer.trim()}" + (e.datumWert()?.let { " vom ${it.alsDeutsch()}" } ?: "") + " vervollständigen"

// ------------------------------------------------------------------ Automatische Sicherung

/** Name der laufenden Sicherung (wird jedes Mal ersetzt). */
const val SICHERUNG_DATEI = "Einsatz-App-Sicherung.json"

/** Monatsfassung: „Einsatz-App-Sicherung-2026-12.json“ – so bleibt pro Monat ein Stand erhalten. */
fun sicherungMonatsName(heute: LocalDate): String =
    "Einsatz-App-Sicherung-${heute.year}-${heute.monatNummer.toString().padStart(2, '0')}.json"
