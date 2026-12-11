package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.bericht.Bericht
import de.firstresponder.einsatzstatistik.bericht.BerichtZeitraum
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einsatz
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Inflater

/**
 * Bericht als PDF: gültiger Aufbau (Querverweise, Seitenzahl), der richtige Zeitraum und keine
 * Adressen oder Notizen. Mit der Umgebungsvariable BERICHT_PDF=/pfad/bericht.pdf wird der
 * Monatsbericht zum Ansehen gespeichert.
 */
class BerichtTest {

    private val daten = AppDaten.mitVorgaben().copy(
        einsaetze = listOf(
            Einsatz(
                nummer = "0041", datum = "2026-12-01", alarmzeit = "08:15", status3 = "08:17", status4 = "08:25", ende = "09:10",
                alarmierung = "NOTF 11", einsatzart = "Internistisch", ort = "Musterstadt", stichwort = "Atemnot",
                adresse = "Hauptstraße 5", notiz = "Vertrauliche Notiz", transport = "Ja", krankenhaus = "Klinikum Beispiel",
                sonderrechte = "Ja", kilometer = 4.2, person1 = "Anna",
            ),
            Einsatz(
                nummer = "0042", datum = "2026-12-05", alarmzeit = "23:40", status3 = "23:44", status4 = "23:52", ende = "00:35",
                alarmierung = "NOTF 11", einsatzart = "Traumatologisch", ort = "Neudorf", stichwort = "PKW VU",
                transport = "Nein", sonderrechte = "Nein", kilometer = 7.5, person1 = "Anna", person2 = "Ben",
            ),
            Einsatz(nummer = "0040", datum = "2026-11-20", alarmzeit = "12:00", ort = "Altdorf", stichwort = "Sturz"),
        ),
        dienste = listOf(Dienst(beginn = "2026-12-05T18:00", ende = "2026-12-06T06:00", fahrzeug = "RTW 1")),
    )

    @Test
    fun monatsberichtIstGueltigesPdf() {
        val pdf = Bericht.erstellen(daten, BerichtZeitraum(2026, 12), "Max Mustermann", LocalDate(2026, 12, 11))
        System.getenv("BERICHT_PDF")?.takeIf { it.isNotBlank() }?.let { File(it).writeBytes(pdf) }
        val seiten = aufbauPruefen(pdf)
        assertTrue("$seiten Seiten", seiten in 1..2)

        val text = texte(pdf)
        for (soll in listOf(
            "Einsatzbericht Dezember 2026", "First Responder · Einsatzstatistik · Max Mustermann", "Erstellt am 11.12.2026",
            "2 Einsätze", "Kennzahlen", "Einsätze je Tag", "Uhrzeit der Alarmierung", "Einsatzarten", "Bestwerte",
            "Dienste", "Dienststunden", "12 h", "0041", "0042", "01.12.2026", "PKW VU", "Atemnot", "55 min",
            "Ohne Adressen, Notizen und Patientendaten.", "Einsatz-App · Einsatzbericht Dezember 2026", "Seite 1 von $seiten",
        )) {
            assertTrue("„$soll“ fehlt im Bericht", text.any { it.contains(soll) })
        }
        for (verboten in listOf("Hauptstraße", "Vertrauliche", "0040", "Sturz", "Altdorf", "Meiste Einsätze in einem Monat")) {
            assertFalse("„$verboten“ gehört nicht in den Bericht", text.any { it.contains(verboten) })
        }
        assertTrue(String(pdf, Charsets.ISO_8859_1).contains("/Title (Einsatzbericht Dezember 2026)"))
    }

    @Test
    fun jahresberichtUndLeererZeitraum() {
        val jahr = texte(Bericht.erstellen(daten, BerichtZeitraum(2026), "", LocalDate(2026, 12, 11)))
        assertTrue(jahr.contains("Jahresbericht 2026"))
        assertTrue(jahr.contains("3 Einsätze"))
        assertTrue(jahr.contains("Einsätze je Monat"))
        assertTrue("Ohne Namen nur die Überschrift", jahr.contains("First Responder · Einsatzstatistik"))
        assertTrue(jahr.contains("Sturz"))
        assertTrue(jahr.contains("Meiste Einsätze in einem Monat"))

        val leer = Bericht.erstellen(daten, BerichtZeitraum(2026, 6), "Max Mustermann", LocalDate(2026, 12, 11))
        assertEquals(1, aufbauPruefen(leer))
        val t = texte(leer)
        assertTrue(t.contains("Keine Einsätze"))
        assertTrue(t.contains("Für Juni 2026 sind keine Einsätze eingetragen."))
        assertTrue(t.contains("0 Einsätze"))
    }

