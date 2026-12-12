package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.EinladungsCode
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.Konto
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Rechtliches
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
 * Einladen mit Code (1.7.0) im Zusammenspiel mit der App: Nachricht erstellen, beim Kollegen einfügen
 * oder per „Teilen“ empfangen, Vorschau, Ergänzen oder Ersetzen. Alle Namen und Orte sind ausgedacht.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class EinladungsCodeViewModelTest {

    private val planer = TestCoroutineScheduler()
    private val sammler = mutableListOf<Job>()

    @Before
    fun vorbereiten() {
        Dispatchers.setMain(UnconfinedTestDispatcher(planer))
    }

    @After
    fun aufraeumen() {
        sammler.forEach { it.cancel() }
        Dispatchers.resetMain()
    }

    @Test
    fun nachrichtKommtBeimKollegenGenauSoAn() {
        val sender = vm(geraet(senderDaten(), konto("Max", "Mustermann")))
        val nachricht = sender.einladungsNachricht(mitBesatzung = true)
        assertTrue(nachricht, nachricht.startsWith("Einladung von Max zur Einsatz-App"))
        assertTrue(nachricht, nachricht.contains("https://github.com/beispiel/einsatz-app/tree/HEAD/updates"))
        assertTrue(nachricht, nachricht.contains("„Einladungscode eingeben“"))
        assertTrue(nachricht, nachricht.contains("\nEinladungscode:\nEA1"))
        // Einsätze reisen niemals mit, auch nicht die Notizen daraus.
        assertFalse(nachricht.contains("4711"))

        val empfaengerDaten = AppDaten().mitListe(ListenTyp.ORTE, listOf("Neudorf")).copy(einsaetze = listOf(einsatz()))
        val empfaenger = vm(geraet(empfaengerDaten, konto("Carla", "Fremd")))
        val m = mitschreiben(empfaenger)
        empfaenger.textEmpfangen(nachricht)

        val e = empfaenger.einladungVorschau
        assertNotNull("Einladung erkannt", e)
        assertNull(empfaenger.alarmTextDialog)
        assertNull(empfaenger.einladungsCodeDialog)
        assertEquals("Max Mustermann", e!!.von)
        assertTrue(e.daten.einsaetze.isEmpty())
        assertEquals(senderDaten().liste(ListenTyp.DRK), e.daten.liste(ListenTyp.DRK))

        empfaenger.einladungUebernehmen(ersetzen = true)
        warten("Liste ersetzt") { empfaenger.daten.value.liste(ListenTyp.ORTE) == senderDaten().liste(ListenTyp.ORTE) }
        val d = empfaenger.daten.value
        ListenTyp.entries.forEach { assertEquals(it.name, senderDaten().liste(it), d.liste(it)) }
        assertEquals(senderDaten().stichworte, d.stichworte)
        assertEquals(senderDaten().besatzung, d.besatzung)
        assertEquals("Einsätze bleiben", listOf("e1" to "4711"), d.einsaetze.map { it.id to it.nummer })
        assertNull(empfaenger.einladungVorschau)
        warten("Meldung") { m.texte.contains("Liste von Max Mustermann übernommen") }
    }

    @Test
    fun ohneBesatzungBleibtDieEigeneUndErgaenzenFuehrtZusammen() {
        val sender = vm(geraet(senderDaten(), konto("Max", "Mustermann")))
        val nachricht = sender.einladungsNachricht(mitBesatzung = false)

        val eigeneBesatzung = listOf(Person("Carla Fremd", "Notfallsanitäterin"))
        val eigene = AppDaten()
            .mitListe(ListenTyp.ORTE, listOf("Neudorf", "Musterstadt"))
            .copy(besatzung = eigeneBesatzung, stichworte = listOf(Stichwort("Krampfanfall")))

        // Ersetzen: Listen vom Kollegen, Besatzung bleibt die eigene.
        val a = vm(geraet(eigene, konto("Carla", "Fremd")))
        a.textEmpfangen(nachricht)
        assertTrue(a.einladungVorschau!!.daten.besatzung.isEmpty())
        a.einladungUebernehmen(ersetzen = true)
        warten("ersetzt") { a.daten.value.liste(ListenTyp.ORTE) == senderDaten().liste(ListenTyp.ORTE) }
        assertEquals(eigeneBesatzung, a.daten.value.besatzung)
        assertEquals(senderDaten().stichworte, a.daten.value.stichworte)

        // Ergänzen: eigene Einträge bleiben, neue kommen dazu, nichts doppelt.
        val b = vm(geraet(eigene, konto("Carla", "Fremd")))
        assertTrue(b.einladungsCodeUebernehmen(nachricht))
        b.einladungUebernehmen(ersetzen = false)
        warten("ergänzt") { b.daten.value.liste(ListenTyp.ORTE).size == 3 }
        assertEquals(listOf("Neudorf", "Musterstadt", "Beispielhausen"), b.daten.value.liste(ListenTyp.ORTE))
        assertEquals(eigeneBesatzung, b.daten.value.besatzung)
        assertEquals(listOf("Krampfanfall", "Atemnot", "Sturz"), b.daten.value.stichworte.map { it.stichwort })
    }

    @Test
    fun dialogEingebenPruefenUndAbbrechen() {
        val sender = vm(geraet(senderDaten(), konto("Max", "Mustermann")))
        val code = sender.einladungsCode(mitBesatzung = true)
        val vm = vm(geraet(AppDaten(), konto("Carla", "Fremd")))

        vm.einladungsCodeOeffnen()
        assertEquals("", vm.einladungsCodeDialog)
        assertTrue(vm.einladungsCodeLesen("") is EinladungsCode.Ergebnis.KeinCode)
        assertTrue(vm.einladungsCodeLesen(code) is EinladungsCode.Ergebnis.Gelesen)
        assertTrue(vm.einladungsCodeLesen(code.dropLast(6)) is EinladungsCode.Ergebnis.Fehler)

        // Ohne gültigen Code bleibt der Dialog offen und es passiert nichts.
        assertFalse(vm.einladungsCodeUebernehmen("Hallo, wie geht's?"))
        assertFalse(vm.einladungsCodeUebernehmen(code.dropLast(6)))
        assertEquals("", vm.einladungsCodeDialog)
        assertNull(vm.einladungVorschau)

        // Auch klein geschrieben und in Vierergruppen – so, wie manche Handys es weitergeben.
        val gruppiert = code.lowercase().chunked(4).joinToString(" ")
        assertTrue(vm.einladungsCodeUebernehmen("Hier mein Code: $gruppiert Gruß Max"))
        assertNull(vm.einladungsCodeDialog)
        assertEquals("Max Mustermann", vm.einladungVorschau?.von)

        // Verwerfen ändert nichts an den eigenen Daten.
        vm.einladungVerwerfen()
        assertNull(vm.einladungVorschau)
        assertTrue(vm.daten.value.liste(ListenTyp.ORTE).isEmpty())

        vm.einladungsCodeOeffnen("vorbelegt")
        assertEquals("vorbelegt", vm.einladungsCodeDialog)
        vm.einladungsCodeSchliessen()
        assertNull(vm.einladungsCodeDialog)
    }

    @Test
    fun geteilterTextLandetAmRichtigenOrt() {
        val sender = vm(geraet(senderDaten(), konto("Max", "Mustermann")))
        val nachricht = sender.einladungsNachricht(mitBesatzung = true)
        val vm = vm(geraet(AppDaten(), konto("Carla", "Fremd")))

        // Ein gewöhnlicher Alarmtext bleibt ein Alarmtext.
        val alarm = "Einsatz für RTW 1: Musterstadt, Hauptstraße 1 – Atemnot, Alarm 10:42"
        vm.textEmpfangen(alarm)
        assertEquals(alarm, vm.alarmTextDialog)
        assertNull(vm.einladungVorschau)
        assertNull(vm.einladungsCodeDialog)
        vm.alarmTextSchliessen()

        // Auch wenn darin zufällig „EA1“ steht.
        val alarmMitEa1 = "EA1 RTW 1 an Leitstelle: Musterstadt, Hauptstraße 1"
        vm.textEmpfangen(alarmMitEa1)
        assertEquals(alarmMitEa1, vm.alarmTextDialog)
        assertNull(vm.einladungsCodeDialog)
        vm.alarmTextSchliessen()

        // Abgeschnittene Einladung: Dialog mit Hinweis statt Alarmtext.
        val kaputt = nachricht.dropLast(8)
        vm.textEmpfangen(kaputt)
        assertEquals(kaputt, vm.einladungsCodeDialog)
        assertTrue(vm.einladungsCodeLesen(kaputt) is EinladungsCode.Ergebnis.Fehler)
        assertNull(vm.alarmTextDialog)
        assertNull(vm.einladungVorschau)

        // Riesige Texte werden für den Alarmtext gekürzt.
        val lang = "Alarm " + "x".repeat(10_000)
        vm.einladungsCodeSchliessen()
        vm.textEmpfangen(lang)
        assertEquals(4000, vm.alarmTextDialog?.length)
        vm.alarmTextSchliessen()

        // „Alles löschen“ schließt auch diesen Dialog.
        vm.einladungsCodeOeffnen(kaputt)
        vm.allesLoeschen()
        assertNull(vm.einladungsCodeDialog)
        assertNull(vm.einladungVorschau)
    }

    @Test
    fun ohneNamenUndOhneEintraege() {
        val sender = vm(geraet(AppDaten(), konto = null))
        val nachricht = sender.einladungsNachricht(mitBesatzung = true)
        assertTrue(nachricht, nachricht.startsWith("Einladung zur Einsatz-App"))

        val vm = vm(geraet(AppDaten().mitListe(ListenTyp.ORTE, listOf("Neudorf")), konto("Carla", "Fremd")))
        val m = mitschreiben(vm)
        vm.textEmpfangen(nachricht)
        val e = vm.einladungVorschau
        assertNotNull(e)
        assertEquals("", e!!.von)
        assertEquals(0, e.anzahlListen)
        vm.einladungUebernehmen(ersetzen = false)
        warten("Meldung") { m.texte.contains("Einladung übernommen") }
        assertEquals(listOf("Neudorf"), vm.daten.value.liste(ListenTyp.ORTE))
    }

    // ------------------------------------------------------------------ Hilfen

    private fun mitschreiben(vm: AppViewModel): MitschriftCode {
        val m = MitschriftCode()
        sammler += CoroutineScope(Dispatchers.Unconfined).launch { vm.meldungen.collect { m.texte += it } }
        return m
    }

    private fun geraet(daten: AppDaten, konto: Konto?): GeraetCode {
        val p = GeraetCode(Files.createTempDirectory("einladungscode").toFile())
        Speicher(p.datenOrdner).speichern(daten)
        val werte = mutableMapOf<String, Any?>("update_geprueft" to System.currentTimeMillis())
        if (konto != null) {
            werte["konto"] = konto.alsJson()
            werte["angemeldet"] = true
        }
        p.einstellungen.setzen(werte)
        return p
    }

    private fun vm(p: GeraetCode): AppViewModel {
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
        fun konto(vorname: String, nachname: String) =
            Konto(vorname, nachname, "${vorname.lowercase()}@beispiel.de", "0171 2345678", 0L, Rechtliches.STAND, 1L)

        fun senderDaten(): AppDaten = AppDaten()
            .mitListe(ListenTyp.ORTE, listOf("Musterstadt", "Beispielhausen"))
            .mitListe(ListenTyp.ALARMIERUNG, listOf("NOTF 11", "NOTF 21"))
            .mitListe(ListenTyp.DRK, listOf("RTW 1", "KTW 2", "NEF 3"))
            .mitListe(ListenTyp.KLINIKEN, listOf("Klinikum Musterstadt"))
            .copy(
                stichworte = listOf(Stichwort("Atemnot"), Stichwort("Sturz")),
                besatzung = listOf(Person("Anna Beispiel", "Rettungssanitäterin"), Person("Ben Muster", "Notfallsanitäter")),
                einsaetze = listOf(einsatz()),
            )

        fun einsatz() = Einsatz(
            id = "e1",
            nummer = "4711",
            datum = "2026-11-03",
            alarmzeit = "10:00",
            ort = "Musterstadt",
            stichwort = "Atemnot",
        )
    }
}

