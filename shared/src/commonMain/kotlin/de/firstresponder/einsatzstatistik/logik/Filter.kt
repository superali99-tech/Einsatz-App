package de.firstresponder.einsatzstatistik.logik

import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.gleichWie

/** Filter für die Einsatzliste und die Statistik. Leere Angaben bedeuten „egal“. */
data class EinsatzFilter(
    /** Zeitraum als ISO-Datum (jeweils einschließlich). */
    val von: String = "",
    val bis: String = "",
    /** Eigenes, Übergabe- oder weiteres Fahrzeug. */
    val fahrzeug: String = "",
    val einsatzart: String = "",
    val stichwort: String = "",
    val ort: String = "",
    val alarmierung: String = "",
    val nurUnvollstaendig: Boolean = false,
    val nurMitNotiz: Boolean = false,
) {
    val aktiv: Boolean get() = this != EinsatzFilter()

    /** Wie viele Bedingungen gesetzt sind (für das Abzeichen am Filter-Knopf). */
    val anzahl: Int
        get() = listOf(
            von.isNotBlank() || bis.isNotBlank(),
            fahrzeug.isNotBlank(),
            einsatzart.isNotBlank(),
            stichwort.isNotBlank(),
            ort.isNotBlank(),
            alarmierung.isNotBlank(),
            nurUnvollstaendig,
            nurMitNotiz,
        ).count { it }

    fun passt(e: Einsatz): Boolean {
        if (von.isNotBlank() && (e.datum.isBlank() || e.datum < von)) return false
        if (bis.isNotBlank() && (e.datum.isBlank() || e.datum > bis)) return false
        if (fahrzeug.isNotBlank() && listOf(e.eigenesFahrzeug, e.uebergabeFahrzeug, e.weiteresFahrzeug).none { it.gleichWie(fahrzeug) }) return false
        if (einsatzart.isNotBlank() && !e.einsatzart.gleichWie(einsatzart)) return false
        if (stichwort.isNotBlank() && !e.stichwort.gleichWie(stichwort)) return false
        if (ort.isNotBlank() && !e.ort.gleichWie(ort)) return false
        if (alarmierung.isNotBlank() && !e.alarmierung.gleichWie(alarmierung)) return false
        if (nurUnvollstaendig && e.fehlendeAngaben().isEmpty()) return false
        if (nurMitNotiz && e.notiz.isBlank()) return false
        return true
    }

    /** Die gesetzten Bedingungen als kurze Texte, z. B. für Chips über der Liste. */
    fun beschreibung(): List<String> = buildList {
        when {
            von.isNotBlank() && bis.isNotBlank() -> add("${datumDeutsch(von)} – ${datumDeutsch(bis)}")
            von.isNotBlank() -> add("ab ${datumDeutsch(von)}")
            bis.isNotBlank() -> add("bis ${datumDeutsch(bis)}")
        }
        if (fahrzeug.isNotBlank()) add(fahrzeug)
        if (einsatzart.isNotBlank()) add(einsatzart)
        if (stichwort.isNotBlank()) add(stichwort)
        if (ort.isNotBlank()) add(ort)
        if (alarmierung.isNotBlank()) add(alarmierung)
        if (nurUnvollstaendig) add("Unvollständig")
        if (nurMitNotiz) add("Mit Notiz")
    }
}

fun List<Einsatz>.gefiltert(f: EinsatzFilter): List<Einsatz> = if (!f.aktiv) this else filter(f::passt)

enum class Sortierung(val titel: String, val nachMonat: Boolean) {
    NEUESTE("Neueste zuerst", true),
    AELTESTE("Älteste zuerst", true),
    NUMMER("Einsatznummer", false),
    DAUER("Längste zuerst", false),
    ;

    fun sortieren(liste: List<Einsatz>): List<Einsatz> = when (this) {
        NEUESTE -> liste.nachZeit(absteigend = true)
        AELTESTE -> liste.nachZeit()
        NUMMER -> liste.map { Triple(it, it.nummer.trim(), it.sortierSchluessel()) }
            .sortedWith(compareBy<Triple<Einsatz, String, String>> { it.second.length }.thenBy { it.second }.thenBy { it.third })
            .map { it.first }
        DAUER -> liste.map { Triple(it, it.gesamtMin() ?: -1, it.sortierSchluessel()) }
            .sortedWith(compareByDescending<Triple<Einsatz, Int, String>> { it.second }.thenByDescending { it.third })
            .map { it.first }
    }

    companion object {
        fun aus(schluessel: String?): Sortierung = entries.firstOrNull { it.name == schluessel } ?: NEUESTE
    }
}

/**
 * Die am häufigsten verwendeten Werte – für „Häufig“ oben in den Auswahllisten. Es zählen die
 * letzten [letzte] Einsätze (Gewohnheiten ändern sich); bei Gleichstand gewinnt der zuletzt benutzte.
 */
fun haeufigste(einsaetze: List<Einsatz>, n: Int = 4, letzte: Int = 300, werte: (Einsatz) -> List<String>): List<String> {
    val zaehler = HashMap<String, IntArray>() // Schlüssel klein geschrieben → [Anzahl, zuletzt]
    val schreibweise = HashMap<String, String>()
    einsaetze.nachZeit(absteigend = true).take(letzte).forEachIndexed { i, e ->
        werte(e).map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { w ->
            val k = w.lowercase()
            val z = zaehler.getOrPut(k) { intArrayOf(0, Int.MAX_VALUE) }
            z[0]++
            if (i < z[1]) {
                z[1] = i
                schreibweise[k] = w
            }
        }
    }
    return zaehler.entries
        .sortedWith(compareByDescending<Map.Entry<String, IntArray>> { it.value[0] }.thenBy { it.value[1] })
        .take(n)
        .map { schreibweise.getValue(it.key) }
}
