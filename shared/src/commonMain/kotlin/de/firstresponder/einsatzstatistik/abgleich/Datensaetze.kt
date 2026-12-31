package de.firstresponder.einsatzstatistik.abgleich

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Geloescht
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.data.liste
import de.firstresponder.einsatzstatistik.data.objekte
import de.firstresponder.einsatzstatistik.data.text
import de.firstresponder.einsatzstatistik.data.texte
import de.firstresponder.einsatzstatistik.data.zahlLong
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Ein Datensatz, wie er auf dem Handy vorliegt: [daten] in der Form der App, [geloescht] > 0 =
 * im Papierkorb (nur Einsätze).
 */
class Satz(val daten: JsonObject, val geloescht: Long = 0L) {
    /** Ändert sich, sobald sich am Inhalt oder am Löschzeitpunkt etwas ändert. */
    val pruefsumme: String by lazy { pruefsumme("$geloescht\n$daten") }
}

/** Prüfsumme für „gibt es auf dem Handy nicht (mehr)“. */
const val ABWESEND = "-"

/**
 * Zerlegt den Datenbestand in einzelne Datensätze mit festem Schlüssel – so, wie sie der Server
 * speichert: „einsatz:<id>“, „dienst:<id>“, „vorlage:<id>“, „checkliste:<id>“, „nachweis:<id>“,
 * „liste:<drk|hlr|…>“, „besatzung“, „stichworte“ und „ziele“ – und setzt Datensätze vom Server wieder in den Datenbestand ein.
 */
object Datensaetze {
    const val BESATZUNG = "besatzung"
    const val STICHWORTE = "stichworte"
    const val ZIELE = "ziele"
    private const val EINSATZ = "einsatz:"
    private const val DIENST = "dienst:"
    private const val VORLAGE = "vorlage:"
    private const val CHECKLISTE = "checkliste:"
    private const val NACHWEIS = "nachweis:"
    private const val LISTE = "liste:"

    fun einsatz(id: String) = EINSATZ + id
    fun dienst(id: String) = DIENST + id
    fun vorlage(id: String) = VORLAGE + id
    fun checkliste(id: String) = CHECKLISTE + id
    fun nachweis(id: String) = NACHWEIS + id
    fun liste(typ: ListenTyp) = LISTE + typ.schluessel

    /** Listen, Besatzung, Stichwörter und Ziele: Hier führt die App beide Seiten zusammen. */
    fun zusammenfuehrbar(schluessel: String): Boolean =
        schluessel.startsWith(LISTE) || schluessel == BESATZUNG || schluessel == STICHWORTE || schluessel == ZIELE

    private val EINZELN = listOf(EINSATZ, DIENST, VORLAGE, CHECKLISTE, NACHWEIS)

    /** Nur einzelne Einträge (Einsätze, Dienste, Vorlagen, Checklisten, Nachweise) können gelöscht werden. */
    fun loeschbar(schluessel: String): Boolean = EINZELN.any { schluessel.startsWith(it) }

    /** Eigener Änderungszeitpunkt des Datensatzes (alle einzelnen Einträge außer Vorlagen), sonst null. */
    fun eigeneZeit(schluessel: String, s: Satz): Long? =
        if (loeschbar(schluessel) && !schluessel.startsWith(VORLAGE)) s.daten.zahlLong("geaendert", 0L).takeIf { it > 0 } else null

    /** Alle Datensätze des Datenbestands. */
    fun alle(d: AppDaten): Map<String, Satz> {
        val m = LinkedHashMap<String, Satz>(d.einsaetze.size + d.papierkorb.size + d.dienste.size + d.vorlagen.size + 16)
        for (g in d.papierkorb) m[einsatz(g.einsatz.id)] = Satz(JsonFormat.einsatzJson(g.einsatz), g.geloescht.coerceAtLeast(1L))
        // Ein Einsatz, der (z. B. nach einem Backup) zugleich im Papierkorb liegt, gilt als vorhanden.
        for (e in d.einsaetze) m[einsatz(e.id)] = Satz(JsonFormat.einsatzJson(e))
        for (x in d.dienste) m[dienst(x.id)] = Satz(JsonFormat.dienstJson(x))
        for (v in d.vorlagen) m[vorlage(v.id)] = Satz(JsonFormat.vorlageJson(v))
        for (c in d.checklisten) m[checkliste(c.id)] = Satz(JsonFormat.checklisteJson(c))
        for (n in d.nachweise) m[nachweis(n.id)] = Satz(JsonFormat.nachweisJson(n))
        stammdatenSaetze(d, m)
        return m
    }

