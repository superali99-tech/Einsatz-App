package de.firstresponder.einsatzstatistik.data

import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.logik.neueId
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Einsätze an die Besatzung schicken: Wer mitgefahren ist, übernimmt sie mit einem Tipp und muss
 * nichts abtippen. Adresse, Notiz und Material bleiben auf dem eigenen Handy.
 */
data class EinsatzPaket(
    val von: String,
    val gesendet: Long,
    val einsaetze: List<Einsatz>,
    /** Die Personen aus den Einsätzen mit ihrer Qualifikation. */
    val besatzung: List<Person>,
) {
    companion object {
        const val KENNUNG = "einsatz-app-einsaetze"
        const val VERSION = 1

        /** Was nie mitgeschickt wird. */
        private val PRIVAT = setOf("id", "adresse", "notiz", "material", "erstellt", "geaendert")

        fun dateiname(einsaetze: List<Einsatz>): String {
            val einzeln = einsaetze.singleOrNull()?.nummer?.trim()?.replace(Regex("[^A-Za-z0-9_-]"), "")
            return if (!einzeln.isNullOrEmpty()) "Einsatz-$einzeln.json" else "Einsaetze-${einsaetze.size}.json"
        }

        fun schreiben(von: String, einsaetze: List<Einsatz>, d: AppDaten, jetzt: Long = jetztMillis()): String {
            val quali = d.qualifikationen()
            val namen = einsaetze.flatMap { it.personen }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            return buildJsonObject {
                put("format", KENNUNG)
                put("version", VERSION)
                put("von", von)
                put("gesendet", jetzt)
                putJsonArray("einsaetze") {
                    einsaetze.forEach { e -> add(JsonObject(JsonFormat.einsatzJson(e).filterKeys { it !in PRIVAT })) }
                }
                putJsonArray("besatzung") {
                    namen.forEach { n ->
                        add(buildJsonObject { put("name", n); put("qualifikation", quali[n].orEmpty()) })
                    }
                }
            }.toString()
        }

        fun istPaket(text: String): Boolean = try {
            jsonObjekt(text).text("format") == KENNUNG
        } catch (_: Exception) {
            false
        }

        /** Liest das Paket. Jeder Einsatz bekommt eine neue Kennung; Adresse und Notiz bleiben leer. */
        fun lesen(text: String, jetzt: Long = jetztMillis()): EinsatzPaket {
            val o = jsonObjekt(text)
            require(o.text("format") == KENNUNG) { "Keine Einsatz-Datei" }
            require(o.zahlInt("version", 1) <= VERSION) { "Die Datei stammt aus einer neueren App-Version – bitte erst die App aktualisieren." }
            val einsaetze = o.liste("einsaetze").objekte().map { j ->
                JsonFormat.einsatzAus(j).copy(id = neueId(), adresse = "", notiz = "", material = emptyList(), erstellt = jetzt, geaendert = jetzt)
            }
            val besatzung = o.liste("besatzung").objekte()
                .map { Person(it.text("name").trim(), it.text("qualifikation").trim()) }
                .filter { it.name.isNotEmpty() }
            return EinsatzPaket(o.text("von").trim(), o.zahlLong("gesendet", 0L), einsaetze, besatzung)
        }
    }
}
