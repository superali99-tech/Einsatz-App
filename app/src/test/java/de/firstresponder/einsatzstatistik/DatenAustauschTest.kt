package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.data.Vorgaben
import de.firstresponder.einsatzstatistik.excel.EINSATZ_SPALTEN
import de.firstresponder.einsatzstatistik.excel.ExcelExport
import de.firstresponder.einsatzstatistik.excel.ExcelImport
import de.firstresponder.einsatzstatistik.excel.Xlsx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File

class DatenAustauschTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val daten = AppDaten.mitVorgaben()
        .mitListe(ListenTyp.ORTE, listOf("Büchen", "Müssen"))
        .mitListe(ListenTyp.KLINIKEN, listOf("Klinik \"Süd\" & Co"))
        .copy(
            einsaetze = listOf(
                Einsatz(
                    nummer = "0042", datum = "2026-12-07", alarmzeit = "23:58", status3 = "00:01", status4 = "00:09",
                    ende = "00:52", alarmierung = "NOTF 10", einsatzart = "Internistisch", sonderrechte = "Ja",
                    geschlecht = "weiblich", altersgruppe = "Erwachsen", eigenesFahrzeug = Vorgaben.DRK_FAHRZEUGE[0],
                    uebergabeFahrzeug = Vorgaben.HLR_FAHRZEUGE[0], ort = "Büchen", adresse = "Hauptstr. <1>",
                    kilometer = 12.5, person1 = "Anna", person2 = "Ben & Co", transport = "Ja",
                    krankenhaus = "Klinik \"Süd\" & Co", rth = Vorgaben.RTH_ITH[0], stichwort = "Akutes Abdomen",
                ),
                Einsatz(nummer = "43", datum = "2026-12-08", alarmzeit = "07:05", einsatzart = "Reanimation", kilometer = 3.0),
                Einsatz(nummer = "2026-044", datum = "2026-12-09", ort = "Müssen"),
            ),
            besatzung = listOf(Person("Anna", "Notfallsanitäter"), Person("Ben & Co", "")),
        )

    private fun ohneVerwaltung(e: Einsatz) = e.copy(id = "", erstellt = 0, geaendert = 0)

    @Test
    fun excelExportLaesstSichWiederEinlesen() {
        val bytes = ByteArrayOutputStream().also { ExcelExport.schreiben(daten, it) }.toByteArray()
        val blaetter = Xlsx.lesen(bytes.inputStream())
        assertEquals(
            listOf("Einsätze", "Statistik", "Besatzung", "Stammdaten", "Stichwortkatalog"),
            blaetter.map { it.name },
        )
        // Kopfzeile mit allen 39 Spalten der Tabelle "EinsatzLog"
        val kopf = blaetter[0].zellen[1]!!
        assertEquals(EINSATZ_SPALTEN, (1..EINSATZ_SPALTEN.size).map { kopf[it]?.text })

        val p = ExcelImport.lesen(bytes.inputStream())
        assertEquals(0, p.ohneNummer)
        assertEquals(
            daten.einsaetze.map(::ohneVerwaltung).sortedBy { it.nummer },
            p.einsaetze.map(::ohneVerwaltung).sortedBy { it.nummer },
        )
        ListenTyp.entries.forEach { assertEquals(it.titel, daten.liste(it), p.listen[it].orEmpty()) }
        assertEquals(daten.besatzung, p.besatzung)
        assertEquals(daten.stichworte, p.stichworte)
    }

    @Test
    fun backupRundreise() {
        val text = JsonFormat.schreiben(daten)
        assertTrue(JsonFormat.istBackup(text))
        assertNotNull(JsonFormat.exportZeitpunkt(text))
        assertEquals(daten, JsonFormat.lesen(text))
        assertFalse(JsonFormat.istBackup("""{"a":1}"""))
        assertFalse(JsonFormat.istBackup("kein json"))
        assertNull(JsonFormat.exportZeitpunkt(JsonFormat.schreiben(daten, mitKennung = false)))
    }

    @Test
    fun speicherUeberstehtBeschaedigteDatei() {
        val ordner = tmp.newFolder()
        val speicher = Speicher(ordner)
        assertEquals(AppDaten.mitVorgaben(), speicher.laden())

        speicher.speichern(daten)
        assertEquals(daten, speicher.laden())

        val zweiter = daten.copy(einsaetze = daten.einsaetze.take(1))
        speicher.speichern(zweiter)
        assertEquals(zweiter, speicher.laden())

        // Hauptdatei beschädigt → vorige Fassung wird geladen, die defekte Datei bleibt erhalten
        File(ordner, "einsatzdaten.json").writeText("{kaputt")
        assertEquals(daten, speicher.laden())
        assertTrue(ordner.listFiles()!!.any { it.name.startsWith("einsatzdaten.json.defekt-") })
    }

    @Test
    fun entwurfBleibtErhalten() {
        val speicher = Speicher(tmp.newFolder())
        assertNull(speicher.entwurfLaden())
        val e = daten.einsaetze[0]
        speicher.entwurfSpeichern(Entwurf(e, neu = true))
        assertEquals(Entwurf(e, neu = true, laufend = false), speicher.entwurfLaden())
        speicher.entwurfSpeichern(Entwurf(e, neu = true, laufend = true))
        assertEquals(Entwurf(e, neu = true, laufend = true), speicher.entwurfLaden())
        speicher.entwurfLoeschen()
        assertNull(speicher.entwurfLaden())
    }

    /**
     * Liest die echte Excel-Vorlage, wenn ihr Pfad in EINSATZ_VORLAGE steht
     * (die Datei gehört nicht ins Repository).
     */
    @Test
    fun originalVorlageWirdErkannt() {
        val pfad = System.getenv("EINSATZ_VORLAGE")
        assumeTrue(pfad != null && File(pfad).exists())
        val p = File(pfad!!).inputStream().use { ExcelImport.lesen(it) }
        println("Vorlage: ${p.einsaetze.size} Einsätze, ${p.ohneNummer} ohne Nummer, " +
            ListenTyp.entries.joinToString { "${it.schluessel}=${p.listen[it].orEmpty().size}" } +
            ", Besatzung=${p.besatzung.size}, Stichwörter=${p.stichworte.size}")
        p.einsaetze.take(5).forEach { println("  $it") }
        assertEquals(Vorgaben.DRK_FAHRZEUGE, p.listen[ListenTyp.DRK])
        assertEquals(Vorgaben.HLR_FAHRZEUGE, p.listen[ListenTyp.HLR])
        assertEquals(Vorgaben.ALARMIERUNGSARTEN, p.listen[ListenTyp.ALARMIERUNG])
        assertEquals(Vorgaben.RTH_ITH, p.listen[ListenTyp.RTH])
        assertEquals(Vorgaben.STICHWORTKATALOG.size, p.stichworte.size)
        System.getenv("EINSATZ_VORLAGE_ERWARTET")?.toIntOrNull()?.let { assertEquals(it, p.einsaetze.size) }
    }
}
