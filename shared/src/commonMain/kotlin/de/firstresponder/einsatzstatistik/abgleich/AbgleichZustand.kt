package de.firstresponder.einsatzstatistik.abgleich

import de.firstresponder.einsatzstatistik.data.Schreiber
import de.firstresponder.einsatzstatistik.data.dateiAtomarSchreiben
import de.firstresponder.einsatzstatistik.data.jsonObjekt
import de.firstresponder.einsatzstatistik.data.objekt
import de.firstresponder.einsatzstatistik.data.text
import de.firstresponder.einsatzstatistik.data.zahlLong
import de.firstresponder.einsatzstatistik.plattform.DATEISYSTEM
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okio.FileSystem
import okio.Path

/** Zugang zum eigenen Konto auf dem Server. */
data class CloudZugang(val server: String, val konto: String, val token: String)

/**
 * Was die App zuletzt vom Server kannte: [version] auf dem Server, [pruefsumme] des Datensatzes in
 * der Form der App ([ABWESEND] = gelöscht), [geloescht] wie auf dem Server und – nur für Listen,
 * Besatzung und Stichwörter – der [inhalt] zum Zusammenführen.
 */
data class Basis(val version: Long, val pruefsumme: String, val geloescht: Long = 0L, val inhalt: JsonObject? = null)

/** Eine Änderung hier, die noch nicht auf dem Server ist: seit [zeit], mit Stand [pruefsumme]. */
data class Stempel(val zeit: Long, val pruefsumme: String)

/** Der Server hat diese Fassung dauerhaft abgelehnt ([grund]); erst eine neue Änderung wird wieder geschickt. */
data class Abgelehnt(val pruefsumme: String, val grund: String)

/** Stand des Abgleichs auf diesem Gerät. Wird nur vom [Abgleicher] verändert. */
class AbgleichZustand {
    var zugang: CloudZugang? = null
    var stand: Long = 0L
    val basis = HashMap<String, Basis>()
    val ausstehend = HashMap<String, Stempel>()
    val abgelehnt = HashMap<String, Abgelehnt>()

    /** Letzter vollständiger Abgleich (Millisekunden), 0 = noch nie. */
    var zuletzt: Long = 0L

    /** Fehler beim letzten Versuch (für die Anzeige), null = alles gut. */
    var fehler: String? = null

    /** Vergisst alles über den Server (z. B. nach dem Trennen oder wenn der Server neu ist). */
    fun zuruecksetzen() {
        stand = 0L
        basis.clear()
        ausstehend.clear()
        abgelehnt.clear()
        zuletzt = 0L
        fehler = null
    }

    fun alsJson(): String = buildJsonObject {
        put("version", 1)
        zugang?.let { put("zugang", zugangJson(it)) }
        put("stand", stand)
        put("zuletzt", zuletzt)
        fehler?.let { put("fehler", it) }
        putJsonObject("basis") {
            for ((k, b) in basis) {
                putJsonArray(k) {
                    add(b.version)
                    add(b.pruefsumme)
                    add(b.geloescht)
                    b.inhalt?.let { add(it) }
                }
            }
        }
        putJsonObject("ausstehend") {
            for ((k, s) in ausstehend) putJsonArray(k) { add(s.zeit); add(s.pruefsumme) }
        }
        putJsonObject("abgelehnt") {
            for ((k, a) in abgelehnt) putJsonArray(k) { add(a.pruefsumme); add(a.grund) }
        }
    }.toString()

    companion object {
        /** Liest den gespeicherten Stand; bei Unlesbarem ein leerer Stand (dann wird neu abgeglichen). */
        fun aus(text: String): AbgleichZustand {
            val z = AbgleichZustand()
            val o = try {
                jsonObjekt(text)
            } catch (_: Exception) {
                return z
            }
            z.zugang = o.objekt("zugang")?.let(::zugangAus)
            z.stand = o.zahlLong("stand", 0L)
            z.zuletzt = o.zahlLong("zuletzt", 0L)
            z.fehler = o.text("fehler").ifBlank { null }
            o.objekt("basis")?.forEach { (k, w) ->
                val a = w as? JsonArray ?: return@forEach
                val version = a.zahl(0) ?: return@forEach
                val pruef = a.text(1) ?: return@forEach
                z.basis[k] = Basis(version, pruef, a.zahl(2) ?: 0L, a.getOrNull(3) as? JsonObject)
            }
            o.objekt("ausstehend")?.forEach { (k, w) ->
                val a = w as? JsonArray ?: return@forEach
                z.ausstehend[k] = Stempel(a.zahl(0) ?: return@forEach, a.text(1) ?: return@forEach)
            }
            o.objekt("abgelehnt")?.forEach { (k, w) ->
                val a = w as? JsonArray ?: return@forEach
                z.abgelehnt[k] = Abgelehnt(a.text(0) ?: return@forEach, a.text(1).orEmpty())
            }
            return z
        }

        private fun JsonArray.zahl(i: Int): Long? = (getOrNull(i) as? JsonPrimitive)?.longOrNull
        private fun JsonArray.text(i: Int): String? = (getOrNull(i) as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
    }
}

private fun zugangJson(z: CloudZugang): JsonObject = buildJsonObject {
    put("server", z.server)
    put("konto", z.konto)
    put("token", z.token)
}

private fun zugangAus(a: JsonObject): CloudZugang? {
    val server = a.text("server")
    val konto = a.text("konto")
    val token = a.text("token")
    return if (server.isNotBlank() && konto.isNotBlank() && token.isNotBlank()) CloudZugang(server, konto, token) else null
}

/**
 * Datei „abgleich.json“ im App-Ordner. Geschrieben wird über die gemeinsame Warteschlange
 * ([Schreiber]) – also immer erst nach den Daten, die zu diesem Stand gehören. So kann ein Absturz
 * nie dazu führen, dass die App Daten vom Server für eigene Löschungen hält.
 */
class AbgleichAblage(
    ordner: Path,
    private val fs: FileSystem = DATEISYSTEM,
    private val schreiben: (() -> Unit) -> Unit = { auftrag -> Schreiber.ausfuehren(auftrag = auftrag) },
) {
    private val datei = ordner / "abgleich.json"

    /**
     * Konto, das auf dem Server noch gelöscht werden muss („Alle Daten löschen“ ohne Internet). Die
     * Datei bleibt beim Löschen der Daten stehen, bis der Server das Konto gelöscht hat.
     */
    private val loeschDatei = ordner / "server-loeschen.json"

    fun laden(): AbgleichZustand = try {
        if (fs.exists(datei)) AbgleichZustand.aus(fs.read(datei) { readUtf8() }) else AbgleichZustand()
    } catch (_: Exception) {
        AbgleichZustand()
    }

    /** [inhalt] ist schon fertig umgewandelt – der Zustand darf sich danach weiter ändern. */
    fun speichern(inhalt: String) = schreiben { dateiAtomarSchreiben(fs, datei, inhalt.encodeToByteArray()) }

    fun loeschen() = schreiben { fs.delete(datei, mustExist = false) }

    fun loeschenVormerken(z: CloudZugang) = schreiben {
        dateiAtomarSchreiben(fs, loeschDatei, zugangJson(z).toString().encodeToByteArray())
    }

    fun vorgemerktesLoeschen(): CloudZugang? = try {
        if (fs.exists(loeschDatei)) zugangAus(jsonObjekt(fs.read(loeschDatei) { readUtf8() })) else null
    } catch (_: Exception) {
        null
    }

    fun loeschenErledigt() = schreiben { fs.delete(loeschDatei, mustExist = false) }
}
