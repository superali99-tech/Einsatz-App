package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.Collections

/**
 * „Cloud & KI“ im Zusammenspiel mit der App (1.8.0): Verbindungslink einfügen, automatischer
 * Abgleich nach Änderungen, zweites Gerät mit Gerätelink, „Alle Daten löschen“. Mit dem
 * nachgebauten Server aus [AbgleichTest]; alle Namen und Orte sind ausgedacht.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CloudViewModelTest {

    private val planer = TestCoroutineScheduler()
    private val server = NachgebauterServer { System.currentTimeMillis() }

    @Before
    fun vorbereiten() {
        Dispatchers.setMain(UnconfinedTestDispatcher(planer))
    }

    @After
    fun aufraeumen() {
        Dispatchers.resetMain()
    }

    @Test
    fun verbindenAbgleichenUndZweitesGeraet() {
        val vm = vm(CloudGeraet(server), startDaten())
        assertNull(vm.cloud.zugang)

        vm.cloud.verbinden("Dein Link: https://einsatz.example/#${NachgebauterServer.SCHLUESSEL}")
        warten("verbunden und abgeglichen") { vm.cloud.zugang != null && !vm.cloud.verbindet && server.zeilen().size == 9 }
        assertNull(vm.cloud.verbindenFehler)
        assertEquals("https://einsatz.example/mcp", vm.cloud.mcpAdresse)
        assertTrue(vm.cloud.stand.verbunden)

        // Eine Änderung in der App geht nach kurzer Wartezeit von selbst zum Server.
        assertNull(vm.listeHinzufuegen(ListenTyp.ORTE, "Neudorf"))
        planer.advanceTimeBy(CloudSteuerung.WARTEN_MS + 100)
        warten("Änderung auf dem Server") { server.zeilen()["liste:orte"]?.daten.toString().contains("Neudorf") }

        // Zweites Gerät mit dem Gerätelink: bekommt alles, eigene Daten bleiben.
        val link = vm.cloud.geraetelink()
        assertNotNull(link)
        val zweites = vm(CloudGeraet(server), AppDaten().copy(einsaetze = listOf(Einsatz(id = "z1", nummer = "900", datum = "2026-12-11", alarmzeit = "07:45"))))
        zweites.cloud.verbinden(link!!)
        warten("zweites Gerät abgeglichen") { zweites.daten.value.einsaetze.size == 2 && !zweites.cloud.verbindet }
        assertTrue(zweites.daten.value.liste(ListenTyp.ORTE).contains("Neudorf"))
        // … und das erste bekommt den Einsatz des zweiten beim nächsten Abgleich.
        vm.cloud.jetztAbgleichen()
        warten("erstes Gerät hat z1") { vm.daten.value.einsaetze.any { it.id == "z1" } }
    }

    @Test
    fun falscherSchluesselUndUngueltigeEingabe() {
        val vm = vm(CloudGeraet(server), startDaten())
        vm.cloud.verbinden("nur Text ohne Link")
        assertNotNull(vm.cloud.verbindenFehler)
        vm.cloud.verbinden("https://einsatz.example/#falsch")
        warten("Fehler") { !vm.cloud.verbindet && vm.cloud.verbindenFehler != null }
        assertEquals("Der Schlüssel im Link stimmt nicht.", vm.cloud.verbindenFehler)
        assertNull(vm.cloud.zugang)
    }

    @Test
    fun allesLoeschenLoeschtAuchAufDemServerOhneLoeschungenZuSchicken() {
        val geraet = CloudGeraet(server)
        val vm = vm(geraet, startDaten())
        vm.cloud.verbinden("https://einsatz.example/#${NachgebauterServer.SCHLUESSEL}")
        warten("verbunden") { vm.cloud.zugang != null && !vm.cloud.verbindet && server.zeilen().size == 9 }
        val abgleiche = server.anfragen.count { it == "POST /api/v1/abgleich" }

        vm.allesLoeschen()
        warten("Konto auf dem Server gelöscht") { server.geloeschteKonten == 1 }
        planer.advanceTimeBy(CloudSteuerung.WARTEN_MS * 3)
        Thread.sleep(200)
        assertNull(vm.cloud.zugang)
        assertFalse(vm.cloud.stand.verbunden)
        // Nach dem Löschen wurde nichts mehr abgeglichen (also auch keine Löschungen geschickt).
        assertEquals(abgleiche, server.anfragen.count { it == "POST /api/v1/abgleich" })
        warten("Zustandsdatei gelöscht") { !File(geraet.ordner, "abgleich.json").exists() }
    }

    @Test
    fun verbindungBleibtNachNeustart() {
        val geraet = CloudGeraet(server)
        val vm = vm(geraet, startDaten())
        vm.cloud.verbinden("https://einsatz.example/#${NachgebauterServer.SCHLUESSEL}")
        warten("verbunden") { vm.cloud.zugang != null && !vm.cloud.verbindet && server.zeilen().size == 9 }
        warten("Zustand gespeichert") { File(geraet.ordner, "abgleich.json").exists() }

        // Neustart: Die KI hat inzwischen einen Einsatz angelegt.
        server.schreiben("einsatz:ki7", JsonFormat.einsatzJson(Einsatz(id = "ki7", nummer = "777", datum = "2026-12-12", alarmzeit = "09:30")))
        val neu = AppViewModel(geraet)
        warten("geladen und abgeglichen") { neu.geladen && neu.daten.value.einsaetze.any { it.id == "ki7" } }
        assertNotNull(neu.cloud.zugang)
    }

    private fun vm(p: CloudGeraet, daten: AppDaten): AppViewModel {
        Speicher(p.ordner.toOkioPath()).speichern(daten)
        val vm = AppViewModel(p)
        warten("Daten geladen") { vm.geladen }
        return vm
    }

    private fun warten(was: String, bedingung: () -> Boolean) {
        val bis = System.currentTimeMillis() + 20_000
        while (!bedingung() && System.currentTimeMillis() < bis) Thread.sleep(10)
        assertTrue("Zeitüberschreitung: $was", bedingung())
    }

    private companion object {
        /** 1 Einsatz, 6 Listen, Besatzung, Stichwörter = 9 Datensätze. */
        fun startDaten(): AppDaten = AppDaten()
            .mitListe(ListenTyp.ORTE, listOf("Musterstadt", "Beispielhausen"))
            .copy(
                einsaetze = listOf(
                    Einsatz(id = "e1", nummer = "101", datum = "2026-12-01", alarmzeit = "10:00", ort = "Musterstadt"),
                ),
            )
    }
}

