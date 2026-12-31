package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.abgleich.AbgleichAblage
import de.firstresponder.einsatzstatistik.abgleich.AbgleichErgebnis
import de.firstresponder.einsatzstatistik.abgleich.AbgleichZustand
import de.firstresponder.einsatzstatistik.abgleich.Abgleicher
import de.firstresponder.einsatzstatistik.abgleich.Basis
import de.firstresponder.einsatzstatistik.abgleich.CloudApi
import de.firstresponder.einsatzstatistik.abgleich.CloudFehler
import de.firstresponder.einsatzstatistik.abgleich.CloudZugang
import de.firstresponder.einsatzstatistik.abgleich.Datensaetze
import de.firstresponder.einsatzstatistik.abgleich.Stempel
import de.firstresponder.einsatzstatistik.abgleich.Zusammenfuehren
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Geloescht
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.data.Vorlage
import de.firstresponder.einsatzstatistik.data.jsonObjekt
import de.firstresponder.einsatzstatistik.data.liste
import de.firstresponder.einsatzstatistik.data.objekte
import de.firstresponder.einsatzstatistik.data.text
import de.firstresponder.einsatzstatistik.data.wahr
import de.firstresponder.einsatzstatistik.data.zahlLong
import de.firstresponder.einsatzstatistik.logik.vorlagenWerte
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okio.Path.Companion.toOkioPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.nio.file.Files

/**
 * Cloud-Abgleich (1.8.0) gegen einen nachgebauten Server (dieselben Regeln wie server/src/konto.ts):
 * zwei Handys, Änderungen durch die KI, Konflikte, zusammengeführte Listen, Papierkorb, Seiten.
 * Alle Namen, Orte und Nummern sind ausgedacht.
 */
class AbgleichTest {

    private var uhr = 1_000_000L
    private val server = NachgebauterServer { uhr }

    // ------------------------------------------------------------ Grundlagen

    @Test
    fun erstesHandyLaedtAllesHochZweitesBekommtAlles() {
        val a = handy("a", beispielDaten())
        a.registrieren()
        assertTrue(a.ab().ok)
        // 2 Einsätze, 1 Dienst, 1 Vorlage, 6 Listen, Besatzung, Stichwörter
        assertEquals(13, server.zeilen().size)
        assertEquals(0, a.ab().geschickt)

        val b = handy("b", AppDaten())
        b.verbinden(a)
        val r = b.ab()
        assertTrue(r.ok)
        gleich(a, b)
        assertEquals(listOf("Musterstadt", "Beispielhausen"), b.daten.liste(ListenTyp.ORTE))
        assertEquals("Atemnot", b.daten.einsaetze.first { it.id == "e1" }.stichwort)
        // Danach ist Ruhe: nichts mehr zu schicken oder zu holen.
        val r2 = b.ab()
        assertEquals(0, r2.geschickt)
        assertEquals(0, r2.geholt)
        assertEquals(0, a.ab().geholt)
    }

    @Test
    fun aenderungenLaufenInBeideRichtungen() {
        val (a, b) = zweiHandys()
        a.aendern { d -> d.copy(einsaetze = d.einsaetze.map { if (it.id == "e1") it.copy(ort = "Neudorf", geaendert = uhr) else it }) }
        assertEquals(1, a.ab().geschickt)
        b.ab()
        assertEquals("Neudorf", b.daten.einsaetze.first { it.id == "e1" }.ort)

        uhr += 1000
        b.aendern { d -> d.copy(einsaetze = d.einsaetze + Einsatz(id = "e3", nummer = "103", datum = "2026-12-03", alarmzeit = "08:15", ort = "Altdorf")) }
        b.ab()
        a.ab()
        assertNotNull(a.daten.einsaetze.firstOrNull { it.id == "e3" })
        gleich(a, b)
    }

