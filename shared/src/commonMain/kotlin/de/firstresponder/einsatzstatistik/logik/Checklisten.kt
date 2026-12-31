package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.CheckPunkt
import de.firstresponder.einsatzstatistik.data.Checkliste

/** Fertige Listen zum Übernehmen und Anpassen. */
class ChecklistenVorschlag(val name: String, val beiDienstbeginn: Boolean, val punkte: List<String>)

val CHECKLISTEN_VORSCHLAEGE = listOf(
    ChecklistenVorschlag(
        "Fahrzeugcheck", true,
        listOf(
            "Tank und Kilometerstand", "Licht, Blaulicht und Martinshorn", "Reifen und Schäden außen", "Funkgerät und Melder",
            "Notfallrucksack vollständig", "Sauerstoff: Druck geprüft", "AED: Anzeige in Ordnung, Pads da", "Absaugpumpe geladen",
            "Handschuhe und Masken", "Warnkleidung und Helm",
        ),
    ),
    ChecklistenVorschlag(
        "Nach dem Einsatz", false,
        listOf(
            "Verbrauchtes Material aufgefüllt", "Geräte gereinigt und desinfiziert", "Sauerstoff geprüft", "Müll und Spitzabfall entsorgt",
            "Fahrzeug aufgeräumt", "Einsatz in der App vollständig",
        ),
    ),
    ChecklistenVorschlag(
        "Desinfektion", false,
        listOf(
            "Handschuhe an", "Griffe, Lenkrad und Funk", "Rucksack und Taschen außen", "Trage und Sitze", "AED und Messgeräte",
            "Einwirkzeit abgewartet", "Hände desinfiziert",
        ),
    ),
)

fun ChecklistenVorschlag.alsListe(): Checkliste =
    Checkliste(name = name, punkte = punkte.map { CheckPunkt(it) }, beiDienstbeginn = beiDienstbeginn)

val Checkliste.erledigte: Int get() = punkte.count { it.erledigt }

val Checkliste.allesErledigt: Boolean get() = punkte.isNotEmpty() && punkte.all { it.erledigt }

/** Durchgang beendet: Zeitpunkt merken und alle Haken für das nächste Mal entfernen. */
fun Checkliste.abgeschlossen(jetzt: Long): Checkliste = copy(
    punkte = punkte.map { it.copy(erledigt = false) },
    verlauf = (listOf(jetzt) + verlauf).take(Checkliste.MAX_VERLAUF),
    geaendert = jetzt,
)

/** Listen „bei Dienstbeginn“, die im laufenden Dienst noch nicht abgeschlossen sind. */
fun offeneDienstListen(daten: AppDaten): List<Checkliste> {
    val beginn = daten.laufenderDienst?.beginnZeit()?.alsMillis() ?: return emptyList()
    // Wer den Check kurz vor dem Eintragen des Dienstes gemacht hat, wird nicht noch einmal gefragt.
    val ab = beginn - 60 * 60_000L
    return daten.checklisten.filter { c -> c.beiDienstbeginn && c.punkte.isNotEmpty() && (c.verlauf.firstOrNull() ?: 0L) < ab }
}
