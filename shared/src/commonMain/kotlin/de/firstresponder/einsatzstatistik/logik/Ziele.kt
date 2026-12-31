package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/** Stand eines Ziels: [ist] von [ziel], z. B. 12,5 von 40 Dienststunden im Dezember. */
data class ZielStand(
    val titel: String,
    val zeitraum: String,
    val ist: Double,
    val ziel: Int,
    val stunden: Boolean,
    /** Tage, die im Zeitraum noch bleiben (heute mitgezählt). */
    val tageUebrig: Int,
) {
    val anteil: Float get() = (ist / ziel).toFloat().coerceIn(0f, 1f)
    val geschafft: Boolean get() = ist >= ziel
    val istText: String get() = zahlDeutsch(ist, if (stunden) 1 else 0)

    /** „Noch 27,5 Stunden in 22 Tagen“ */
    val rest: String
        get() {
            if (geschafft) return "Geschafft!"
            val fehlt = ziel - ist
            val was = if (stunden) "${zahlDeutsch(fehlt, 1)} ${if (fehlt == 1.0) "Stunde" else "Stunden"}" else "${fehlt.toInt()} ${if (fehlt.toInt() == 1) "Einsatz" else "Einsätze"}"
            return "Noch $was in $tageUebrig ${if (tageUebrig == 1) "Tag" else "Tagen"}"
        }
}

/** Alle gesetzten Ziele mit dem Stand von heute. */
fun zielStaende(daten: AppDaten, jetzt: LocalDateTime): List<ZielStand> {
    val z = daten.ziele
    if (z.leer) return emptyList()
    val heute = jetzt.date
    val monat = "im ${MONATE[heute.monatNummer - 1]}"
    val jahr = "im Jahr ${heute.year}"
    fun imMonat(d: LocalDate) = d.year == heute.year && d.monatNummer == heute.monatNummer
    val naechsterMonat = if (heute.monatNummer == 12) LocalDate(heute.year + 1, 1, 1) else LocalDate(heute.year, heute.monatNummer + 1, 1)
    val restMonat = heute.daysUntil(naechsterMonat)
    val restJahr = heute.daysUntil(LocalDate(heute.year + 1, 1, 1))
    fun stunden(passt: (LocalDate) -> Boolean) = daten.dienste
        .sumOf { d -> if (d.beginnZeit()?.date?.let(passt) == true) (d.dauerMin(jetzt) ?: 0L).coerceAtLeast(0L) else 0L } / 60.0
    fun einsaetze(passt: (LocalDate) -> Boolean) = daten.einsaetze.count { it.datumWert()?.let(passt) == true }.toDouble()
    return buildList {
        if (z.stundenMonat > 0) add(ZielStand("Dienststunden", monat, stunden(::imMonat), z.stundenMonat, true, restMonat))
        if (z.einsaetzeMonat > 0) add(ZielStand("Einsätze", monat, einsaetze(::imMonat), z.einsaetzeMonat, false, restMonat))
        if (z.stundenJahr > 0) add(ZielStand("Dienststunden", jahr, stunden { it.year == heute.year }, z.stundenJahr, true, restJahr))
        if (z.einsaetzeJahr > 0) add(ZielStand("Einsätze", jahr, einsaetze { it.year == heute.year }, z.einsaetzeJahr, false, restJahr))
    }
}