    @Test
    fun aenderungDerKiKommtAufsHandy() {
        val (a, _) = zweiHandys()
        uhr += 5000
        val e = JsonFormat.einsatzJson(Einsatz(id = "ki1", nummer = "200", datum = "2026-12-10", alarmzeit = "14:00", ort = "Neudorf", erstellt = uhr, geaendert = uhr))
        server.schreiben("einsatz:ki1", e)
        val r = a.ab()
        assertEquals(1, r.geholt)
        assertEquals("200", a.daten.einsaetze.first { it.id == "ki1" }.nummer)
        // Die übernommene Änderung wird nicht als eigene zurückgeschickt.
        assertEquals(0, a.ab().geschickt)
    }

    // ------------------------------------------------------------ Löschen

    @Test
    fun papierkorbZurueckholenUndEndgueltigLoeschen() {
        val (a, b) = zweiHandys()
        uhr += 1000
        val geloescht = uhr
        a.aendern { d ->
            val e = d.einsaetze.first { it.id == "e1" }
            d.copy(einsaetze = d.einsaetze - e, papierkorb = d.papierkorb + Geloescht(e, geloescht))
        }
        a.ab()
        b.ab()
        assertNull(b.daten.einsaetze.firstOrNull { it.id == "e1" })
        assertEquals(geloescht, b.daten.papierkorb.single { it.einsatz.id == "e1" }.geloescht)

        // B holt ihn zurück → auch A hat ihn wieder.
        uhr += 1000
        b.aendern { d ->
            val g = d.papierkorb.single()
            d.copy(einsaetze = d.einsaetze + g.einsatz, papierkorb = emptyList())
        }
        b.ab()
        a.ab()
        assertNotNull(a.daten.einsaetze.firstOrNull { it.id == "e1" })
        assertTrue(a.daten.papierkorb.isEmpty())

        // A löscht ihn endgültig (Papierkorb leeren) → bei B ganz weg, auf dem Server nur ein Grabstein.
        uhr += 1000
        a.aendern { d -> d.copy(einsaetze = d.einsaetze.filterNot { it.id == "e1" }) }
        a.ab()
        b.ab()
        assertNull(b.daten.einsaetze.firstOrNull { it.id == "e1" })
        assertTrue(b.daten.papierkorb.isEmpty())
        val grab = server.zeilen().getValue("einsatz:e1")
        assertNull(grab.daten)
        assertTrue(grab.geloescht > 0)
        gleich(a, b)
    }

    @Test
    fun diensteUndVorlagenLoeschen() {
        val (a, b) = zweiHandys()
        uhr += 1000
        a.aendern { d -> d.copy(dienste = emptyList(), vorlagen = emptyList()) }
        assertEquals(2, a.ab().geschickt)
        b.ab()
        assertTrue(b.daten.dienste.isEmpty())
        assertTrue(b.daten.vorlagen.isEmpty())
    }

    // ------------------------------------------------------------ Konflikte

    @Test
    fun beideAendernDenselbenEinsatzDieNeuereAenderungGewinnt() {
        val (a, b) = zweiHandys()
        uhr += 1000
        a.aendern { d -> d.copy(einsaetze = d.einsaetze.map { if (it.id == "e1") it.copy(ort = "Neudorf") else it }) }
        a.ab() // A bemerkt die Änderung jetzt
        uhr += 1000
        b.aendern { d -> d.copy(einsaetze = d.einsaetze.map { if (it.id == "e1") it.copy(ort = "Altdorf") else it }) }
        b.ab() // B ist neuer → gewinnt
        a.ab()
        assertEquals("Altdorf", a.daten.einsaetze.first { it.id == "e1" }.ort)
        gleich(a, b)

        // Umgekehrt: Der Server (KI) ist neuer als die Änderung hier, die noch nicht geschickt wurde.
        uhr += 1000
        a.offlineAendern { d -> d.copy(einsaetze = d.einsaetze.map { if (it.id == "e2") it.copy(krankenhaus = "Klinikum Musterstadt") else it }) }
        uhr += 1000
        val e2 = server.zeilen().getValue("einsatz:e2").daten!!
        server.schreiben("einsatz:e2", JsonObject(e2 + ("krankenhaus" to JsonPrimitive("Klinikum Beispielhausen"))))
        a.ab()
        assertEquals("Klinikum Beispielhausen", a.daten.einsaetze.first { it.id == "e2" }.krankenhaus)
        assertEquals(0, a.ab().geschickt)
    }

