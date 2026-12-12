package de.firstresponder.einsatzstatistik.data

import de.firstresponder.einsatzstatistik.logik.jetztMillis
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Einladung für Kollegen: die eigenen Stammdaten (Fahrzeuge, Orte, Krankenhäuser,
 * Stichwörter, auf Wunsch die Besatzung) – niemals Einsätze.
 */
data class Einladung(
    val von: String,
    val erstellt: Long,
    val daten: AppDaten,
) {
    val anzahlListen: Int get() = ListenTyp.entries.sumOf { daten.liste(it).size }

    companion object {
        const val KENNUNG = "einsatz-app-einladung"
        const val DATEINAME = "Einladung-Einsatz-App.json"

        fun schreiben(von: String, d: AppDaten, mitBesatzung: Boolean): String {
            val stamm = JsonFormat.stammdatenJson(if (mitBesatzung) d else d.copy(besatzung = emptyList()))
            return buildJsonObject {
                put("format", KENNUNG)
                put("version", 1)
                put("von", von)
                put("erstellt", jetztMillis())
                stamm.forEach { (name, wert) -> put(name, wert) }
            }.toString()
        }

        fun istEinladung(text: String): Boolean = try {
            jsonObjekt(text).text("format") == KENNUNG
        } catch (_: Exception) {
            false
        }

        /** Liest eine Einladung; null, wenn der Text keine ist. */
        fun lesen(text: String): Einladung? = try {
            val o: JsonObject = jsonObjekt(text)
            if (o.text("format") != KENNUNG) {
                null
            } else {
                Einladung(o.text("von"), o.zahlLong("erstellt", 0L), JsonFormat.stammdatenLesen(o))
            }
        } catch (_: Exception) {
            null
        }

        /** Fügt die Stammdaten der Einladung zu [d] hinzu (ohne Doppelte); Einsätze bleiben. */
        fun zusammenfuehren(d: AppDaten, e: AppDaten): AppDaten {
            var neu = d
            ListenTyp.entries.forEach { typ ->
                val liste = neu.liste(typ).toMutableList()
                e.liste(typ).forEach { if (!liste.enthaeltWert(it)) liste += it }
                neu = neu.mitListe(typ, liste)
            }
            val besatzung = neu.besatzung.toMutableList()
            e.besatzung.forEach { p ->
                val i = besatzung.indexOfFirst { it.name.gleichWie(p.name) }
                if (i < 0) {
                    besatzung += p
                } else if (besatzung[i].qualifikation.isBlank() && p.qualifikation.isNotBlank()) {
                    besatzung[i] = besatzung[i].copy(qualifikation = p.qualifikation)
                }
            }
            val stichworte = neu.stichworte.toMutableList()
            e.stichworte.forEach { s -> if (stichworte.none { it.stichwort.gleichWie(s.stichwort) }) stichworte += s }
            return neu.copy(besatzung = besatzung, stichworte = stichworte)
        }

        /**
         * Ersetzt die Stammdaten von [d] durch die der Einladung; Einsätze bleiben. Enthält die Einladung
         * keine Besatzung (nicht mitgeschickt), bleibt die eigene.
         */
        fun ersetzen(d: AppDaten, e: AppDaten): AppDaten = d.copy(
            listen = e.listen,
            besatzung = e.besatzung.ifEmpty { d.besatzung },
            stichworte = e.stichworte,
        )
    }
}
