package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.Konto
import de.firstresponder.einsatzstatistik.data.Rechtliches
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.update.Aktualisierung
import de.firstresponder.einsatzstatistik.update.UpdateSchluessel
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

/**
 * Automatische Updates: Die App lädt eine gefundene Version selbst und installiert sie, sobald man
 * die App verlässt – nie während eines Einsatzes. Fehlt die Erlaubnis oder klappt es nicht still,
 * fragt sie einmal.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AutomatischesUpdateTest {

    private val haupt = TestHaupt()

    @Before
    fun vorbereiten() {
        haupt.starten(UnconfinedTestDispatcher())
    }

    @After
    fun aufraeumen() {
        haupt.beenden()
    }

    private val neu = VerfuegbaresUpdate(
        version = "1.5.0",
        titel = "Version 1.5.0",
        hinweise = "• Neue Statistik",
        seite = "https://github.com/beispiel/app/tree/HEAD/updates",
        download = "https://raw.githubusercontent.com/beispiel/app/HEAD/updates/Einsatz-App-1.5.0.apk",
        sha256 = "ab".repeat(32),
        groesse = 2_000_000L,
    )

    /** Gerät, auf dem 1.4.0 läuft und 1.5.0 schon gefunden wurde (eben erst nachgesehen). */
    private fun plattform(system: String = "android"): TestGeraet {
        val p = TestGeraet(Files.createTempDirectory("update").toFile(), system)
        Speicher(p.datenOrdner).speichern(AppDaten.mitVorgaben())
        p.einstellungen.setzen(
            mapOf(
                "update_gefunden" to Aktualisierung.alsJson(neu),
                "update_geprueft" to System.currentTimeMillis(),
                "konto" to Konto("Max", "Mustermann", "max@beispiel.de", "0171 2345678", 0L, Rechtliches.STAND, 1L).alsJson(),
                "angemeldet" to true,
            ),
        )
        return p
    }

    private fun vm(p: TestGeraet): AppViewModel {
        val vm = haupt.vm(p)
        val bis = System.currentTimeMillis() + 10_000
        while (!vm.geladen && System.currentTimeMillis() < bis) Thread.sleep(10)
        check(vm.geladen) { "Daten wurden nicht geladen" }
        assertEquals("1.5.0", vm.update?.version)
        return vm
    }

    @Test
    fun laedtSelbstUndInstalliertBeimVerlassen() {
        val p = plattform()
        val vm = vm(p)
        vm.appSichtbar()
        assertEquals(1, p.ladeVersuche)
        assertTrue(vm.updateBereit && vm.updateOhneNachfrage)
        assertFalse("Kein Dialog – das Update kommt von selbst", vm.updateDialogOffen)

        // Datei wählen, Teilen …: man kommt gleich zurück, also nicht installieren.
        vm.appVerlassen(extern = true)
        assertTrue(p.installationen.isEmpty())

        vm.appSichtbar()
        vm.appVerlassen()
        assertEquals(listOf("1.5.0" to true), p.installationen)
        assertEquals("1.5.0", p.einstellungen.text(UpdateSchluessel.STILL, ""))
        assertTrue(vm.updateWirdInstalliert)

        // Pro Version nur ein Versuch ohne Nachfrage.
        vm.appSichtbar()
        vm.appVerlassen()
        assertEquals(1, p.installationen.size)
    }

    @Test
    fun nieWaehrendEinesEinsatzes() {
        val p = plattform()
        Speicher(p.datenOrdner).entwurfSpeichern(
            Entwurf(Einsatz(nummer = "7", datum = "2026-12-11", alarmzeit = "10:00"), neu = true, laufend = true),
        )
        val vm = vm(p)
        assertTrue(vm.entwurfLaeuft)
        vm.appSichtbar()
        assertTrue(vm.updateBereit)
        vm.appVerlassen()
        assertTrue("Während des Einsatzes wird nichts installiert", p.installationen.isEmpty())

        // Einsatz vorbei: beim nächsten Verlassen kommt das Update.
        vm.appSichtbar()
        vm.entwurfSchliessen()
        vm.appVerlassen()
        assertEquals(listOf("1.5.0" to true), p.installationen)
    }

    @Test
    fun nichtBeiOffenemFormular() {
        val p = plattform()
        val vm = vm(p)
        vm.appSichtbar()
        vm.neuerEinsatz()
        assertTrue(vm.editorSichtbar)
        vm.appVerlassen()
        assertTrue(p.installationen.isEmpty())
    }

    @Test
    fun ohneErlaubnisFragtDieAppEinmal() {
        val p = plattform().apply { erlaubnisFehlt = true }
        val vm = vm(p)
        assertTrue(vm.updateErlaubnisZeigen)
        vm.appSichtbar()
        assertTrue(vm.updateBereit && !vm.updateOhneNachfrage)
        assertTrue("„Version 1.5.0 ist bereit“", vm.updateDialogOffen)
        vm.updateDialogSchliessen()
        vm.appVerlassen()
        assertTrue(p.installationen.isEmpty())
        vm.appSichtbar()
        assertFalse("Pro Sitzung nur einmal fragen", vm.updateDialogOffen)

        // „Jetzt installieren“: die Installation von Android öffnet sich.
        vm.aktualisieren()
        assertEquals(listOf("1.5.0" to false), p.installationen)

        // Einmal erlaubt: Danach kommen Updates ohne Nachfrage.
        vm.updateErlaubnisOeffnen()
        assertEquals(1, p.erlaubnisGeoeffnet)
        p.erlaubnisFehlt = false
        vm.appSichtbar()
        assertTrue(vm.updateOhneNachfrage)
        assertFalse(vm.updateErlaubnisZeigen)
    }

    @Test
    fun vorAndroid12FragtDieApp() {
        val p = plattform().apply { stillMoeglich = false }
        val vm = vm(p)
        assertFalse("Hinweis „Einmal erlauben“ bringt hier nichts", vm.updateErlaubnisZeigen)
        vm.appSichtbar()
        assertTrue(vm.updateDialogOffen)
        vm.appVerlassen()
        assertTrue(p.installationen.isEmpty())
    }

    @Test
    fun klapptEsNichtStillFragtDieApp() {
        val p = plattform().apply {
            geladen = true
            einstellungen.setzen(
                mapOf(
                    UpdateSchluessel.STILL to "1.5.0",
                    UpdateSchluessel.STILL_ZEIT to System.currentTimeMillis() - 5_000,
                    UpdateSchluessel.STILL_FEHLER to "1.5.0|Android möchte vorher nachfragen",
                ),
            )
        }
        val vm = vm(p)
        vm.appSichtbar()
        assertTrue(vm.updateStillGescheitert)
        assertTrue(vm.updateFehler.orEmpty().contains("Android möchte vorher nachfragen"))
        assertTrue(vm.updateDialogOffen)
        vm.appVerlassen()
        assertTrue(p.installationen.isEmpty())
    }

    @Test
    fun kurzNachDemStartGiltEsAlsLaufend() {
        val p = plattform().apply {
            geladen = true
            einstellungen.setzen(mapOf(UpdateSchluessel.STILL to "1.5.0", UpdateSchluessel.STILL_ZEIT to System.currentTimeMillis()))
        }
        val vm = vm(p)
        vm.appSichtbar()
        assertTrue(vm.updateWirdInstalliert)
        assertFalse(vm.updateStillGescheitert)
        assertFalse(vm.updateDialogOffen)
    }

    @Test
    fun ladefehlerWirdGezeigtUndNichtStaendigWiederholt() {
        val p = plattform().apply { ladeFehler = "Keine Internetverbindung – bitte später noch einmal versuchen." }
        val vm = vm(p)
        vm.appSichtbar()
        assertEquals(1, p.ladeVersuche)
        assertEquals(p.ladeFehler, vm.updateFehler)
        assertFalse(vm.updateBereit)
        vm.appVerlassen()
        vm.appSichtbar()
        assertEquals("Höchstens einmal pro Stunde neu versuchen", 1, p.ladeVersuche)

        assertFalse("Im Hintergrund geht kein Fenster auf", vm.updateBalkenOffen)

        // Von Hand: Das Fenster mit dem Balken nennt den Grund, statt einfach zu verschwinden.
        vm.aktualisieren()
        assertEquals(2, p.ladeVersuche)
        assertTrue(vm.updateBalkenOffen && !vm.updateLaedt)
        assertEquals(p.ladeFehler, vm.updateFehler)

        // „Nochmal versuchen“ lädt sofort und öffnet danach die Installation.
        p.ladeFehler = null
        vm.aktualisieren()
        assertFalse(vm.updateBalkenOffen)
        assertEquals(3, p.ladeVersuche)
        assertEquals(listOf("1.5.0" to false), p.installationen)
    }

    @Test
    fun ausgeschaltetPassiertNichtsVonSelbst() {
        val p = plattform().apply { einstellungen.setzen(mapOf("update_automatisch" to false)) }
        val vm = vm(p)
        vm.appSichtbar()
        vm.appVerlassen()
        assertEquals(0, p.ladeVersuche)
        assertTrue(p.installationen.isEmpty())
        assertFalse(vm.updateErlaubnisZeigen)
    }

    @Test
    fun iPhoneLaedtNichtsSelbst() {
        val p = plattform(system = "ios")
        val vm = vm(p)
        vm.appSichtbar()
        vm.appVerlassen()
        assertFalse(vm.updateDirekt)
        assertEquals(0, p.ladeVersuche)
        assertTrue(p.installationen.isEmpty())
    }

    @Test
    fun allesLoeschenVergisstDasUpdate() {
        val p = plattform()
        val vm = vm(p)
        vm.appSichtbar()
        assertTrue(vm.updateBereit)
        vm.allesLoeschen()
        assertFalse(vm.updateBereit)
        assertEquals(null, vm.update)
        assertNotNull(p.einstellungen.werte)
        assertTrue(p.einstellungen.werte.keys.none { it.startsWith("update_") })
    }
}