    @Test
    fun vieleEinsaetzeAufMehrerenSeiten() {
        val viele = (1..160).map { i ->
            val tag = LocalDate(2026, 1, 1).toEpochDays() + (i * 2 % 360)
            Einsatz(
                nummer = "2026-${i.toString().padStart(4, '0')}",
                datum = LocalDate.fromEpochDays(tag).toString(),
                alarmzeit = "${(i * 7 % 24).toString().padStart(2, '0')}:${(i * 13 % 60).toString().padStart(2, '0')}",
                einsatzart = listOf("Internistisch", "Neurologisch", "Traumatologisch")[i % 3],
                ort = "Ort ${i % 9}",
                stichwort = "Stichwort mit einem sehr, sehr langen Namen Nummer ${i % 5}",
            )
        }
        val name = "Jörg (Test) \\ Ärzte & Co."
        val pdf = Bericht.erstellen(daten.copy(einsaetze = viele), BerichtZeitraum(2026), name, LocalDate(2026, 12, 11))
        val seiten = aufbauPruefen(pdf)
        assertTrue("Mehrere Seiten erwartet, waren $seiten", seiten >= 3)
        val t = texte(pdf)
        for (i in 1..seiten) assertTrue(t.contains("Seite $i von $seiten"))
        assertTrue("Sonderzeichen im Namen", t.any { it.contains(name) })
        assertTrue("Lange Texte werden gekürzt", t.any { it.startsWith("Stichwort mit") && it.endsWith("…") })
        assertTrue(t.contains("2026-0160"))
    }

    @Test
    fun zeitraeumeZurAuswahl() {
        assertEquals(
            listOf(
                BerichtZeitraum(2026, 1), BerichtZeitraum(2025, 12), BerichtZeitraum(2026), BerichtZeitraum(2025),
                BerichtZeitraum(2026, 12), BerichtZeitraum(2026, 11),
            ),
            Bericht.zeitraeume(daten, LocalDate(2026, 1, 15)),
        )
        assertEquals(
            listOf(BerichtZeitraum(2026, 12), BerichtZeitraum(2026, 11), BerichtZeitraum(2026), BerichtZeitraum(2025)),
            Bericht.zeitraeume(daten, LocalDate(2026, 12, 11)),
        )
        val maerz = BerichtZeitraum(2026, 3)
        assertEquals("Einsatzbericht März 2026", maerz.titel)
        assertEquals("März 2026", maerz.kurz)
        assertEquals("Einsatzbericht_2026-03.pdf", maerz.dateiname)
        assertEquals("Jahresbericht 2026", BerichtZeitraum(2026).titel)
        assertEquals("Jahr 2026", BerichtZeitraum(2026).kurz)
        assertEquals("Einsatzbericht_2026.pdf", BerichtZeitraum(2026).dateiname)
    }

    // ------------------------------------------------------------------ PDF lesen (nur für den Test)

    /** Prüft Kopf, Ende, Querverweistabelle und Seitenbaum. Liefert die Seitenzahl. */
    private fun aufbauPruefen(pdf: ByteArray): Int {
        val s = String(pdf, Charsets.ISO_8859_1)
        assertTrue(s.startsWith("%PDF-1.4\n"))
        assertTrue(s.endsWith("%%EOF\n"))
        val start = Regex("""startxref\n(\d+)\n%%EOF\n$""").find(s)!!.groupValues[1].toInt()
        assertTrue(s.startsWith("xref\n", start))
        val kopf = Regex("""xref\n0 (\d+)\n""").find(s, start)!!
        val anzahl = kopf.groupValues[1].toInt()
        val eintraege = s.substring(kopf.range.last + 1).lines().take(anzahl)
        assertEquals("0000000000 65535 f ", eintraege[0])
        for (n in 1 until anzahl) {
            val pos = eintraege[n].substring(0, 10).toInt()
            assertTrue("Objekt $n steht nicht an Position $pos", s.startsWith("$n 0 obj\n", pos))
        }
        assertTrue(s.contains("/Size $anzahl /Root 1 0 R"))
        val seiten = Regex("""/Type /Page /Parent""").findAll(s).count()
        assertTrue(s.contains("/Count $seiten >>"))
        return seiten
    }

    /** Alle Texte der Seiten (in Klammern, WinAnsi), entpackt aus den Inhalten. */
    private fun texte(pdf: ByteArray): List<String> {
        val s = String(pdf, Charsets.ISO_8859_1)
        val aus = mutableListOf<String>()
        Regex("""<< /Length (\d+) /Filter /FlateDecode >>\nstream\n""").findAll(s).forEach { m ->
            val laenge = m.groupValues[1].toInt()
            val von = m.range.last + 1
            assertTrue(s.startsWith("\nendstream", von + laenge))
            aus += zeichenketten(String(entpacken(pdf.copyOfRange(von, von + laenge)), Charsets.ISO_8859_1))
        }
        return aus
    }

    private fun entpacken(daten: ByteArray): ByteArray {
        val inflater = Inflater()
        inflater.setInput(daten)
        val aus = ByteArrayOutputStream()
        val puffer = ByteArray(8192)
        while (!inflater.finished()) {
            val n = inflater.inflate(puffer)
            check(n > 0 || !inflater.needsInput()) { "Inhalt unvollständig" }
            aus.write(puffer, 0, n)
        }
        inflater.end()
        return aus.toByteArray()
    }

    private fun zeichenketten(inhalt: String): List<String> {
        val aus = mutableListOf<String>()
        var i = 0
        while (i < inhalt.length) {
            if (inhalt[i] == '(') {
                val b = ByteArrayOutputStream()
                i++
                while (inhalt[i] != ')') {
                    val c = inhalt[i]
                    if (c == '\\') {
                        val n = inhalt[i + 1]
                        if (n in '0'..'7') {
                            b.write(inhalt.substring(i + 1, i + 4).toInt(8))
                            i += 4
                        } else {
                            b.write(n.code)
                            i += 2
                        }
                    } else {
                        b.write(c.code)
                        i++
                    }
                }
                aus += String(b.toByteArray(), charset("windows-1252"))
            }
            i++
        }
        return aus
    }
}
