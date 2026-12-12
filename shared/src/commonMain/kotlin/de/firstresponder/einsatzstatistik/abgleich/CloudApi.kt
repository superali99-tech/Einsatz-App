package de.firstresponder.einsatzstatistik.abgleich

import de.firstresponder.einsatzstatistik.data.jsonObjekt
import de.firstresponder.einsatzstatistik.data.liste
import de.firstresponder.einsatzstatistik.data.objekte
import de.firstresponder.einsatzstatistik.data.text
import de.firstresponder.einsatzstatistik.data.wahr
import de.firstresponder.einsatzstatistik.data.zahlLong
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** HTTP-Anfrage: Methode, Adresse, Kopfzeilen, Inhalt → Antwort (siehe Plattform.http). */
typealias Http = suspend (methode: String, url: String, kopf: Map<String, String>, inhalt: String?) -> HttpAntwort

/** Fehler bei der Verbindung mit dem Server; [meldung] lässt sich so anzeigen. */
class CloudFehler(val art: Art, val meldung: String, val code: String = "") : Exception(meldung) {
    enum class Art {
        /** Kein Internet oder Server nicht erreichbar – später noch einmal. */
        NETZ,

        /** Zugang ungültig (Konto gelöscht?) – neu verbinden. */
        ZUGANG,

        /** Der Server hat die Anfrage abgelehnt (Schlüssel falsch, voll, …). */
        ABGELEHNT,

        /** Fehler auf dem Server. */
        SERVER,
    }
}

/** Ein mit dem Konto verbundener KI-Assistent. */
data class KiVerbindung(val id: String, val name: String, val schreiben: Boolean, val erstellt: Long, val ablauf: Long?)

/** Eine Änderung durch eine KI (KI-Protokoll). */
data class KiEintrag(val nr: Long, val zeit: Long, val ki: String, val werkzeug: String, val text: String)

/** Ein Kopplungscode zum Verbinden einer KI (gilt bis [gueltigBis]). */
data class Kopplungscode(val code: String, val gueltigBis: Long)

/** Konto auf dem Server. */
data class CloudKonto(
    val konto: String,
    val kiSensibel: Boolean,
    val zeitzone: String,
    val einsaetze: Int,
)

/** Was ein eingefügter Verbindungslink enthält: Server und entweder Einrichtungsschlüssel oder Gerätezugang. */
data class Verbindungslink(val server: String, val schluessel: String?, val token: String?)

/** Die Schnittstelle des eigenen Servers (siehe server/README.md). */
class CloudApi(private val http: Http, private val zugang: CloudZugang) {

    suspend fun abgleich(anfrage: JsonObject): JsonObject = anfrage("POST", "/api/v1/abgleich", anfrage.toString())

    suspend fun konto(): CloudKonto = kontoAus(anfrage("GET", "/api/v1/konto", null))

    suspend fun kiSensibelSetzen(an: Boolean): CloudKonto =
        kontoAus(anfrage("PUT", "/api/v1/konto/einstellungen", buildJsonObject { put("ki_sensibel", an) }.toString()))

    suspend fun kopplungscode(): Kopplungscode {
        val o = anfrage("POST", "/api/v1/ki/kopplungscode", "{}")
        return Kopplungscode(o.text("code"), o.zahlLong("gueltig_bis", 0L))
    }

    suspend fun verbindungen(): List<KiVerbindung> =
        anfrage("GET", "/api/v1/ki/verbindungen", null).liste("verbindungen").objekte().map {
            KiVerbindung(
                id = it.text("id"),
                name = it.text("client").ifBlank { "KI-Assistent" },
                schreiben = it.wahr("schreiben", false),
                erstellt = it.zahlLong("erstellt", 0L),
                ablauf = it.zahlLong("ablauf", 0L).takeIf { a -> a > 0 },
            )
        }

