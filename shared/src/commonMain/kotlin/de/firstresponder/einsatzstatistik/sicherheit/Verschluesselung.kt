package de.firstresponder.einsatzstatistik.sicherheit

import de.firstresponder.einsatzstatistik.data.jsonObjekt
import de.firstresponder.einsatzstatistik.data.text
import de.firstresponder.einsatzstatistik.data.zahlInt
import kotlin.io.encoding.Base64
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Das Passwort passt nicht – oder die Datei wurde verändert. Beides lässt sich nicht unterscheiden. */
class FalschesPasswort : Exception("Falsches Passwort oder beschädigte Datei")

/**
 * Verschlüsselte Dateien der Einsatz-App (Backups mit Passwort).
 *
 * Die Datei ist eine JSON-Hülle – deshalb bleibt die Endung .json:
 * `{"format":"einsatz-app-verschluesselt","version":1,"inhalt":"backup","verfahren":"…","runden":200000,
 *   "salz":"…","iv":"…","daten":"…","pruefung":"…"}` (Bytes in Base64).
 *
 * Aus Passwort und Salz wird mit PBKDF2-HMAC-SHA256 ein Hauptschlüssel, daraus je ein Schlüssel zum
 * Verschlüsseln (AES-256-CBC) und zum Prüfen (HMAC-SHA256 über Kopf, Salz, IV und Geheimtext –
 * erst verschlüsseln, dann prüfen). Ohne das Passwort kommt niemand an den Inhalt, auch die App nicht.
 */
object Verschluesselung {
    const val FORMAT = "einsatz-app-verschluesselt"
    const val VERSION = 1
    const val VERFAHREN = "PBKDF2-SHA256/AES-256-CBC/HMAC-SHA256"
    const val RUNDEN = 200_000
    const val MINDESTLAENGE = 8

    /** Untere Grenze schützt vor absichtlich schwach gemachten Dateien, obere vor endlosem Rechnen. */
    private val ERLAUBTE_RUNDEN = 10_000..5_000_000

    /**
     * Abgeleiteter Schlüssel mit seinem Salz. Wird für automatische Sicherungen gemerkt –
     * das Passwort selbst wird nie gespeichert.
     */
    class Schluessel internal constructor(val salz: ByteArray, internal val haupt: ByteArray, val runden: Int) {
        internal val zumVerschluesseln: ByteArray by lazy { HmacSha256(haupt).mac("verschluesseln".encodeToByteArray()) }
        internal val zumPruefen: ByteArray by lazy { HmacSha256(haupt).mac("pruefen".encodeToByteArray()) }

        fun alsText(): String = "1:$runden:${Base64.encode(salz)}:${Base64.encode(haupt)}"

        companion object {
            fun ausText(text: String): Schluessel? = try {
                val teile = text.split(':')
                require(teile.size == 4 && teile[0] == "1")
                val runden = teile[1].toInt()
                val salz = Base64.decode(teile[2])
                val haupt = Base64.decode(teile[3])
                require(runden in ERLAUBTE_RUNDEN && salz.size >= 16 && haupt.size == 32)
                Schluessel(salz, haupt, runden)
            } catch (_: Exception) {
                null
            }
        }
    }

    /** Leitet den Schlüssel aus dem Passwort ab. Dauert absichtlich etwas – nicht im UI-Thread aufrufen. */
    fun schluessel(passwort: String, salz: ByteArray = sichereZufallsBytes(16), runden: Int = RUNDEN): Schluessel {
        require(runden in ERLAUBTE_RUNDEN)
        return Schluessel(salz.copyOf(), pbkdf2(passwort.encodeToByteArray(), salz, runden, 32), runden)
    }

    fun istVerschluesselt(text: String): Boolean = try {
        text.trimStart().startsWith("{") && jsonObjekt(text).text("format") == FORMAT
    } catch (_: Exception) {
        false
    }

    fun istVerschluesselt(bytes: ByteArray): Boolean {
        // Schnell: nur Dateien prüfen, die wie unsere JSON-Hülle aussehen
        val anfang = bytes.copyOf(minOf(bytes.size, 64)).decodeToString()
        return anfang.contains(FORMAT) && istVerschluesselt(bytes.decodeToString())
    }

