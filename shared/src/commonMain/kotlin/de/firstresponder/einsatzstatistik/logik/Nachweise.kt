package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.Nachweis
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil

enum class FristStatus { ABGELAUFEN, BALD, GUELTIG, OHNE_ABLAUF }

fun Nachweis.ablauf(): LocalDate? = datumAus(gueltigBis)

/** Tage bis zum Ablauf (0 = heute ist der letzte Tag, negativ = abgelaufen). */
fun Nachweis.tageBis(heute: LocalDate): Int? = ablauf()?.let { heute.daysUntil(it) }

fun Nachweis.status(heute: LocalDate): FristStatus {
    val tage = tageBis(heute) ?: return FristStatus.OHNE_ABLAUF
    return when {
        tage < 0 -> FristStatus.ABGELAUFEN
        tage <= maxOf(erinnerungTage, 7) -> FristStatus.BALD
        else -> FristStatus.GUELTIG
    }
}

/** „Läuft in 12 Tagen ab“, „Seit 3 Tagen abgelaufen“ … */
fun fristText(n: Nachweis, heute: LocalDate): String {
    val tage = n.tageBis(heute) ?: return "Ohne Ablauf"
    return when {
        tage < -1 -> "Seit ${zahlDeutsch(-tage)} Tagen abgelaufen"
        tage == -1 -> "Gestern abgelaufen"
        tage == 0 -> "Läuft heute ab"
        tage == 1 -> "Läuft morgen ab"
        tage <= 60 -> "Läuft in $tage Tagen ab"
        else -> "Gültig bis ${n.ablauf()?.alsDeutsch()}"
    }
}

/** Was bald abläuft zuerst, dann der Rest; ohne Ablauf nach Datum (neueste zuerst). */
fun List<Nachweis>.nachFrist(): List<Nachweis> =
    sortedWith(compareBy<Nachweis> { it.ablauf()?.toString() ?: "9999" }.thenByDescending { it.datum }.thenBy { it.titel.lowercase() })

/** Was Aufmerksamkeit braucht: abgelaufen oder bald fällig. */
fun List<Nachweis>.faellige(heute: LocalDate): List<Nachweis> =
    filter { it.status(heute) == FristStatus.ABGELAUFEN || it.status(heute) == FristStatus.BALD }.nachFrist()

/** Fortbildungsstunden in einem Jahr (nach dem Datum der Fortbildung). */
fun List<Nachweis>.stundenImJahr(jahr: Int): Double =
    sumOf { n -> if (datumAus(n.datum)?.year == jahr) n.stunden ?: 0.0 else 0.0 }

/** Eine geplante Benachrichtigung: [am] in Ortszeit. */
data class FristErinnerung(val id: String, val titel: String, val text: String, val am: LocalDateTime)

private val ERINNERUNG_UM = LocalTime(9, 0)

/** Höchstens so viele Erinnerungen auf einmal planen (das iPhone erlaubt insgesamt 64). */
private const val HOECHSTENS_GEPLANT = 40

/**
 * Alle Erinnerungen [nach] einem Zeitpunkt: [Nachweis.erinnerungTage] vorher, 7 Tage vorher und am
 * letzten Tag, jeweils um 9 Uhr. Mit „keine Erinnerung“ ([Nachweis.OHNE_ERINNERUNG]) gibt es keine.
 */
fun fristErinnerungen(nachweise: List<Nachweis>, nach: LocalDateTime): List<FristErinnerung> =
    nachweise.flatMap { n ->
        val ablauf = n.ablauf() ?: return@flatMap emptyList()
        if (n.erinnerungTage < 0) return@flatMap emptyList()
        setOf(n.erinnerungTage, minOf(7, n.erinnerungTage), 0).map { tage ->
            FristErinnerung(
                id = "${n.id}-$tage",
                titel = when (tage) {
                    0 -> "${n.titel} läuft heute ab"
                    1 -> "${n.titel} läuft morgen ab"
                    else -> "${n.titel} läuft in $tage Tagen ab"
                },
                text = "Gültig bis ${ablauf.alsDeutsch()}. Tippen, um deine Fristen zu sehen.",
                am = LocalDateTime(ablauf.plusTage(-tage), ERINNERUNG_UM),
            )
        }
    }.filter { it.am > nach }.sortedBy { it.am }.take(HOECHSTENS_GEPLANT)