    suspend fun verbindungTrennen(id: String) {
        anfrage("DELETE", "/api/v1/ki/verbindungen/" + id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }, null)
    }

    suspend fun protokoll(): List<KiEintrag> =
        anfrage("GET", "/api/v1/ki/protokoll", null).liste("eintraege").objekte().map {
            KiEintrag(it.zahlLong("nr", 0L), it.zahlLong("zeit", 0L), it.text("ki"), it.text("werkzeug"), it.text("text"))
        }

    suspend fun kontoLoeschen() {
        anfrage("DELETE", "/api/v1/konto", null)
    }

    private suspend fun anfrage(methode: String, pfad: String, inhalt: String?): JsonObject =
        senden(http, methode, zugang.server + pfad, inhalt, zugang.token)

    companion object {
        /** Adresse, unter der KI-Assistenten den Server erreichen (MCP). */
        fun mcpAdresse(server: String) = "$server/mcp"

        /** Legt ein neues Konto an (mit dem Einrichtungsschlüssel des Servers). */
        suspend fun registrieren(http: Http, server: String, schluessel: String, zeitzone: String): CloudZugang {
            val inhalt = buildJsonObject {
                put("schluessel", schluessel)
                put("zeitzone", zeitzone)
            }.toString()
            val o = senden(http, "POST", "$server/api/v1/konten", inhalt, null)
            val konto = o.text("konto")
            val token = o.text("token")
            if (konto.isBlank() || token.isBlank()) throw CloudFehler(CloudFehler.Art.SERVER, "Der Server hat kein Konto geliefert.")
            return CloudZugang(server, konto, token)
        }

        /** Verbindet mit einem vorhandenen Konto (Gerätezugang von einem anderen Handy). */
        suspend fun anmelden(http: Http, server: String, token: String): CloudZugang {
            val konto = token.split('_').getOrNull(1).orEmpty()
            val zugang = CloudZugang(server, konto, token)
            CloudApi(http, zugang).konto()
            return zugang
        }

        private fun kontoAus(o: JsonObject) = CloudKonto(
            konto = o.text("konto"),
            kiSensibel = o.wahr("ki_sensibel", false),
            zeitzone = o.text("zeitzone"),
            einsaetze = (o["anzahl"] as? JsonObject)?.zahlLong("einsaetze", 0L)?.toInt() ?: 0,
        )

        private suspend fun senden(http: Http, methode: String, url: String, inhalt: String?, token: String?): JsonObject {
            val kopf = buildMap {
                put("Accept", "application/json")
                if (inhalt != null) put("Content-Type", "application/json; charset=utf-8")
                if (token != null) put("Authorization", "Bearer $token")
            }
            val antwort = try {
                http(methode, url, kopf, inhalt)
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                throw CloudFehler(CloudFehler.Art.NETZ, "Keine Verbindung zum Server. Bitte Internet prüfen.")
            }
            val o = try {
                if (antwort.text.isBlank()) JsonObject(emptyMap()) else jsonObjekt(antwort.text)
            } catch (_: Exception) {
                null
            }
            if (antwort.status in 200..299) {
                return o ?: throw CloudFehler(CloudFehler.Art.SERVER, "Unerwartete Antwort vom Server.")
            }
            val code = o?.text("fehler").orEmpty()
            val text = o?.text("meldung")?.takeIf { it.isNotBlank() }
            throw when {
                antwort.status == 401 -> CloudFehler(CloudFehler.Art.ZUGANG, "Der Zugang zum Server gilt nicht mehr. Bitte neu verbinden.", code)
                antwort.status in 300..399 || antwort.status == 404 && o == null ->
                    CloudFehler(CloudFehler.Art.ABGELEHNT, "Unter dieser Adresse ist kein Einsatz-App-Server.", code)
                antwort.status >= 500 || antwort.status == 0 -> CloudFehler(CloudFehler.Art.SERVER, text ?: "Der Server hat gerade ein Problem (${antwort.status}).", code)
                else -> CloudFehler(CloudFehler.Art.ABGELEHNT, text ?: "Der Server hat abgelehnt (${antwort.status}).", code)
            }
        }

        /**
         * Liest eine Serveradresse: „einsatz.beispiel.workers.dev“ → „https://einsatz.beispiel.workers.dev“.
         * Nur https (außer für Tests auf diesem Rechner). null = keine gültige Adresse.
         */
        fun serverAdresse(eingabe: String): String? {
            var t = eingabe.trim().trimEnd('/')
            if (t.isEmpty() || t.any { it.isWhitespace() }) return null
            if (!t.contains("://")) t = "https://$t"
            val m = Regex("^(https?)://([A-Za-z0-9.-]+|\\[[0-9a-fA-F:]+\\])(:\\d{1,5})?(/.*)?$").matchEntire(t) ?: return null
            val schema = m.groupValues[1].lowercase()
            val host = m.groupValues[2].lowercase()
            val port = m.groupValues[3]
            val lokal = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2" || host == "[::1]"
            if (schema == "http" && !lokal) return null
            if (!lokal && (!host.contains('.') || host.startsWith('.') || host.endsWith('.') || host.contains(".."))) return null
            return "$schema://$host$port"
        }

        /**
         * Erkennt einen Verbindungslink („https://server/#schlüssel“) – auch mitten in einer Nachricht.
         * Hinter # steht entweder der Einrichtungsschlüssel (neues Konto) oder ein Gerätezugang
         * („ea_…“, vorhandenes Konto).
         */
        fun verbindungslink(text: String): Verbindungslink? {
            val m = Regex("https?://[^\\s#]+#[^\\s]+").find(text) ?: return null
            val roh = m.value
            val i = roh.indexOf('#')
            val server = serverAdresse(roh.substring(0, i)) ?: return null
            var rest = roh.substring(i + 1).trim().trimEnd('.', ',', ';', ')', '"', '\'')
            rest = rest.removePrefix("schluessel=").removePrefix("zugang=")
            if (rest.isEmpty()) return null
            return if (istToken(rest)) Verbindungslink(server, null, rest) else Verbindungslink(server, rest, null)
        }

        fun istToken(t: String): Boolean = Regex("^ea_[a-z2-7]{26}_[A-Za-z0-9_-]{43}$").matches(t)

        /** Link für ein weiteres Gerät desselben Kontos (enthält den Zugang!). */
        fun geraetelink(zugang: CloudZugang): String = "${zugang.server}/#${zugang.token}"
    }
}
