package de.firstresponder.einsatzstatistik.data

/** Was sich in einer Version geändert hat ("Was ist neu"). Neueste Version zuerst. */
data class Neuigkeit(val version: String, val punkte: List<String>)

val NEUIGKEITEN = listOf(
    Neuigkeit(
        "1.1.0",
        listOf(
            "Benachrichtigung während des Einsatzes: Datum, Alarmzeit, Fahrzeug und mitlaufende Dauer. " +
                "Status 3, Status 4 und Einsatzende lassen sich direkt dort antippen.",
            "Nach dem Einsatzende zeigt die Benachrichtigung „von … bis …“, bis der Einsatz gespeichert ist.",
            "Ein laufender Einsatz wartet im Hintergrund, während du die App weiter benutzt.",
            "Das Fahrzeug vom letzten Einsatz ist bei neuen Einsätzen schon ausgewählt.",
            "Neue Versionen werden in der App angezeigt (unter „Mehr“ abschaltbar).",
            "Lebendigere Bedienung: wackelnde Symbole in der unteren Leiste, weiche Übergänge, wachsende Diagramme.",
        ),
    ),
    Neuigkeit(
        "1.0.0",
        listOf("Erste Version: Einsätze erfassen, Statistik, Stammdaten, Excel-Austausch und Backup."),
    ),
)
