package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil

/** Die Zahlen auf den Kacheln der Startseite. */
data class StartZahlen(
    val einsaetzeMonat: Int,
    val einsaetzeVormonat: Int,
    val einsaetzeJahr: Int,
    /** Einsätze des Vorjahres bis zum gleichen Tag – damit der Vergleich fair ist. */
    val einsaetzeVorjahrBisHeute: Int,
    val dienstMinutenMonat: Long,
    /** Einsätze der letzten 30 Tage, bei denen noch Angaben fehlen. */
    val unvollstaendig: Int,
    val anfahrtMittel: Double?,
    val letzter: Einsatz?,
)

fun startZahlen(daten: AppDaten, jetzt: LocalDateTime): StartZahlen {
    val heute = jetzt.date
    val vormonat = if (heute.monatNummer == 1) heute.year - 1 to 12 else heute.year to heute.monatNummer - 1
    var monat = 0
    var vorher = 0
    var jahr = 0
    var vorjahr = 0
    var offen = 0
    var anfahrtSumme = 0L
    var anfahrtAnzahl = 0
    daten.einsaetze.forEach { e ->
        val d = e.datumWert() ?: return@forEach
        if (d.year == heute.year) {
            jahr++
            if (d.monatNummer == heute.monatNummer) monat++
            e.anfahrtMin()?.let {
                anfahrtSumme += it
                anfahrtAnzahl++
            }
        }
        if (d.year == vormonat.first && d.monatNummer == vormonat.second) vorher++
        if (d.year == heute.year - 1 && d.imJahrBis(heute)) vorjahr++
        if (d.daysUntil(heute) in 0..30 && e.fehlendeAngaben().isNotEmpty()) offen++
    }
    val dienst = daten.dienste.sumOf { d ->
        val b = d.beginnZeit()?.date
        if (b != null && b.year == heute.year && b.monatNummer == heute.monatNummer) d.dauerMin(jetzt) ?: 0L else 0L
    }
    return StartZahlen(
        einsaetzeMonat = monat,
        einsaetzeVormonat = vorher,
        einsaetzeJahr = jahr,
        einsaetzeVorjahrBisHeute = vorjahr,
        dienstMinutenMonat = dienst,
        unvollstaendig = offen,
        anfahrtMittel = if (anfahrtAnzahl == 0) null else anfahrtSumme.toDouble() / anfahrtAnzahl,
        letzter = daten.einsaetze.maxByOrNull { it.sortierSchluessel() },
    )
}

/** Liegt der Tag im Kalenderjahr nicht später als [stichtag]? (Das Jahr selbst zählt nicht.) */
private fun LocalDate.imJahrBis(stichtag: LocalDate): Boolean =
    monatNummer < stichtag.monatNummer || (monatNummer == stichtag.monatNummer && day <= stichtag.day)

/** Filter „dieser Monat“ für die Einsatzliste. */
fun monatsFilter(heute: LocalDate): EinsatzFilter {
    val erster = LocalDate(heute.year, heute.monatNummer, 1)
    val naechster = if (heute.monatNummer == 12) LocalDate(heute.year + 1, 1, 1) else LocalDate(heute.year, heute.monatNummer + 1, 1)
    return EinsatzFilter(von = erster.alsIso(), bis = naechster.plusTage(-1).alsIso())
}
