package de.firstresponder.einsatzstatistik.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Speicher- und Backup-Format (JSON). Wird für die Datei im App-Speicher und für
 * "Backup speichern / wiederherstellen" verwendet.
 */
object JsonFormat {
    const val VERSION = 1
    const val KENNUNG = "einsatz-app-backup"

    fun schreiben(d: AppDaten, mitKennung: Boolean = true): String {
        val o = JSONObject()
        if (mitKennung) {
            o.put("format", KENNUNG)
            o.put("exportiert", System.currentTimeMillis())
        }
        o.put("version", VERSION)
        o.put("einsaetze", JSONArray().apply { d.einsaetze.forEach { put(einsatzJson(it)) } })
        val listen = JSONObject()
        ListenTyp.entries.forEach { typ ->
            listen.put(typ.schluessel, JSONArray().apply { d.liste(typ).forEach { put(it) } })
        }
        o.put("listen", listen)
        o.put("besatzung", JSONArray().apply {
            d.besatzung.forEach { put(JSONObject().put("name", it.name).put("qualifikation", it.qualifikation)) }
        })
        o.put("stichworte", JSONArray().apply {
            d.stichworte.forEach {
                put(
                    JSONObject()
                        .put("stichwort", it.stichwort)
                        .put("gruppe", it.gruppe)
                        .put("herkunft", it.herkunft)
                        .put("hinweis", it.hinweis)
                )
            }
        })
        return o.toString()
    }

    /** Liest einen Datenbestand. Wirft eine Ausnahme bei ungültigem Inhalt. */
    fun lesen(text: String): AppDaten {
        val o = JSONObject(text)
        require(o.has("einsaetze") && o.has("listen")) { "Keine Einsatz-App-Daten" }
        val einsaetze = o.getJSONArray("einsaetze").let { a ->
            (0 until a.length()).map { einsatzAus(a.getJSONObject(it)) }
        }
        val listenJson = o.getJSONObject("listen")
        val listen = ListenTyp.entries.associateWith { typ ->
            val a = listenJson.optJSONArray(typ.schluessel) ?: JSONArray()
            (0 until a.length()).map { a.optString(it, "") }.filter { it.isNotBlank() }
        }
        val besatzung = (o.optJSONArray("besatzung") ?: JSONArray()).let { a ->
            (0 until a.length()).map {
                val p = a.getJSONObject(it)
                Person(p.str("name"), p.str("qualifikation"))
            }.filter { it.name.isNotBlank() }
        }
        val stichworte = (o.optJSONArray("stichworte") ?: JSONArray()).let { a ->
            (0 until a.length()).map {
                val s = a.getJSONObject(it)
                Stichwort(s.str("stichwort"), s.str("gruppe"), s.str("herkunft"), s.str("hinweis"))
            }.filter { it.stichwort.isNotBlank() }
        }
        return AppDaten(einsaetze, listen, besatzung, stichworte)
    }

    fun istBackup(text: String): Boolean = try {
        val o = JSONObject(text)
        o.optString("format") == KENNUNG || (o.has("einsaetze") && o.has("listen"))
    } catch (_: Exception) {
        false
    }

    fun exportZeitpunkt(text: String): Long? = try {
        JSONObject(text).optLong("exportiert", 0L).takeIf { it > 0 }
    } catch (_: Exception) {
        null
    }

    fun einsatzJson(e: Einsatz): JSONObject = JSONObject().apply {
        put("id", e.id)
        put("nummer", e.nummer)
        put("datum", e.datum)
        put("alarmzeit", e.alarmzeit)
        put("status3", e.status3)
        put("status4", e.status4)
        put("ende", e.ende)
        put("alarmierung", e.alarmierung)
        put("einsatzart", e.einsatzart)
        put("sonderrechte", e.sonderrechte)
        put("geschlecht", e.geschlecht)
        put("altersgruppe", e.altersgruppe)
        put("eigenesFahrzeug", e.eigenesFahrzeug)
        put("uebergabeFahrzeug", e.uebergabeFahrzeug)
        put("weiteresFahrzeug", e.weiteresFahrzeug)
        put("ort", e.ort)
        put("adresse", e.adresse)
        e.kilometer?.let { put("kilometer", it) }
        put("person1", e.person1)
        put("person2", e.person2)
        put("person3", e.person3)
        put("person4", e.person4)
        put("transport", e.transport)
        put("krankenhaus", e.krankenhaus)
        put("rth", e.rth)
        put("stichwort", e.stichwort)
        put("erstellt", e.erstellt)
        put("geaendert", e.geaendert)
    }

    fun einsatzAus(o: JSONObject): Einsatz = Einsatz(
        id = o.str("id").ifBlank { java.util.UUID.randomUUID().toString() },
        nummer = o.str("nummer"),
        datum = o.str("datum"),
        alarmzeit = o.str("alarmzeit"),
        status3 = o.str("status3"),
        status4 = o.str("status4"),
        ende = o.str("ende"),
        alarmierung = o.str("alarmierung"),
        einsatzart = o.str("einsatzart"),
        sonderrechte = o.str("sonderrechte"),
        geschlecht = o.str("geschlecht"),
        altersgruppe = o.str("altersgruppe"),
        eigenesFahrzeug = o.str("eigenesFahrzeug"),
        uebergabeFahrzeug = o.str("uebergabeFahrzeug"),
        weiteresFahrzeug = o.str("weiteresFahrzeug"),
        ort = o.str("ort"),
        adresse = o.str("adresse"),
        kilometer = if (o.has("kilometer") && !o.isNull("kilometer")) {
            o.optDouble("kilometer").takeIf { !it.isNaN() }
        } else {
            null
        },
        person1 = o.str("person1"),
        person2 = o.str("person2"),
        person3 = o.str("person3"),
        person4 = o.str("person4"),
        transport = o.str("transport"),
        krankenhaus = o.str("krankenhaus"),
        rth = o.str("rth"),
        stichwort = o.str("stichwort"),
        erstellt = o.optLong("erstellt", System.currentTimeMillis()),
        geaendert = o.optLong("geaendert", System.currentTimeMillis()),
    )

    private fun JSONObject.str(name: String): String =
        if (!has(name) || isNull(name)) "" else optString(name, "")
}
