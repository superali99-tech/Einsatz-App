package de.firstresponder.einsatzstatistik.data

import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.logik.neueId
import de.firstresponder.einsatzstatistik.logik.vorlagenWerte
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Speicher- und Backup-Format (JSON). Wird für die Datei im App-Speicher und für
 * "Backup speichern / wiederherstellen" verwendet.
 */
object JsonFormat {
    const val VERSION = 1
    const val KENNUNG = "einsatz-app-backup"

    /**
     * [mitKennung]: Backup (mit Format-Kennung und Zeitpunkt). Der Papierkorb kommt nur in die
     * Datei im App-Speicher ([mitPapierkorb]), nicht in Backups.
     */
    fun schreiben(d: AppDaten, mitKennung: Boolean = true, mitPapierkorb: Boolean = !mitKennung): String = buildJsonObject {
        if (mitKennung) {
            put("format", KENNUNG)
            put("exportiert", jetztMillis())
        }
        put("version", VERSION)
        putJsonArray("einsaetze") { d.einsaetze.forEach { add(einsatzJson(it)) } }
        stammdatenJson(d).forEach { (name, wert) -> put(name, wert) }
        putJsonArray("dienste") { d.dienste.forEach { add(dienstJson(it)) } }
        putJsonArray("vorlagen") { d.vorlagen.forEach { add(vorlageJson(it)) } }
        if (!d.ziele.leer) put("ziele", zieleJson(d.ziele))
        if (mitPapierkorb && d.papierkorb.isNotEmpty()) {
            putJsonArray("papierkorb") {
                d.papierkorb.forEach { g ->
                    add(buildJsonObject { put("geloescht", g.geloescht); put("einsatz", einsatzJson(g.einsatz)) })
                }
            }
        }
    }.toString()

    /** Listen, Besatzung und Stichwörter (ohne Einsätze) – auch für Einladungen. */
    fun stammdatenJson(d: AppDaten): JsonObject = buildJsonObject {
        putJsonObject("listen") {
            ListenTyp.entries.forEach { typ ->
                putJsonArray(typ.schluessel) { d.liste(typ).forEach { add(it) } }
            }
        }
        putJsonArray("besatzung") {
            d.besatzung.forEach { p ->
                add(buildJsonObject { put("name", p.name); put("qualifikation", p.qualifikation) })
            }
        }
        putJsonArray("stichworte") {
            d.stichworte.forEach { s ->
                add(
                    buildJsonObject {
                        put("stichwort", s.stichwort)
                        put("gruppe", s.gruppe)
                        put("herkunft", s.herkunft)
                        put("hinweis", s.hinweis)
                    },
                )
            }
        }
    }

    /** Liest einen Datenbestand. Wirft eine Ausnahme bei ungültigem Inhalt. */
    fun lesen(text: String): AppDaten {
        val o = jsonObjekt(text)
        require(o.containsKey("einsaetze") && o.containsKey("listen")) { "Keine Einsatz-App-Daten" }
        val einsaetze = (o.liste("einsaetze") ?: throw IllegalArgumentException("Einsätze fehlen"))
            .map { einsatzAus(it as? JsonObject ?: throw IllegalArgumentException("Ungültiger Einsatz")) }
        val s = stammdatenLesen(o)
        val dienste = o.liste("dienste").objekte().map { dienstAus(it) }.filter { it.beginn.isNotBlank() }
        val vorlagen = o.liste("vorlagen").objekte().mapNotNull { vorlageAus(it) }
        val papierkorb = o.liste("papierkorb").objekte().mapNotNull { g ->
            g.objekt("einsatz")?.let { Geloescht(einsatzAus(it), g.zahlLong("geloescht", jetztMillis())) }
        }
        return s.copy(
            einsaetze = einsaetze,
            dienste = dienste,
            vorlagen = vorlagen,
            ziele = o.objekt("ziele")?.let(::zieleAus) ?: Ziele(),
            papierkorb = papierkorb,
        )
    }

    fun zieleJson(z: Ziele): JsonObject = buildJsonObject {
        put("stundenMonat", z.stundenMonat)
        put("einsaetzeMonat", z.einsaetzeMonat)
        put("stundenJahr", z.stundenJahr)
        put("einsaetzeJahr", z.einsaetzeJahr)
    }

    fun zieleAus(o: JsonObject): Ziele {
        fun ziel(name: String) = o.zahlInt(name, 0).coerceIn(0, Ziele.HOECHSTENS)
        return Ziele(ziel("stundenMonat"), ziel("einsaetzeMonat"), ziel("stundenJahr"), ziel("einsaetzeJahr"))
    }

