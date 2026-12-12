package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.abgleich.AbgleichAblage
import de.firstresponder.einsatzstatistik.abgleich.AbgleichErgebnis
import de.firstresponder.einsatzstatistik.abgleich.Abgleicher
import de.firstresponder.einsatzstatistik.abgleich.CloudApi
import de.firstresponder.einsatzstatistik.abgleich.Datensaetze
import de.firstresponder.einsatzstatistik.abgleich.Http
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Geloescht
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.data.Vorlage
import de.firstresponder.einsatzstatistik.logik.vorlagenWerte
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.file.Files
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * Ende-zu-Ende gegen den echten Server (server/, lokal mit „npx wrangler dev“). Läuft nur, wenn
 * EINSATZ_SERVER (z. B. http://127.0.0.1:8787) und EINSATZ_SCHLUESSEL (EINRICHTUNGSSCHLUESSEL aus
 * server/.dev.vars) gesetzt sind – sonst übersprungen. Prüft, dass App und Server Datensätze gleich
 * verstehen (kein Hin und Her) und dass Änderungen einer KI über MCP auf den Handys ankommen.
 */
class ServerE2ETest {
    private val server = System.getenv("EINSATZ_SERVER").orEmpty().trimEnd('/')
    private val schluessel = System.getenv("EINSATZ_SCHLUESSEL").orEmpty()

    private class Roh(val code: Int, val kopf: Map<String, List<String>>, val text: String) {
        fun kopf(name: String): List<String> = kopf.entries.filter { it.key.equals(name, true) }.flatMap { it.value }
    }