    @Test
    fun listenWerdenZusammengefuehrtStattUeberschrieben() {
        val (a, b) = zweiHandys()
        uhr += 1000
        a.offlineAendern { d -> d.mitListe(ListenTyp.ORTE, d.liste(ListenTyp.ORTE) + "Neudorf") }
        b.offlineAendern { d -> d.mitListe(ListenTyp.ORTE, d.liste(ListenTyp.ORTE).filterNot { it == "Beispielhausen" } + "Altdorf") }
        uhr += 1000
        b.ab()
        a.ab()
        b.ab()
        val erwartet = listOf("Musterstadt", "Altdorf", "Neudorf")
        assertEquals(erwartet, a.daten.liste(ListenTyp.ORTE))
        assertEquals(erwartet, b.daten.liste(ListenTyp.ORTE))

        // Besatzung: Qualifikation hier geändert, Person auf dem Server dazu → beides bleibt.
        uhr += 1000
        a.offlineAendern { d -> d.copy(besatzung = d.besatzung.map { if (it.name == "Ben Muster") it.copy(qualifikation = "Notfallsanitäter") else it }) }
        b.aendern { d -> d.copy(besatzung = d.besatzung + Person("Carla Fremd", "Sanitäter")) }
        b.ab()
        a.ab()
        b.ab()
        val namen = a.daten.besatzung.associate { it.name to it.qualifikation }
        assertEquals("Notfallsanitäter", namen["Ben Muster"])
        assertEquals("Sanitäter", namen["Carla Fremd"])
        gleich(a, b)
    }

    @Test
    fun zusammenfuehrenNachSchluessel() {
        val basis = listOf("Musterstadt", "Beispielhausen")
        // hier: Beispielhausen entfernt, Neudorf dazu; Server: Altdorf dazu
        val ergebnis = Zusammenfuehren.nachSchluessel(basis, listOf("Musterstadt", "Neudorf"), listOf("Musterstadt", "Beispielhausen", "Altdorf")) { it }
        assertEquals(listOf("Musterstadt", "Altdorf", "Neudorf"), ergebnis)
        // Groß-/Kleinschreibung zählt nicht doppelt
        assertEquals(1, Zusammenfuehren.nachSchluessel(emptyList(), listOf("neudorf"), listOf("Neudorf")) { it }.size)
        // Ohne Basis (erster Abgleich): Vereinigung
        assertEquals(listOf("A", "B", "C"), Zusammenfuehren.nachSchluessel(emptyList(), listOf("B", "C"), listOf("A", "B")) { it })
        // Stichwort hier geändert (Hinweis), auf dem Server unverändert → Fassung von hier
        val s = Stichwort("Atemnot", "Internistisch", "", "alt")
        val m = Zusammenfuehren.satz(
            Datensaetze.STICHWORTE,
            Datensaetze.stichworteJson(listOf(s)),
            Datensaetze.stichworteJson(listOf(s.copy(hinweis = "neu"))),
            Datensaetze.stichworteJson(listOf(s, Stichwort("Sturz"))),
        )
        assertEquals(listOf("neu", ""), Datensaetze.stichworteAus(m).map { it.hinweis })
    }

    // ------------------------------------------------------------ Erster Abgleich mit vorhandenen Daten

    @Test
    fun zweitesHandyMitEigenenDatenFuehrtZusammen() {
        val a = handy("a", beispielDaten())
        a.registrieren()
        a.ab()
        // B hat eigene Einsätze und eine eigene Ortsliste – nichts davon darf verloren gehen.
        val bDaten = AppDaten()
            .mitListe(ListenTyp.ORTE, listOf("Neudorf", "Musterstadt"))
            .copy(einsaetze = listOf(Einsatz(id = "b1", nummer = "300", datum = "2026-12-11", alarmzeit = "22:10", ort = "Neudorf")))
        val b = handy("b", bDaten)
        b.verbinden(a)
        assertTrue(b.ab().ok)
        a.ab()
        gleich(a, b)
        assertEquals(setOf("e1", "e2", "b1"), a.daten.einsaetze.map { it.id }.toSet())
        assertEquals(listOf("Musterstadt", "Beispielhausen", "Neudorf"), a.daten.liste(ListenTyp.ORTE))
    }

