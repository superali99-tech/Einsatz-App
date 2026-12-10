package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.Entwurf
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** Knöpfe in der Benachrichtigung eines laufenden Einsatzes. */
enum class EinsatzAktion(val schluessel: String, val titel: String) {
    STATUS3("status3", "Status 3"),
    STATUS4("status4", "Status 4"),
    ENDE("ende", "Einsatzende"),
    ;

    companion object {
        fun aus(schluessel: String?): EinsatzAktion? = entries.firstOrNull { it.schluessel == schluessel }
    }
}

/** Inhalt der Benachrichtigung – ohne Android-Bezug, damit er sich testen lässt. */
data class EinsatzMeldung(
    val beendet: Boolean,
    val titel: String,
    val text: String,
    /** Ausgeklappte Ansicht, eine Zeile je Eintrag. */
    val zeilen: List<String>,
    /** Fassung für den Sperrbildschirm – ohne Stichwort. */
    val oeffentlicherTitel: String,
    val oeffentlicherText: String,
    /** Alarmzeitpunkt für die mitlaufende Uhr (nur solange der Einsatz läuft). */
    val beginnMillis: Long?,
    val aktionen: List<EinsatzAktion>,
)

/** Benachrichtigung zum Entwurf, oder null, wenn keine angezeigt werden soll. */
fun einsatzMeldung(entwurf: Entwurf?, zone: TimeZone = TimeZone.currentSystemDefault()): EinsatzMeldung? {
    if (entwurf == null || !entwurf.neu || !entwurf.laufend) return null
    val e = entwurf.einsatz
    val datum = e.datumWert()
    val alarm = zeitAus(e.alarmzeit)
    val fahrzeug = e.eigenesFahrzeug.trim().ifEmpty { null }
    val thema = e.stichwort.trim().ifEmpty { e.alarmierung.trim() }.ifEmpty { null }
    val tag = datum?.let { "${WOCHENTAGE[it.wochentagNummer - 1]}, ${datumDeutsch(e.datum)}" }
    val tagKurz = datum?.let { "${WOCHENTAGE_KURZ[it.wochentagNummer - 1]} ${datumDeutsch(e.datum)}" }
    val fahrzeugZeile = "Fahrzeug: " + (fahrzeug ?: "noch nicht gewählt")

    if (e.ende.isBlank()) {
        val seit = alarm?.let { "Seit ${it.alsText()}" }
        return EinsatzMeldung(
            beendet = false,
            titel = "Einsatz läuft" + (thema?.let { " · $it" } ?: ""),
            text = listOfNotNull(seit, fahrzeug ?: "Fahrzeug noch offen").joinToString(" · "),
            zeilen = listOfNotNull(
                tag,
                "Alarm ${strich(e.alarmzeit)} · Status 3 ${strich(e.status3)} · Status 4 ${strich(e.status4)}",
                fahrzeugZeile,
            ),
            oeffentlicherTitel = "Einsatz läuft",
            oeffentlicherText = listOfNotNull(seit, fahrzeug).joinToString(" · ").ifEmpty { "Zum Anzeigen entsperren" },
            beginnMillis = if (datum != null && alarm != null) {
                LocalDateTime(datum, alarm).toInstant(zone).toEpochMilliseconds()
            } else {
                null
            },
            aktionen = buildList {
                if (e.status3.isBlank()) add(EinsatzAktion.STATUS3)
                if (e.status4.isBlank()) add(EinsatzAktion.STATUS4)
                add(EinsatzAktion.ENDE)
            },
        )
    }

    val dauer = e.gesamtMin()
    val spanne = "${strich(e.alarmzeit)}–${e.ende.trim()}"
    return EinsatzMeldung(
        beendet = true,
        titel = "Einsatz beendet" + (dauer?.let { " · $it min" } ?: ""),
        text = listOfNotNull(tagKurz, spanne, fahrzeug).joinToString(" · "),
        zeilen = listOfNotNull(
            tag,
            "Von ${strich(e.alarmzeit)} bis ${e.ende.trim()}" + (dauer?.let { " ($it min)" } ?: ""),
            fahrzeugZeile,
            "Noch nicht gespeichert – antippen zum Abschließen",
        ),
        oeffentlicherTitel = "Einsatz beendet",
        oeffentlicherText = listOfNotNull(tagKurz, spanne).joinToString(" · "),
        beginnMillis = null,
        aktionen = emptyList(),
    )
}

private fun strich(zeit: String): String = zeit.trim().ifEmpty { "–" }

/**
 * Knopf aus der Benachrichtigung: setzt die aktuelle Uhrzeit – nur wenn der Einsatz läuft
 * und das Feld noch leer ist (ein zweites Antippen überschreibt nichts).
 */
fun aktionAnwenden(entwurf: Entwurf, aktion: EinsatzAktion, jetzt: LocalTime): Entwurf {
    if (!entwurf.laufend) return entwurf
    val t = jetzt.alsText()
    val e = entwurf.einsatz
    val neu = when (aktion) {
        EinsatzAktion.STATUS3 -> if (e.status3.isBlank()) e.copy(status3 = t) else e
        EinsatzAktion.STATUS4 -> if (e.status4.isBlank()) e.copy(status4 = t) else e
        EinsatzAktion.ENDE -> if (e.ende.isBlank()) e.copy(ende = t) else e
    }
    return if (neu == e) entwurf else entwurf.copy(einsatz = neu)
}
