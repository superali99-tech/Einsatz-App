package de.firstresponder.einsatzstatistik.update

import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import kotlin.math.ceil

/** Schritte eines Updates in der App. */
enum class UpdateSchritt(val titel: String) { LADEN("Laden"), PRUEFEN("Prüfen"), INSTALLIEREN("Installieren") }

/** Was der Update-Balken zeigt. [anteil]: 0..1, null = noch keine Verbindung. */
data class Ladeanzeige(
    val schritt: UpdateSchritt,
    val anteil: Float?,
    val titel: String,
    /** „4,1 von 9,8 MB · noch etwa 10 Sekunden“ */
    val detail: String,
) {
    val prozent: String get() = anteil?.let { "${(it * 100).toInt()} %" }.orEmpty()
}

/**
 * Restzeit in Sekunden aus dem bisherigen Tempo; null, solange sich das noch nicht sagen lässt.
 * [seitMs]: Zeit seit dem Anfang des Ladens.
 */
fun restSekunden(anteil: Float, seitMs: Long): Int? =
    if (seitMs < 1_000L || anteil < 0.03f || anteil >= 1f) null else ceil(seitMs * (1.0 - anteil) / anteil / 1000.0).toInt()

/** Grob gerundet, damit die Zahl nicht ständig springt. */
fun restText(sekunden: Int): String = when {
    sekunden <= 5 -> "gleich fertig"
    sekunden <= 55 -> "noch etwa ${(sekunden + 4) / 5 * 5} Sekunden"
    sekunden <= 90 -> "noch etwa 1 Minute"
    else -> "noch etwa ${(sekunden + 30) / 60} Minuten"
}

private fun mb(bytes: Double): String = zahlDeutsch(bytes / 1_000_000.0, 1)

fun ladeanzeige(anteil: Float?, groesse: Long?, restSekunden: Int?): Ladeanzeige = when {
    anteil == null -> Ladeanzeige(UpdateSchritt.LADEN, null, "Verbindung wird aufgebaut …", "Einen Moment")
    anteil >= 1f -> Ladeanzeige(UpdateSchritt.PRUEFEN, 1f, "Wird geprüft …", "Die App prüft, ob die Datei echt und vollständig ist")
    else -> Ladeanzeige(
        UpdateSchritt.LADEN,
        anteil.coerceAtLeast(0f),
        "Wird geladen …",
        listOfNotNull(
            groesse?.takeIf { it > 0 }?.let { "${mb(it.toDouble() * anteil)} von ${mb(it.toDouble())} MB" },
            restSekunden?.let { restText(it) },
        ).joinToString(" · "),
    )
}