    @Test
    fun gleicherEinsatzBeimErstenAbgleichZaehltNachEigenerZeit() {
        val a = handy("a", beispielDaten())
        a.registrieren()
        a.ab()
        // B hat ein älteres Backup von A, aber e2 danach selbst geändert (neuer als auf dem Server).
        val alt = beispielDaten()
        val b = handy("b", alt.copy(einsaetze = alt.einsaetze.map { if (it.id == "e2") it.copy(ort = "Altdorf", geaendert = uhr + 50_000) else it.copy(ort = "Uralt", geaendert = 1L) }))
        b.verbinden(a)
        b.ab()
        a.ab()
        assertEquals("Altdorf", a.daten.einsaetze.first { it.id == "e2" }.ort)
        assertEquals("Musterstadt", b.daten.einsaetze.first { it.id == "e1" }.ort)
        gleich(a, b)
    }

    // ------------------------------------------------------------ Seiten, Fehler, Server neu

    @Test
    fun vieleDatensaetzeKommenInSeiten() {
        server.seite = 7
        val viele = (1..40).map { Einsatz(id = "v$it", nummer = "$it", datum = "2026-11-${(it % 28 + 1).toString().padStart(2, '0')}", alarmzeit = "10:00") }
        val a = handy("a", AppDaten().copy(einsaetze = viele))
        a.registrieren()
        assertTrue(a.ab().ok)
        val b = handy("b", AppDaten())
        b.verbinden(a)
        assertTrue(b.ab().ok)
        assertEquals(40, b.daten.einsaetze.size)
        gleich(a, b)
        assertTrue(server.anfragen.count { it == "POST /api/v1/abgleich" } > 8)
    }

    @Test
    fun ohneInternetBleibtAllesDaUndKommtSpaeter() {
        val (a, b) = zweiHandys()
        server.offline = true
        uhr += 1000
        a.aendern { d -> d.copy(einsaetze = d.einsaetze.map { if (it.id == "e1") it.copy(ende = "11:05") else it }) }
        val r = a.ab()
        assertFalse(r.ok)
        assertEquals(CloudFehler.Art.NETZ, r.fehler?.art)
        assertEquals(1, runBlocking { a.abgleicher.stand() }.ausstehend)
        server.offline = false
        assertTrue(a.ab().ok)
        b.ab()
        assertEquals("11:05", b.daten.einsaetze.first { it.id == "e1" }.ende)
    }

    @Test
    fun dauerhaftAbgelehntWirdNichtStaendigNeuGeschickt() {
        val (a, _) = zweiHandys()
        a.aendern { d -> d.copy(dienste = d.dienste + Dienst(id = "kaputt1", beginn = "2026-12-12T08:00")) }
        val r = a.ab()
        assertTrue(r.ok)
        assertEquals(1, runBlocking { a.abgleicher.stand() }.abgelehnt)
        val vorher = server.anfragen.size
        a.ab()
        // Nur noch ein Abruf, kein erneutes Schicken.
        assertEquals(1, server.anfragen.size - vorher)
    }

    @Test
    fun ungueltigerZugangWirdGemeldet() {
        val (a, _) = zweiHandys()
        server.kontoLoeschen()
        val r = a.ab()
        assertFalse(r.ok)
        assertEquals(CloudFehler.Art.ZUGANG, r.fehler?.art)
        // Die Daten auf dem Handy bleiben.
        assertEquals(2, a.daten.einsaetze.size)
    }

    @Test
    fun neuAufgesetzterServerBekommtAllesWieder() {
        val (a, _) = zweiHandys()
        server.zuruecksetzen()
        assertTrue(a.ab().ok)
        assertEquals(13, server.zeilen().size)
        assertEquals(2, a.daten.einsaetze.size)
    }

    // ------------------------------------------------------------ Zustand und Links