    private fun roh(methode: String, url: String, kopf: Map<String, String> = emptyMap(), inhalt: String? = null): Roh {
        val adresse = URL(url)
        // Der lokale Server direkt, ein echter Server (https://…) über den eingestellten Proxy, falls es einen gibt.
        val lokal = adresse.host == "127.0.0.1" || adresse.host == "localhost"
        val v = (if (lokal) adresse.openConnection(Proxy.NO_PROXY) else adresse.openConnection()) as HttpURLConnection
        try {
            v.requestMethod = methode
            v.instanceFollowRedirects = false
            v.connectTimeout = 10_000
            v.readTimeout = 30_000
            kopf.forEach { (k, w) -> v.setRequestProperty(k, w) }
            if (inhalt != null) {
                v.doOutput = true
                v.outputStream.use { it.write(inhalt.toByteArray()) }
            }
            val code = v.responseCode
            val strom = if (code in 200..299) v.inputStream else v.errorStream
            return Roh(code, v.headerFields.filterKeys { it != null }, strom?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            v.disconnect()
        }
    }

    private val http: Http = { methode, url, kopf, inhalt -> roh(methode, url, kopf, inhalt).let { HttpAntwort(it.code, it.text) } }

    @Test
    fun zweiHandysUndEineKiUeberDenEchtenServer() {
        assumeTrue("EINSATZ_SERVER nicht gesetzt", server.isNotBlank() && schluessel.isNotBlank())
        val a = Handy(beispiel())
        val zugang = runBlocking { CloudApi.registrieren(http, server, schluessel, "Europe/Berlin") }
        val api = CloudApi(http, zugang)
        var ki = ""
        try {
            runBlocking { a.abgleicher.verbinden(zugang) }
            assertTrue(a.ab().ok)
            // Kein Hin und Her: Der Server versteht die Datensätze genau so wie die App.
            assertEquals(0, a.ab().geschickt)

            val b = Handy(AppDaten())
            runBlocking { b.abgleicher.verbinden(CloudApi.anmelden(http, server, zugang.token)) }
            assertTrue(b.ab().ok)
            gleich(a, b)
            assertEquals(0, b.ab().geschickt)

            // Ganze Kilometer, Papierkorb, Liste auf beiden Seiten geändert.
            a.daten = a.daten.copy(
                einsaetze = a.daten.einsaetze.map { if (it.id == "e2") it.copy(kilometer = 12.0, geaendert = it.geaendert + 1) else it },
            ).mitListe(ListenTyp.ORTE, a.daten.liste(ListenTyp.ORTE) + "Neudorf")
            val e1 = b.daten.einsaetze.first { it.id == "e1" }
            b.daten = b.daten.copy(einsaetze = b.daten.einsaetze - e1, papierkorb = listOf(Geloescht(e1, System.currentTimeMillis())))
                .mitListe(ListenTyp.ORTE, b.daten.liste(ListenTyp.ORTE) + "Altdorf")
            assertTrue(a.ab().ok)
            assertTrue(b.ab().ok)
            assertTrue(a.ab().ok)
            gleich(a, b)
            assertEquals(listOf("Musterstadt", "Beispielhausen", "Neudorf", "Altdorf"), a.daten.liste(ListenTyp.ORTE))
            assertEquals(listOf("e1"), a.daten.papierkorb.map { it.einsatz.id })
            assertEquals(12.0, a.daten.einsaetze.first { it.id == "e2" }.kilometer)
            assertEquals(0, a.ab().geschickt)
            assertEquals(0, b.ab().geschickt)

            // Eine KI (wie ChatGPT oder Claude) koppelt sich mit dem Kopplungscode und ändert Daten über MCP.
            ki = kiVerbinden(api)
            val neu = werkzeug(ki, "einsatz_anlegen") {
                put("datum", "2026-12-03")
                put("alarmzeit", "14:05")
                put("ort", "beispielhausen")
                put("eigenesFahrzeug", "RTW 1")
                put("kilometer", 7)
                put("einsatzart", "Internistisch")
                putJsonArray("besatzung") { add("Anna Beispiel"); add("Ben Muster") }
                put("stichwort", "Atemnot")
            }
            val neuId = neu["angelegt"]!!.jsonObject["id"]!!.jsonPrimitive.content
            werkzeug(ki, "einsatz_aendern") { put("einsatz", "102"); put("kilometer", 3.5); put("transport", "Ja") }
            werkzeug(ki, "dienst_speichern") {
                put("beginn", "2026-12-08T08:00")
                put("ende", "2026-12-08T16:00")
                put("fahrzeug", "KTW 2")
                putJsonArray("besatzung") { add("Ben Muster") }
            }
            werkzeug(ki, "stammdaten_aendern") {
                put("bereich", "besatzung")
                put("aktion", "hinzufuegen")
                putJsonArray("eintraege") { add("Carla Fremd") }
                put("qualifikation", "Notfallsanitäter")
            }
            werkzeug(ki, "vorlage_speichern") { put("name", "Sportplatz"); put("ort", "Neudorf"); put("eigenesFahrzeug", "KTW 2") }
            // Notiz, Adresse und Patientendaten sind für die KI gesperrt, solange der Schalter aus ist.
            assertTrue(werkzeugAufruf(ki, "einsatz_aendern") { put("einsatz", neuId); put("notiz", "x") }.second)

            val geholt = a.ab()
            assertTrue(geholt.fehler.toString(), geholt.ok)
            assertEquals(5, geholt.geholt)
            val e = a.daten.einsaetze.first { it.id == neuId }
            assertEquals("103", e.nummer)
            assertEquals("Beispielhausen", e.ort)
            assertEquals(7.0, e.kilometer)
            assertEquals(listOf("Anna Beispiel", "Ben Muster", "", ""), e.personen)
            assertEquals(3.5, a.daten.einsaetze.first { it.nummer == "102" }.kilometer)
            assertTrue(Person("Carla Fremd", "Notfallsanitäter") in a.daten.besatzung)
            assertTrue(a.daten.dienste.any { it.beginn == "2026-12-08T08:00" && it.ende == "2026-12-08T16:00" && it.besatzung == listOf("Ben Muster") })
            assertTrue(a.daten.vorlagen.any { it.name == "Sportplatz" && it.werte.ort == "Neudorf" && it.werte.eigenesFahrzeug == "KTW 2" })
            assertEquals(0, a.ab().geschickt)
            assertTrue(b.ab().ok)
            gleich(a, b)
            assertEquals(0, b.ab().geschickt)

            // Notiz vom Handy: Die KI sieht sie erst, wenn man sie in der App freigibt.
            a.daten = a.daten.copy(einsaetze = a.daten.einsaetze.map { if (it.id == neuId) it.copy(notiz = "Treppenhaus eng", geaendert = it.geaendert + 1) else it })
            assertEquals(1, a.ab().geschickt)
            assertFalse("notiz" in werkzeug(ki, "einsatz_lesen") { put("einsatz", neuId) })
            assertTrue(runBlocking { api.kiSensibelSetzen(true) }.kiSensibel)
            assertEquals("Treppenhaus eng", werkzeug(ki, "einsatz_lesen") { put("einsatz", neuId) }["notiz"]!!.jsonPrimitive.content)
            assertEquals(listOf("Test-KI"), runBlocking { api.verbindungen() }.map { it.name })
            assertTrue(runBlocking { api.protokoll() }.any { it.werkzeug == "einsatz_anlegen" })
        } finally {
            runBlocking { api.kontoLoeschen() }
        }
        // Konto gelöscht: Handy und KI haben keinen Zugang mehr.
        assertEquals(401, roh("GET", "$server/api/v1/konto", mapOf("Authorization" to "Bearer ${zugang.token}")).code)
        assertEquals(401, mcpRoh(ki, buildJsonObject { put("jsonrpc", "2.0"); put("id", 99); put("method", "tools/list") }).code)
    }

    /** OAuth wie bei ChatGPT/Claude: Client registrieren, Zustimmungsseite, Kopplungscode aus der App, Token. */
    private fun kiVerbinden(api: CloudApi): String {
        val ruecksprung = "https://ki.example/callback"
        val reg = roh(
            "POST", "$server/oauth/register", mapOf("Content-Type" to "application/json"),
            """{"redirect_uris":["$ruecksprung"],"client_name":"Test-KI","token_endpoint_auth_method":"none","grant_types":["authorization_code","refresh_token"],"response_types":["code"]}""",
        )
        assertEquals(reg.text, 201, reg.code)
        val clientId = Json.parseToJsonElement(reg.text).jsonObject["client_id"]!!.jsonPrimitive.content
        val b64 = Base64.getUrlEncoder().withoutPadding()
        val pruefer = b64.encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) })
        val herausforderung = b64.encodeToString(MessageDigest.getInstance("SHA-256").digest(pruefer.toByteArray()))
        val q = formular(
            "response_type" to "code", "client_id" to clientId, "redirect_uri" to ruecksprung,
            "scope" to "einsaetze:lesen einsaetze:schreiben", "state" to "zustand-1",
            "code_challenge" to herausforderung, "code_challenge_method" to "S256", "resource" to "$server/mcp",
        )
        val seite = roh("GET", "$server/authorize?$q")
        assertEquals(seite.text, 200, seite.code)
        val handle = Regex("name=\"handle\" value=\"([^\"]+)\"").find(seite.text)!!.groupValues[1]
        val keks = seite.kopf("Set-Cookie").joinToString("; ") { it.substringBefore(';') }
        val code = runBlocking { api.kopplungscode() }.code
        val zustimmung = roh(
            "POST", "$server/authorize",
            mapOf("Content-Type" to "application/x-www-form-urlencoded", "Cookie" to keks),
            formular("handle" to handle, "code" to code, "aktion" to "erlauben", "schreiben" to "1"),
        )
        assertEquals(zustimmung.text, 302, zustimmung.code)
        val parameter = URI(zustimmung.kopf("Location").first()).rawQuery.split('&')
            .associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        assertEquals("zustand-1", parameter["state"])
        val token = roh(
            "POST", "$server/oauth/token", mapOf("Content-Type" to "application/x-www-form-urlencoded"),
            formular(
                "grant_type" to "authorization_code", "code" to parameter.getValue("code"), "redirect_uri" to ruecksprung,
                "client_id" to clientId, "code_verifier" to pruefer, "resource" to "$server/mcp",
            ),
        )
        assertEquals(token.text, 200, token.code)
        return Json.parseToJsonElement(token.text).jsonObject["access_token"]!!.jsonPrimitive.content
    }

    private fun formular(vararg paare: Pair<String, String>) =
        paare.joinToString("&") { (k, w) -> URLEncoder.encode(k, "UTF-8") + "=" + URLEncoder.encode(w, "UTF-8") }

    private fun mcpRoh(ki: String, anfrage: JsonObject) = roh(
        "POST", "$server/mcp",
        mapOf(
            "Authorization" to "Bearer $ki",
            "Content-Type" to "application/json",
            "Accept" to "application/json, text/event-stream",
            "MCP-Protocol-Version" to "2025-11-25",
        ),
        anfrage.toString(),
    )

    private var rpc = 0

    /** Ruft ein MCP-Werkzeug auf: (Inhalt als JSON, isError). */
    private fun werkzeugAufruf(ki: String, name: String, argumente: JsonObjectBuilder.() -> Unit): Pair<JsonObject, Boolean> {
        val r = mcpRoh(
            ki,
            buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", ++rpc)
                put("method", "tools/call")
                putJsonObject("params") {
                    put("name", name)
                    putJsonObject("arguments", argumente)
                }
            },
        )
        assertEquals(r.text, 200, r.code)
        val ergebnis = Json.parseToJsonElement(r.text).jsonObject["result"]!!.jsonObject
        val text = ergebnis["content"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content
        val fehler = ergebnis["isError"]?.jsonPrimitive?.content == "true"
        val inhalt = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrElse { buildJsonObject { put("text", text) } }
        return inhalt to fehler
    }

    private fun werkzeug(ki: String, name: String, argumente: JsonObjectBuilder.() -> Unit): JsonObject {
        val (inhalt, fehler) = werkzeugAufruf(ki, name, argumente)
        assertFalse("$name: $inhalt", fehler)
        return inhalt
    }

    private fun gleich(a: Handy, b: Handy) = assertEquals(
        Datensaetze.alle(a.daten).mapValues { it.value.daten.toString() },
        Datensaetze.alle(b.daten).mapValues { it.value.daten.toString() },
    )

    private inner class Handy(var daten: AppDaten) {
        val abgleicher = Abgleicher(
            ablage = AbgleichAblage(Files.createTempDirectory("e2e").toFile().toOkioPath(), schreiben = { it() }),
            http = http,
            daten = { daten },
            uebernehmen = { f -> daten = f(daten) },
            zeitzone = { "Europe/Berlin" },
        )

        fun ab(): AbgleichErgebnis = runBlocking { abgleicher.abgleichen() }
    }

    private fun beispiel(): AppDaten = AppDaten()
        .mitListe(ListenTyp.ORTE, listOf("Musterstadt", "Beispielhausen"))
        .mitListe(ListenTyp.DRK, listOf("RTW 1", "KTW 2"))
        .copy(
            einsaetze = listOf(
                Einsatz(id = "e1", nummer = "101", datum = "2026-12-01", alarmzeit = "10:00", ort = "Musterstadt", stichwort = "Atemnot", notiz = "Übergabe an RTW 1 – „gut“", erstellt = 500L, geaendert = 500L),
                Einsatz(id = "e2", nummer = "102", datum = "2026-12-02", alarmzeit = "20:30", ort = "Beispielhausen", kilometer = 12.5, person1 = "Anna Beispiel", erstellt = 600L, geaendert = 600L),
            ),
            besatzung = listOf(Person("Anna Beispiel", "Rettungssanitäter"), Person("Ben Muster", "Sanitäter")),
            stichworte = listOf(Stichwort("Atemnot", "Internistisch", "", "Hinweis")),
            dienste = listOf(Dienst(id = "d1", beginn = "2026-12-05T18:00", ende = "2026-12-06T06:00", fahrzeug = "RTW 1", besatzung = listOf("Anna Beispiel"), notiz = "Nacht", erstellt = 700L, geaendert = 700L)),
            vorlagen = listOf(Vorlage(id = "v1", name = "Sanitätsdienst", werte = vorlagenWerte(Einsatz(ort = "Musterstadt", eigenesFahrzeug = "KTW 2", person1 = "Ben Muster")))),
        )
}