    fun vorlageJson(v: Vorlage): JsonObject = buildJsonObject {
        put("id", v.id)
        put("name", v.name)
        put("werte", einsatzJson(v.werte))
    }

    fun vorlageAus(o: JsonObject): Vorlage? {
        val name = o.text("name").trim()
        val werte = o.objekt("werte") ?: return null
        if (name.isEmpty()) return null
        // Nur die Felder, die eine Vorlage haben darf – auch wenn die Datei mehr enthält.
        return Vorlage(o.text("id").ifBlank { neueId() }, name, vorlagenWerte(einsatzAus(werte)))
    }

    /** Liest Listen, Besatzung und Stichwörter aus einem Objekt (Backup oder Einladung). */
    fun stammdatenLesen(o: JsonObject): AppDaten {
        val listenJson = o.objekt("listen") ?: throw IllegalArgumentException("Listen fehlen")
        val listen = ListenTyp.entries.associateWith { typ ->
            listenJson.liste(typ.schluessel).texte().filter { it.isNotBlank() }
        }
        val besatzung = o.liste("besatzung").objekte()
            .map { Person(it.text("name"), it.text("qualifikation")) }
            .filter { it.name.isNotBlank() }
        val stichworte = o.liste("stichworte").objekte()
            .map { Stichwort(it.text("stichwort"), it.text("gruppe"), it.text("herkunft"), it.text("hinweis")) }
            .filter { it.stichwort.isNotBlank() }
        return AppDaten(emptyList(), listen, besatzung, stichworte)
    }

    fun istBackup(text: String): Boolean = try {
        val o = jsonObjekt(text)
        o.text("format") == KENNUNG || (o.containsKey("einsaetze") && o.containsKey("listen"))
    } catch (_: Exception) {
        false
    }

    fun exportZeitpunkt(text: String): Long? = try {
        jsonObjekt(text).zahlLong("exportiert", 0L).takeIf { it > 0 }
    } catch (_: Exception) {
        null
    }

    fun einsatzJson(e: Einsatz): JsonObject = buildJsonObject {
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
        if (e.notiz.isNotEmpty()) put("notiz", e.notiz)
        put("erstellt", e.erstellt)
        put("geaendert", e.geaendert)
    }

    fun einsatzAus(o: JsonObject): Einsatz = Einsatz(
        id = o.text("id").ifBlank { neueId() },
        nummer = o.text("nummer"),
        datum = o.text("datum"),
        alarmzeit = o.text("alarmzeit"),
        status3 = o.text("status3"),
        status4 = o.text("status4"),
        ende = o.text("ende"),
        alarmierung = o.text("alarmierung"),
        einsatzart = o.text("einsatzart"),
        sonderrechte = o.text("sonderrechte"),
        geschlecht = o.text("geschlecht"),
        altersgruppe = o.text("altersgruppe"),
        eigenesFahrzeug = o.text("eigenesFahrzeug"),
        uebergabeFahrzeug = o.text("uebergabeFahrzeug"),
        weiteresFahrzeug = o.text("weiteresFahrzeug"),
        ort = o.text("ort"),
        adresse = o.text("adresse"),
        kilometer = o.zahlDouble("kilometer"),
        person1 = o.text("person1"),
        person2 = o.text("person2"),
        person3 = o.text("person3"),
        person4 = o.text("person4"),
        transport = o.text("transport"),
        krankenhaus = o.text("krankenhaus"),
        rth = o.text("rth"),
        stichwort = o.text("stichwort"),
        notiz = o.text("notiz"),
        erstellt = o.zahlLong("erstellt", jetztMillis()),
        geaendert = o.zahlLong("geaendert", jetztMillis()),
    )

    fun dienstJson(d: Dienst): JsonObject = buildJsonObject {
        put("id", d.id)
        put("beginn", d.beginn)
        put("ende", d.ende)
        put("fahrzeug", d.fahrzeug)
        putJsonArray("besatzung") { d.besatzung.forEach { add(it) } }
        if (d.notiz.isNotEmpty()) put("notiz", d.notiz)
        put("erstellt", d.erstellt)
        put("geaendert", d.geaendert)
    }

    fun dienstAus(o: JsonObject): Dienst = Dienst(
        id = o.text("id").ifBlank { neueId() },
        beginn = o.text("beginn"),
        ende = o.text("ende"),
        fahrzeug = o.text("fahrzeug"),
        besatzung = o.liste("besatzung").texte().filter { it.isNotBlank() },
        notiz = o.text("notiz"),
        erstellt = o.zahlLong("erstellt", jetztMillis()),
        geaendert = o.zahlLong("geaendert", jetztMillis()),
    )
}