    /** Nur die Datensätze zu [schluessel] (für das Übernehmen vom Server; fehlt einer, gibt es ihn hier nicht). */
    fun auswahl(d: AppDaten, schluessel: Collection<String>): Map<String, Satz> {
        val ids = schluessel.toHashSet()
        val m = HashMap<String, Satz>()
        for (g in d.papierkorb) einsatz(g.einsatz.id).let { if (it in ids) m[it] = Satz(JsonFormat.einsatzJson(g.einsatz), g.geloescht.coerceAtLeast(1L)) }
        for (e in d.einsaetze) einsatz(e.id).let { if (it in ids) m[it] = Satz(JsonFormat.einsatzJson(e)) }
        for (x in d.dienste) dienst(x.id).let { if (it in ids) m[it] = Satz(JsonFormat.dienstJson(x)) }
        for (v in d.vorlagen) vorlage(v.id).let { if (it in ids) m[it] = Satz(JsonFormat.vorlageJson(v)) }
        for (c in d.checklisten) checkliste(c.id).let { if (it in ids) m[it] = Satz(JsonFormat.checklisteJson(c)) }
        for (n in d.nachweise) nachweis(n.id).let { if (it in ids) m[it] = Satz(JsonFormat.nachweisJson(n)) }
        if (ids.any { zusammenfuehrbar(it) }) {
            val stamm = LinkedHashMap<String, Satz>()
            stammdatenSaetze(d, stamm)
            for ((k, s) in stamm) if (k in ids) m[k] = s
        }
        return m
    }

    private fun stammdatenSaetze(d: AppDaten, m: MutableMap<String, Satz>) {
        for (typ in ListenTyp.entries) m[liste(typ)] = Satz(listeJson(d.liste(typ)))
        m[BESATZUNG] = Satz(besatzungJson(d.besatzung))
        m[STICHWORTE] = Satz(stichworteJson(d.stichworte))
        m[ZIELE] = Satz(JsonFormat.zieleJson(d.ziele))
    }

    fun listeJson(werte: List<String>): JsonObject = buildJsonObject { putJsonArray("werte") { werte.forEach { add(it) } } }

    fun besatzungJson(personen: List<Person>): JsonObject = buildJsonObject {
        putJsonArray("personen") {
            personen.forEach { p -> add(buildJsonObject { put("name", p.name); put("qualifikation", p.qualifikation) }) }
        }
    }