    /** Verschlüsselt [klartext] – jedes Mal mit neuem Zufalls-IV. */
    fun verschluesseln(klartext: ByteArray, schluessel: Schluessel, inhalt: String = "backup"): String {
        val iv = sichereZufallsBytes(16)
        val daten = AesCbc.verschluesseln(schluessel.zumVerschluesseln, iv, klartext)
        val pruefung = pruefsumme(schluessel, inhalt, iv, daten)
        return buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("inhalt", inhalt)
            put("verfahren", VERFAHREN)
            put("runden", schluessel.runden)
            put("salz", Base64.encode(schluessel.salz))
            put("iv", Base64.encode(iv))
            put("daten", Base64.encode(daten))
            put("pruefung", Base64.encode(pruefung))
        }.toString()
    }

    /** Was in der Hülle steht, ohne schon zu entschlüsseln. */
    class Huelle internal constructor(
        val inhalt: String,
        val runden: Int,
        internal val salz: ByteArray,
        internal val iv: ByteArray,
        internal val daten: ByteArray,
        internal val pruefung: ByteArray,
    ) {
        /** Passt ein gemerkter Schlüssel (gleiches Salz und gleiche Runden)? Dann geht es ohne Passwort. */
        fun passt(s: Schluessel): Boolean = s.runden == runden && s.salz.contentEquals(salz)
    }

    /** Liest die Hülle. Wirft [IllegalArgumentException], wenn es keine (gültige) verschlüsselte Datei ist. */
    fun huelle(text: String): Huelle {
        val o = try {
            jsonObjekt(text)
        } catch (_: Exception) {
            throw IllegalArgumentException("Keine verschlüsselte Datei")
        }
        require(o.text("format") == FORMAT) { "Keine verschlüsselte Datei" }
        val version = o.zahlInt("version", 0)
        require(version <= VERSION) { "Die Datei stammt aus einer neueren App-Version – bitte erst die App aktualisieren." }
        require(version == VERSION && o.text("verfahren") == VERFAHREN) { "Unbekanntes Verschlüsselungsverfahren" }
        val runden = o.zahlInt("runden", 0)
        require(runden in ERLAUBTE_RUNDEN) { "Ungültige verschlüsselte Datei" }
        fun bytes(name: String): ByteArray = try {
            Base64.decode(o.text(name))
        } catch (_: Exception) {
            throw IllegalArgumentException("Ungültige verschlüsselte Datei")
        }
        val salz = bytes("salz")
        val iv = bytes("iv")
        val daten = bytes("daten")
        val pruefung = bytes("pruefung")
        require(salz.size in 16..64 && iv.size == 16 && daten.isNotEmpty() && daten.size % 16 == 0 && pruefung.size == 32) {
            "Ungültige verschlüsselte Datei"
        }
        return Huelle(o.text("inhalt"), runden, salz, iv, daten, pruefung)
    }

    /** Entschlüsselt mit dem Passwort. Wirft [FalschesPasswort]. */
    fun entschluesseln(text: String, passwort: String): ByteArray {
        val h = huelle(text)
        return entschluesseln(h, schluessel(passwort, h.salz, h.runden))
    }

    /** Entschlüsselt mit einem gemerkten Schlüssel. Wirft [FalschesPasswort], wenn er nicht passt. */
    fun entschluesseln(h: Huelle, schluessel: Schluessel): ByteArray {
        if (!h.passt(schluessel)) throw FalschesPasswort()
        if (!gleicheBytes(pruefsumme(schluessel, h.inhalt, h.iv, h.daten), h.pruefung)) throw FalschesPasswort()
        return try {
            AesCbc.entschluesseln(schluessel.zumVerschluesseln, h.iv, h.daten)
        } catch (_: IllegalArgumentException) {
            throw FalschesPasswort()
        }
    }

    private fun pruefsumme(s: Schluessel, inhalt: String, iv: ByteArray, daten: ByteArray): ByteArray {
        val kopf = "$FORMAT|$VERSION|$inhalt|${s.runden}|${s.salz.size}|${iv.size}|${daten.size}|".encodeToByteArray()
        return HmacSha256(s.zumPruefen).mac(kopf, s.salz, iv, daten)
    }
}