    @Test
    fun zustandUeberlebtNeustart() {
        val z = AbgleichZustand()
        z.zugang = CloudZugang("https://einsatz.example", "k".repeat(26), "ea_" + "k".repeat(26) + "_" + "x".repeat(43))
        z.stand = 42
        z.basis["einsatz:e1"] = Basis(3, "abc", 0)
        z.basis["liste:orte"] = Basis(5, "def", 0, Datensaetze.listeJson(listOf("Musterstadt")))
        z.ausstehend["einsatz:e2"] = Stempel(123, "fff")
        z.zuletzt = 99
        val neu = AbgleichZustand.aus(z.alsJson())
        assertEquals(z.zugang, neu.zugang)
        assertEquals(42, neu.stand)
        assertEquals(z.basis, neu.basis)
        assertEquals(z.ausstehend, neu.ausstehend)
        assertEquals(99, neu.zuletzt)
        // Kaputte Datei → leerer Zustand, kein Absturz
        assertNull(AbgleichZustand.aus("{kaputt").zugang)
    }

    @Test
    fun verbindungslinkUndAdresse() {
        val l = CloudApi.verbindungslink("Hier dein Link: https://einsatz-app-server.beispiel.workers.dev/#Ab3_x-9QrT. Viel Spaß")
        assertEquals("https://einsatz-app-server.beispiel.workers.dev", l?.server)
        assertEquals("Ab3_x-9QrT", l?.schluessel)
        assertNull(l?.token)
        val token = "ea_" + "abcdefghijklmnopqrstuvwxyz" + "_" + "A".repeat(43)
        val g = CloudApi.verbindungslink("https://einsatz.example/#$token")
        assertEquals(token, g?.token)
        assertNull(g?.schluessel)
        assertEquals("https://einsatz.example", CloudApi.serverAdresse("einsatz.example/"))
        assertEquals("http://localhost:8787", CloudApi.serverAdresse("http://localhost:8787"))
        assertNull(CloudApi.serverAdresse("http://einsatz.example"))
        assertNull(CloudApi.serverAdresse("kein server"))
        assertNull(CloudApi.serverAdresse("einsatz"))
        assertNull(CloudApi.verbindungslink("https://einsatz.example/ ohne Schlüssel"))
    }

    @Test
    fun falscherSchluesselBeimRegistrieren() {
        val e = runCatching {
            runBlocking { CloudApi.registrieren(server::http, "https://einsatz.example", "falsch", "Europe/Berlin") }
        }.exceptionOrNull()
        assertTrue(e is CloudFehler)
        assertEquals("falscher_schluessel", (e as CloudFehler).code)
    }

    @Test
    fun datensaetzeHinUndZurueck() {
        val d = beispielDaten()
        val alle = Datensaetze.alle(d)
        assertEquals(13, alle.size)
        // Jeder Datensatz kommt vom Server genau so zurück, wie er hier aussieht.
        for ((k, s) in alle) {
            val zurueck = Datensaetze.ausServer(k, s.daten, s.geloescht)
            assertEquals(k, s.pruefsumme, zurueck?.pruefsumme)
        }
        val leer = Datensaetze.uebernehmen(AppDaten(), alle)
        assertEquals(Datensaetze.alle(d).mapValues { it.value.pruefsumme }, Datensaetze.alle(leer).mapValues { it.value.pruefsumme })
    }

    // ------------------------------------------------------------ Hilfen

    private fun zweiHandys(): Pair<Handy, Handy> {
        val a = handy("a", beispielDaten())
        a.registrieren()
        a.ab()
        val b = handy("b", AppDaten())
        b.verbinden(a)
        b.ab()
        gleich(a, b)
        return a to b
    }

    private fun gleich(a: Handy, b: Handy) {
        assertEquals(
            Datensaetze.alle(a.daten).mapValues { it.value.daten.toString() },
            Datensaetze.alle(b.daten).mapValues { it.value.daten.toString() },
        )
    }

    private fun handy(name: String, daten: AppDaten) = Handy(server, name, daten) { uhr }