private class MitschriftCode {
    val texte: MutableList<String> = Collections.synchronizedList(mutableListOf())
}

private class GeraetCode(ordner: File) : Plattform {
    override val datenOrdner: Path = ordner.toOkioPath()
    override val tempOrdner: Path = File(ordner, "tmp").toOkioPath()
    override val einstellungen = EinstellungenCode()
    override val system: String = "android"
    override val versionName: String = "1.7.0"
    override val versionNummer: Int = 9
    override val updateRepo: String = "beispiel/einsatz-app"
    override val updateDatei: String? = ".apk"
    override val istUpdate: Boolean = false

    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) {}

    override suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort = throw IOException("Kein Internet im Test")

    override fun erinnerungEntfernen(einsatzId: String) {}

    override suspend fun updateBereit(update: VerfuegbaresUpdate): Boolean = false
}

private class EinstellungenCode : Einstellungen {
    private val werte = Collections.synchronizedMap(HashMap<String, Any?>())
    override fun text(name: String, sonst: String): String = werte[name] as? String ?: sonst
    override fun zahl(name: String, sonst: Long): Long = (werte[name] as? Number)?.toLong() ?: sonst
    override fun wahr(name: String, sonst: Boolean): Boolean = werte[name] as? Boolean ?: sonst
    override fun setzen(werte: Map<String, Any?>) {
        werte.forEach { (k, v) -> if (v == null) this.werte.remove(k) else this.werte[k] = v }
    }
}