/** Gerät für die Cloud-Tests: Internet geht nur zum nachgebauten Server. */
private class CloudGeraet(private val server: NachgebauterServer) : Plattform {
    val ordner: File = Files.createTempDirectory("cloud").toFile()
    override val datenOrdner: Path = ordner.toOkioPath()
    override val tempOrdner: Path = File(ordner, "tmp").toOkioPath()
    override val einstellungen = CloudEinstellungen()
    override val system: String = "android"
    override val versionName: String = "1.8.0"
    override val versionNummer: Int = 10
    override val updateRepo: String = ""
    override val updateDatei: String? = ".apk"
    override val istUpdate: Boolean = false

    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) {}

    override suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort = throw IOException("Kein Internet im Test")

    override suspend fun http(methode: String, url: String, kopfzeilen: Map<String, String>, inhalt: String?): HttpAntwort =
        // Der nachgebaute Server ist nicht für gleichzeitige Anfragen gebaut.
        synchronized(server) { runBlocking { server.http(methode, url, kopfzeilen, inhalt) } }

    override suspend fun updateBereit(update: VerfuegbaresUpdate): Boolean = false
}

private class CloudEinstellungen : Einstellungen {
    private val werte = Collections.synchronizedMap(HashMap<String, Any?>())
    override fun text(name: String, sonst: String): String = werte[name] as? String ?: sonst
    override fun zahl(name: String, sonst: Long): Long = (werte[name] as? Number)?.toLong() ?: sonst
    override fun wahr(name: String, sonst: Boolean): Boolean = werte[name] as? Boolean ?: sonst
    override fun setzen(werte: Map<String, Any?>) {
        werte.forEach { (k, v) -> if (v == null) this.werte.remove(k) else this.werte[k] = v }
    }
}