    private class Handy(val server: NachgebauterServer, name: String, var daten: AppDaten, uhr: () -> Long) {
        private val ordner = Files.createTempDirectory("abgleich-$name").toFile()
        val abgleicher = Abgleicher(
            ablage = AbgleichAblage(ordner.toOkioPath(), schreiben = { it() }),
            http = server::http,
            daten = { daten },
            uebernehmen = { f -> daten = f(daten) },
            zeitzone = { "Europe/Berlin" },
            jetzt = uhr,
        )
        var zugang: CloudZugang? = null

        fun registrieren() = runBlocking {
            val z = CloudApi.registrieren(server::http, "https://einsatz.example", NachgebauterServer.SCHLUESSEL, "Europe/Berlin")
            abgleicher.verbinden(z)
            zugang = z
        }

        fun verbinden(anderes: Handy) = runBlocking {
            val z = CloudApi.anmelden(server::http, "https://einsatz.example", anderes.zugang!!.token)
            abgleicher.verbinden(z)
            zugang = z
        }

        fun ab(): AbgleichErgebnis = runBlocking { abgleicher.abgleichen() }

        fun aendern(f: (AppDaten) -> AppDaten) {
            daten = f(daten)
        }

        /** Änderung, die die App schon bemerkt hat (Abgleich ohne Internet), bevor anderswo geändert wird. */
        fun offlineAendern(f: (AppDaten) -> AppDaten) {
            daten = f(daten)
            server.offline = true
            ab()
            server.offline = false
        }
    }

    private companion object {
        fun beispielDaten(): AppDaten = AppDaten()
            .mitListe(ListenTyp.ORTE, listOf("Musterstadt", "Beispielhausen"))
            .mitListe(ListenTyp.DRK, listOf("RTW 1", "KTW 2", "NEF 3"))
            .copy(
                einsaetze = listOf(
                    Einsatz(id = "e1", nummer = "101", datum = "2026-12-01", alarmzeit = "10:00", ort = "Musterstadt", stichwort = "Atemnot", erstellt = 500L, geaendert = 500L),
                    Einsatz(id = "e2", nummer = "102", datum = "2026-12-02", alarmzeit = "20:30", ort = "Beispielhausen", kilometer = 12.5, erstellt = 600L, geaendert = 600L),
                ),
                besatzung = listOf(Person("Anna Beispiel", "Rettungssanitäter"), Person("Ben Muster", "Sanitäter")),
                stichworte = listOf(Stichwort("Atemnot", "Internistisch")),
                dienste = listOf(Dienst(id = "d1", beginn = "2026-12-05T18:00", ende = "2026-12-06T06:00", fahrzeug = "RTW 1", erstellt = 700L, geaendert = 700L)),
                vorlagen = listOf(Vorlage(id = "v1", name = "Sanitätsdienst", werte = vorlagenWerte(Einsatz(ort = "Musterstadt", eigenesFahrzeug = "KTW 2")))),
            )
    }
}

/**
 * Nachbau der Abgleich-Schnittstelle des Servers (gleiche Regeln wie server/src/konto.ts, ohne die
 * Normalisierung der Daten). Speichert den JSON-Text so, wie das Handy ihn schickt.
 */
class NachgebauterServer(private val uhr: () -> Long) {
    class Zeile(val daten: JsonObject?, val geaendert: Long, val version: Long, val geloescht: Long)

    private class Konto(val token: String) {
        var zaehler = 0L
        val zeilen = LinkedHashMap<String, Zeile>()
        var kiSensibel = false

        /** Verbundene KI-Assistenten: ID → Name. */
        val ki = LinkedHashMap<String, String>()
    }

    /** So lange gilt ein neuer Kopplungscode (negativ: schon abgelaufen). */
    var codeGueltigMs = 600_000L

    /** Eine KI hat den Kopplungscode eingelöst (wie nach dem OAuth-Ablauf auf dem echten Server). */
    fun kiVerbinden(name: String) {
        val k = konten.values.single()
        k.ki["g${k.ki.size + 1}"] = name
    }