/** Ein Gerät für die Tests: lädt und installiert nur zum Schein. */
private class TestGeraet(ordner: File, override val system: String) : Plattform {
    override val datenOrdner: Path = ordner.toOkioPath()
    override val tempOrdner: Path = File(ordner, "tmp").toOkioPath()
    override val einstellungen = MerkEinstellungen()
    override val versionName: String = "1.4.0"
    override val versionNummer: Int = 6
    override val updateRepo: String = "beispiel/app"
    override val updateDatei: String? = if (system == "ios") null else ".apk"
    override val istUpdate: Boolean = false
    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) = Unit
    override suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort = throw IOException("Kein Internet im Test")

    var stillMoeglich = true
    var erlaubnisFehlt = false
    var erlaubnisGeoeffnet = 0
    var geladen = false
    var ladeFehler: String? = null
    var ladeVersuche = 0
    val installationen = mutableListOf<Pair<String, Boolean>>()

    override val kannUpdateInstallieren: Boolean get() = system != "ios"
    override val updateStillMoeglich: Boolean get() = stillMoeglich
    override val updateErlaubnisFehlt: Boolean get() = erlaubnisFehlt
    override fun updateErlaubnisOeffnen() {
        erlaubnisGeoeffnet++
    }

    override suspend fun updateBereit(update: VerfuegbaresUpdate): Boolean = geladen

    override suspend fun updateLaden(update: VerfuegbaresUpdate, fortschritt: (Float?) -> Unit) {
        ladeVersuche++
        ladeFehler?.let { throw IOException(it) }
        fortschritt(0.5f)
        geladen = true
    }

    override suspend fun updateInstallieren(update: VerfuegbaresUpdate, still: Boolean) {
        installationen += update.version to still
    }
}

private class MerkEinstellungen : Einstellungen {
    val werte = HashMap<String, Any?>()
    override fun text(name: String, sonst: String): String = werte[name] as? String ?: sonst
    override fun zahl(name: String, sonst: Long): Long = (werte[name] as? Number)?.toLong() ?: sonst
    override fun wahr(name: String, sonst: Boolean): Boolean = werte[name] as? Boolean ?: sonst
    override fun setzen(werte: Map<String, Any?>) {
        werte.forEach { (k, v) -> if (v == null) this.werte.remove(k) else this.werte[k] = v }
    }
}
