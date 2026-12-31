package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.logik.fastGleich
import de.firstresponder.einsatzstatistik.logik.funktionenSuchen
import de.firstresponder.einsatzstatistik.plattform.Einstellungen
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.ui.Bereich
import de.firstresponder.einsatzstatistik.ui.Funktion
import de.firstresponder.einsatzstatistik.ui.MehrWege
import de.firstresponder.einsatzstatistik.ui.funktionen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.nio.file.Files

/** Funktionssuche unter „Mehr“: findet jede Funktion auch mit Alltagswörtern und Tippfehlern. */
@OptIn(ExperimentalCoroutinesApi::class)
class FunktionsSucheTest {

    private val haupt = TestHaupt()

    @Before
    fun vorbereiten() = haupt.starten(UnconfinedTestDispatcher())

    @After
    fun aufraeumen() = haupt.beenden()

    private fun vm(alles: Boolean = true) = AppViewModel(SuchGeraet(alles))

    private fun titel(eingabe: String, alle: List<Funktion> = funktionen(vm())): List<String> =
        funktionenSuchen(alle, eingabe).map { it.titel }

    @Test
    fun alltagswoerterFuehrenZurRichtigenFunktion() {
        val alle = funktionen(vm())
        val erwartet = mapOf(
            "backup" to "Backup speichern",
            "Sicherung" to "Automatische Sicherung",
            "schrift" to "Schriftgröße",
            "schriftgroesse" to "Schriftgröße",
            "SCHRIFTGRÖSSE" to "Schriftgröße",
            "dunkel" to "Hell oder dunkel",
            "darkmode" to "Hell oder dunkel",
            "fingerabdruck" to "App-Sperre",
            "excel" to "Excel-Datei exportieren",
            "import" to "Datei öffnen (Import)",
            "papierkorb" to "Papierkorb",
            "gelöscht" to "Papierkorb",
            "update" to "Nach Updates suchen",
            "chatgpt" to "KI verbinden",
            "datenschutz" to "Datenschutzerklärung",
            "impressum" to "Nutzungsbedingungen",
            "hubschrauber" to "RTH / ITH",
            "abmelden" to "Abmelden",
            "pdf" to "Bericht als PDF",
            "handschuhe" to "Große Knöpfe",
            "divera" to "Alarm-App koppeln",
            "wo ist der Kalender" to "Kalender",
            "wie kann ich ein Backup machen" to "Backup speichern",
        )
        erwartet.forEach { (eingabe, ziel) ->
            val treffer = titel(eingabe, alle)
            assertTrue("„$eingabe“ → $treffer", ziel in treffer.take(3))
        }
    }

    @Test
    fun tippfehlerSindErlaubt() {
        assertTrue("Backup speichern" in titel("bakcup"))
        assertTrue("Papierkorb" in titel("papirkorb"))
        assertTrue("Statistik" in titel("statisitk"))
        assertTrue(fastGleich("backup", "backup") && fastGleich("bakcup", "backup") && fastGleich("bacup", "backup"))
        assertTrue(fastGleich("backupp", "backup") && fastGleich("bacxup", "backup"))
        assertFalse(fastGleich("bkcaup", "backup"))
        assertFalse(fastGleich("bak", "backup"))
    }

    @Test
    fun allesWasNichtPasstWirdNichtGezeigt() {
        assertEquals(emptyList<String>(), titel("pizza"))
        assertEquals("Jedes Wort muss passen", emptyList<String>(), titel("backup pizza"))
        assertEquals(emptyList<String>(), titel("   "))
        assertEquals(emptyList<String>(), titel("?!"))
        assertTrue("Zwei Wörter grenzen ein", titel("backup passwort").first() == "Backup mit Passwort")
    }