    private val konten = HashMap<String, Konto>()
    val anfragen = mutableListOf<String>()
    var offline = false
    var seite = 500
    var geloeschteKonten = 0
    val anzahlKonten: Int get() = konten.size

    /** Datensätze des (einzigen) Kontos. */
    fun zeilen(): Map<String, Zeile> = konten.values.single().zeilen

    /** Änderung direkt auf dem Server (wie durch die KI). */
    fun schreiben(schluessel: String, daten: JsonObject?, geloescht: Long = 0L) {
        val k = konten.values.single()
        k.zaehler++
        k.zeilen[schluessel] = Zeile(daten, uhr(), k.zaehler, geloescht)
    }

    fun kontoLoeschen() {
        konten.clear()
    }

    /** Server neu aufgesetzt: alle Daten weg, Zähler wieder bei 0. */
    fun zuruecksetzen() {
        val k = konten.values.single()
        k.zaehler = 0
        k.zeilen.clear()
    }

    @Suppress("UNUSED_PARAMETER")
    suspend fun http(methode: String, url: String, kopf: Map<String, String>, inhalt: String?): HttpAntwort {
        if (offline) throw IOException("Kein Internet")
        val pfad = "/" + url.substringAfter("://").substringAfter('/')
        anfragen += "$methode $pfad"
        if (methode == "POST" && pfad == "/api/v1/konten") {
            val o = jsonObjekt(inhalt.orEmpty())
            if (o.text("schluessel") != SCHLUESSEL) return antwort(403, """{"fehler":"falscher_schluessel","meldung":"Der Einrichtungsschlüssel stimmt nicht."}""")
            val id = ("konto" + "abcdefghijklmnopqrstuvwxyz"[konten.size % 26]).padEnd(26, 'z')
            val token = "ea_${id}_" + "s".repeat(43)
            konten[id] = Konto(token)
            return antwort(201, """{"konto":"$id","token":"$token"}""")
        }
        val token = kopf["Authorization"]?.removePrefix("Bearer ").orEmpty()
        val konto = konten.values.firstOrNull { it.token == token }
            ?: return antwort(401, """{"fehler":"nicht_angemeldet","meldung":"Unbekanntes Konto"}""")
        if (methode == "DELETE" && pfad.startsWith("/api/v1/ki/verbindungen/")) {
            val weg = konto.ki.remove(pfad.substringAfterLast('/')) != null
            return if (weg) antwort(200, """{"getrennt":true}""") else antwort(404, """{"fehler":"unbekannt","meldung":"Keine solche Verbindung"}""")
        }
        val kontoJson = { """{"konto":"x","ki_sensibel":${konto.kiSensibel},"zeitzone":"Europe/Berlin","anzahl":{"einsaetze":0}}""" }
        return when ("$methode $pfad") {
            "GET /api/v1/konto" -> antwort(200, kontoJson())
            "PUT /api/v1/konto/einstellungen" -> {
                konto.kiSensibel = jsonObjekt(inhalt.orEmpty()).wahr("ki_sensibel", konto.kiSensibel)
                antwort(200, kontoJson())
            }
            "POST /api/v1/ki/kopplungscode" -> antwort(200, """{"code":"12345678","gueltig_bis":${uhr() + codeGueltigMs}}""")
            "GET /api/v1/ki/verbindungen" -> antwort(
                200,
                """{"verbindungen":[""" + konto.ki.entries.joinToString(",") { (id, name) ->
                    """{"id":"$id","client":"$name","schreiben":true,"erstellt":${uhr()},"ablauf":null}"""
                } + "]}",
            )
            "GET /api/v1/ki/protokoll" -> antwort(200, """{"eintraege":[]}""")
            "POST /api/v1/abgleich" -> antwort(200, abgleich(konto, jsonObjekt(inhalt.orEmpty())).toString())
            "DELETE /api/v1/konto" -> {
                konten.values.remove(konto)
                geloeschteKonten++
                antwort(200, """{"geloescht":true}""")
            }
            else -> antwort(404, """{"fehler":"unbekannt","meldung":"Gibt es nicht"}""")
        }
    }

    private fun antwort(status: Int, text: String) = HttpAntwort(status, text)