    fun stichworteJson(stichworte: List<Stichwort>): JsonObject = buildJsonObject {
        putJsonArray("stichworte") {
            stichworte.forEach { s ->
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

    fun listeAus(o: JsonObject): List<String> = o.liste("werte").texte().filter { it.isNotBlank() }

    fun besatzungAus(o: JsonObject): List<Person> =
        o.liste("personen").objekte().map { Person(it.text("name"), it.text("qualifikation")) }.filter { it.name.isNotBlank() }

    fun stichworteAus(o: JsonObject): List<Stichwort> =
        o.liste("stichworte").objekte()
            .map { Stichwort(it.text("stichwort"), it.text("gruppe"), it.text("herkunft"), it.text("hinweis")) }
            .filter { it.stichwort.isNotBlank() }

    /**
     * Bringt einen Datensatz vom Server in die Form der App – genau so, wie er nach dem Übernehmen
     * im Datenbestand steht. null = gibt es auf dem Handy nicht (gelöscht oder unbrauchbar).
     */
    fun ausServer(schluessel: String, daten: JsonObject?, geloescht: Long): Satz? {
        if (daten == null) return null
        return when {
            schluessel.startsWith(EINSATZ) -> {
                val e = JsonFormat.einsatzAus(daten).copy(id = schluessel.removePrefix(EINSATZ))
                Satz(JsonFormat.einsatzJson(e), geloescht.coerceAtLeast(0L))
            }
            geloescht > 0 -> null
            schluessel.startsWith(DIENST) -> {
                val x = JsonFormat.dienstAus(daten).copy(id = schluessel.removePrefix(DIENST))
                if (x.beginn.isBlank()) null else Satz(JsonFormat.dienstJson(x))
            }
            schluessel.startsWith(VORLAGE) -> {
                val v = JsonFormat.vorlageAus(daten)?.copy(id = schluessel.removePrefix(VORLAGE)) ?: return null
                Satz(JsonFormat.vorlageJson(v))
            }
            schluessel.startsWith(CHECKLISTE) ->
                JsonFormat.checklisteAus(daten)?.copy(id = schluessel.removePrefix(CHECKLISTE))?.let { Satz(JsonFormat.checklisteJson(it)) }
            schluessel.startsWith(NACHWEIS) ->
                JsonFormat.nachweisAus(daten)?.copy(id = schluessel.removePrefix(NACHWEIS))?.let { Satz(JsonFormat.nachweisJson(it)) }
            schluessel.startsWith(LISTE) ->
                if (ListenTyp.ausSchluessel(schluessel.removePrefix(LISTE)) == null) null else Satz(listeJson(listeAus(daten)))
            schluessel == BESATZUNG -> Satz(besatzungJson(besatzungAus(daten)))
            schluessel == STICHWORTE -> Satz(stichworteJson(stichworteAus(daten)))
            schluessel == ZIELE -> Satz(JsonFormat.zieleJson(JsonFormat.zieleAus(daten)))
            else -> null
        }
    }

    /**
     * Setzt Datensätze in den Datenbestand ein: Wert null = entfernen. Die Reihenfolge der übrigen
     * Einträge bleibt; neue kommen ans Ende.
     */
    fun uebernehmen(d: AppDaten, saetze: Map<String, Satz?>): AppDaten {
        if (saetze.isEmpty()) return d
        val einsaetze = HashMap<String, Satz?>()
        val dienste = HashMap<String, Satz?>()
        val vorlagen = HashMap<String, Satz?>()
        val checklisten = HashMap<String, Satz?>()
        val nachweise = HashMap<String, Satz?>()
        var listen = d.listen
        var besatzung = d.besatzung
        var stichworte = d.stichworte
        var ziele = d.ziele
        for ((k, s) in saetze) {
            when {
                k.startsWith(EINSATZ) -> einsaetze[k.removePrefix(EINSATZ)] = s
                k.startsWith(DIENST) -> dienste[k.removePrefix(DIENST)] = s
                k.startsWith(VORLAGE) -> vorlagen[k.removePrefix(VORLAGE)] = s
                k.startsWith(CHECKLISTE) -> checklisten[k.removePrefix(CHECKLISTE)] = s
                k.startsWith(NACHWEIS) -> nachweise[k.removePrefix(NACHWEIS)] = s
                k.startsWith(LISTE) -> {
                    val typ = ListenTyp.ausSchluessel(k.removePrefix(LISTE)) ?: continue
                    if (s != null) listen = listen.toMutableMap().apply { put(typ, listeAus(s.daten)) }
                }
                k == BESATZUNG -> if (s != null) besatzung = besatzungAus(s.daten)
                k == STICHWORTE -> if (s != null) stichworte = stichworteAus(s.daten)
                k == ZIELE -> if (s != null) ziele = JsonFormat.zieleAus(s.daten)
            }
        }
        val aktiv = { s: Satz? -> s != null && s.geloescht == 0L }
        val neueEinsaetze = ersetzen(d.einsaetze, einsaetze, { it.id }) { id, s ->
            if (aktiv(s)) JsonFormat.einsatzAus(s!!.daten).copy(id = id) else null
        }
        val papierkorb = ArrayList<Geloescht>(d.papierkorb.size)
        for (g in d.papierkorb) if (g.einsatz.id !in einsaetze) papierkorb += g
        for ((id, s) in einsaetze) {
            if (s != null && s.geloescht > 0) papierkorb += Geloescht(JsonFormat.einsatzAus(s.daten).copy(id = id), s.geloescht)
        }
        val neueDienste = ersetzen(d.dienste, dienste, { it.id }) { id, s ->
            s?.let { JsonFormat.dienstAus(it.daten).copy(id = id) }
        }
        val neueVorlagen = ersetzen(d.vorlagen, vorlagen, { it.id }) { id, s ->
            s?.let { JsonFormat.vorlageAus(it.daten)?.copy(id = id) }
        }
        return d.copy(
            einsaetze = neueEinsaetze,
            papierkorb = papierkorb,
            dienste = neueDienste,
            vorlagen = neueVorlagen,
            checklisten = ersetzen(d.checklisten, checklisten, { it.id }) { id, s -> s?.let { JsonFormat.checklisteAus(it.daten)?.copy(id = id) } },
            nachweise = ersetzen(d.nachweise, nachweise, { it.id }) { id, s -> s?.let { JsonFormat.nachweisAus(it.daten)?.copy(id = id) } },
            listen = listen,
            besatzung = besatzung,
            stichworte = stichworte,
            ziele = ziele,
        )
    }

    /** Ersetzt oder entfernt Einträge mit bekannter ID und hängt neue hinten an. */
    private fun <T> ersetzen(
        alt: List<T>,
        aenderungen: Map<String, Satz?>,
        id: (T) -> String,
        neu: (String, Satz?) -> T?,
    ): List<T> {
        if (aenderungen.isEmpty()) return alt
        val ergebnis = ArrayList<T>(alt.size + aenderungen.size)
        val erledigt = HashSet<String>()
        for (x in alt) {
            val i = id(x)
            if (i in aenderungen) {
                if (erledigt.add(i)) neu(i, aenderungen[i])?.let { ergebnis += it }
            } else {
                ergebnis += x
            }
        }
        for ((i, s) in aenderungen) if (i !in erledigt) neu(i, s)?.let { ergebnis += it }
        return ergebnis
    }
}

/** 64-Bit-FNV-1a über den Text, als Hex-Zahl – nur zum Erkennen von Änderungen, nicht zum Schutz. */
fun pruefsumme(text: String): String {
    var h = -0x340d631b7bdddcdbL // 0xcbf29ce484222325
    for (c in text) {
        h = h xor c.code.toLong()
        h *= 0x100000001b3L
    }
    return h.toULong().toString(16)
}