    @Test
    fun nurWasEsAufDemHandyGibt() {
        val alle = funktionen(vm(alles = false)).map { it.titel }
        listOf("Alarm-App koppeln", "GPS: Kilometer & Ort", "Kalender", "Widget").forEach { assertFalse(it, it in alle) }
        val mitAllem = funktionen(vm()).map { it.titel }
        listOf("Alarm-App koppeln", "GPS: Kilometer & Ort", "Kalender", "Widget").forEach { assertTrue(it, it in mitAllem) }
        assertEquals("Jeder Name nur einmal", mitAllem.size, mitAllem.toSet().size)
    }

    /** Jeder Treffer muss auch wirklich etwas öffnen. */
    @Test
    fun jederTrefferOeffnetEtwas() {
        funktionen(vm()).forEach { vorlage ->
            val vm = vm()
            var geoeffnet = false
            val wege = MehrWege(vm, { geoeffnet = true }, { geoeffnet = true }, { geoeffnet = true }, { geoeffnet = true })
            funktionen(vm).first { it.titel == vorlage.titel }.oeffnen(wege)
            val offen = geoeffnet || vm.mehrSeite != null || vm.editorSichtbar || vm.spracheOffen || vm.alarmTextDialog != null ||
                vm.dienstSeiteOffen || vm.extraSeite != null || vm.papierkorbOffen || vm.datenCheckOffen || vm.cloudSeiteOffen ||
                vm.einladungsCodeDialog != null || vm.rechtsSeite != null || vm.neuigkeitenZeigen
            assertTrue("„${vorlage.titel}“ öffnet nichts", offen)
        }
    }

    @Test
    fun zurueckFuehrtZurSucheUndMehrZurUebersicht() {
        val vm = vm()
        vm.mehrSuche = "schrift"
        funktionen(vm).first { it.titel == "Schriftgröße" }.oeffnen(MehrWege(vm))
        assertEquals(MehrSeite.AUSSEHEN, vm.mehrSeite)
        assertEquals(MehrKarte.GROESSE, vm.mehrKarte)
        vm.mehrSeiteSchliessen()
        assertNull(vm.mehrSeite)
        assertNull(vm.mehrKarte)
        assertEquals("schrift", vm.mehrSuche)
        vm.mehrSeiteOeffnen(MehrSeite.DATEN)
        assertNull("Über die Kachel leuchtet nichts", vm.mehrKarte)
        vm.mehrUebersicht()
        assertNull(vm.mehrSeite)
        assertEquals("", vm.mehrSuche)
    }

    @Test
    fun stammdatenOeffnenDieRichtigeListe() {
        val vm = vm()
        var bereich: Bereich? = null
        funktionen(vm).first { it.titel == "Besatzung" }.oeffnen(MehrWege(vm, bereich = { bereich = it }))
        assertEquals(Bereich.STAMMDATEN, bereich)
        assertEquals("besatzung", vm.stammdatenSeite)
        vm.stammdatenSeiteGezeigt()
        assertNull(vm.stammdatenSeite)
    }
}

/** Handy, auf dem es alles gibt ([alles]) – oder nichts davon. */
private class SuchGeraet(private val alles: Boolean) : Plattform {
    private val ordner = Files.createTempDirectory("suche").toFile()
    override val datenOrdner: Path = ordner.toOkioPath()
    override val tempOrdner: Path = datenOrdner / "tmp"
    override val einstellungen = object : Einstellungen {
        override fun text(name: String, sonst: String): String = sonst
        override fun zahl(name: String, sonst: Long): Long = sonst
        override fun wahr(name: String, sonst: Boolean): Boolean = sonst
        override fun setzen(werte: Map<String, Any?>) = Unit
    }
    override val system: String = "android"
    override val versionName: String = "1.4.0"
    override val versionNummer: Int = 6
    override val updateRepo: String = "beispiel/app"
    override val updateDatei: String = ".apk"
    override val istUpdate: Boolean = false
    override val gpsMoeglich: Boolean get() = alles
    override val alarmKopplungMoeglich: Boolean get() = alles
    override val widgetMoeglich: Boolean get() = alles
    override val kalenderMoeglich: Boolean get() = alles
    override fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean) = Unit
    override suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort = throw IOException("Kein Internet im Test")
}