    private fun abgleich(k: Konto, body: JsonObject): JsonObject {
        val jetzt = uhr()
        val stand = body.zahlLong("stand", 0L).coerceAtLeast(0L)
        val angenommen = mutableListOf<Pair<String, Long>>()
        val abgelehnt = mutableListOf<Pair<String, String>>()
        val mitschicken = LinkedHashSet<String>()
        for (roh in body.liste("aenderungen").objekte()) {
            val s = roh.text("schluessel")
            val gueltig = Regex("^(einsatz|dienst|vorlage|checkliste|nachweis):[A-Za-z0-9][A-Za-z0-9_.-]{0,99}$|^liste:(drk|hlr|kliniken|orte|alarmierung|rth)$|^besatzung$|^stichworte$|^ziele$").matches(s)
            if (!gueltig) {
                abgelehnt += s to "unbekannter_schluessel"
                continue
            }
            if (s.contains("kaputt")) {
                abgelehnt += s to "ungueltig: Test"
                continue
            }
            val geloescht = roh.zahlLong("geloescht", 0L)
            val basis = roh.zahlLong("basis", 0L)
            val geaendert = roh.zahlLong("geaendert", jetzt).coerceAtMost(jetzt)
            val streng = (roh["streng"] as? JsonPrimitive)?.booleanOrNull == true
            val daten = roh["daten"] as? JsonObject
            val loeschbar = listOf("einsatz:", "dienst:", "vorlage:", "checkliste:", "nachweis:").any { s.startsWith(it) }
            if (geloescht > 0 && !loeschbar) {
                abgelehnt += s to "ungueltig: Kann nicht gelöscht werden"
                continue
            }
            if (geloescht == 0L && daten == null) {
                abgelehnt += s to "ungueltig: Daten fehlen"
                continue
            }
            val gespeichert = if (geloescht > 0 && !s.startsWith("einsatz:")) null else daten
            val alt = k.zeilen[s]
            if (alt != null && alt.daten == gespeichert && alt.geloescht == geloescht) {
                angenommen += s to alt.version
                continue
            }
            if (alt != null && alt.version != basis && (streng || geaendert <= alt.geaendert)) {
                abgelehnt += s to "neuer_auf_server"
                mitschicken += s
                continue
            }
            k.zaehler++
            k.zeilen[s] = Zeile(gespeichert, geaendert, k.zaehler, geloescht)
            angenommen += s to k.zaehler
        }
        val vollstaendig = stand == 0L || stand > k.zaehler
        val von = if (vollstaendig) 0L else stand
        val eigene = angenommen.toMap()
        val zeilen = k.zeilen.entries.filter { it.value.version > von }.sortedBy { it.value.version }
        var mehr = false
        var neuerStand = k.zaehler
        val raus = mutableListOf<Pair<String, Zeile>>()
        for ((i, e) in zeilen.withIndex()) {
            if (i >= seite) {
                mehr = true
                neuerStand = zeilen[i - 1].value.version
                break
            }
            mitschicken.remove(e.key)
            if (eigene[e.key] == e.value.version) continue
            raus += e.key to e.value
        }
        for (s in mitschicken) k.zeilen[s]?.let { raus += s to it }
        return buildJsonObject {
            put("stand", neuerStand)
            put("vollstaendig", vollstaendig)
            put("mehr", mehr)
            putJsonArray("datensaetze") {
                for ((s, z) in raus) addJsonObject {
                    put("schluessel", s)
                    put("daten", z.daten ?: JsonNull)
                    put("geaendert", z.geaendert)
                    put("version", z.version)
                    put("geloescht", z.geloescht)
                }
            }
            putJsonArray("angenommen") { for ((s, v) in angenommen) addJsonObject { put("schluessel", s); put("version", v) } }
            putJsonArray("abgelehnt") { for ((s, g) in abgelehnt) addJsonObject { put("schluessel", s); put("grund", g) } }
            put("server_zeit", jetzt)
        }
    }

    companion object {
        const val SCHLUESSEL = "test-schluessel-1234"
    }
}
