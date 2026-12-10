package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.excel.Crc32
import de.firstresponder.einsatzstatistik.excel.Deflate
import de.firstresponder.einsatzstatistik.excel.Inflate
import de.firstresponder.einsatzstatistik.excel.XmlLeser
import de.firstresponder.einsatzstatistik.excel.Zip
import de.firstresponder.einsatzstatistik.excel.dezimalOhneNullen
import de.firstresponder.einsatzstatistik.logik.isoJahrVon
import de.firstresponder.einsatzstatistik.logik.kwVon
import de.firstresponder.einsatzstatistik.logik.naechsteEinsatznummer
import de.firstresponder.einsatzstatistik.logik.wochenImJahr
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.logik.zahlEingabe
import de.firstresponder.einsatzstatistik.data.Einsatz
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.temporal.IsoFields
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.Inflater
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.random.Random

/**
 * Die eigenen, plattformunabhängigen Bausteine (Datum, Zahlen, ZIP, Deflate, XML) müssen
 * genau dasselbe liefern wie die Java-Bibliotheken, die die App vorher benutzt hat.
 */
class PortierungTest {

    @Test
    fun kalenderwochenWieJava() {
        var d = java.time.LocalDate.of(1999, 12, 1)
        val ende = java.time.LocalDate.of(2041, 1, 31)
        while (!d.isAfter(ende)) {
            val k = kotlinx.datetime.LocalDate(d.year, d.monthValue, d.dayOfMonth)
            assertEquals("KW $d", d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR), kwVon(k))
            assertEquals("ISO-Jahr $d", d.get(IsoFields.WEEK_BASED_YEAR), isoJahrVon(k))
            d = d.plusDays(1)
        }
        for (j in 2000..2040) {
            assertEquals(
                java.time.LocalDate.of(j, 12, 28).get(IsoFields.WEEK_OF_WEEK_BASED_YEAR),
                wochenImJahr(j),
            )
        }
    }

    @Test
    fun zahlenWieJava() {
        val r = Random(7)
        val werte = listOf(0.0, -0.0, 1.0, -1.0, 0.04, 0.05, 0.15, 1.25, 12.5, -12.5, 999.95, 1234.5, 1234567.891, -0.04) +
            List(3000) { (r.nextDouble() - 0.5) * 10.0.pow(r.nextInt(0, 8)) }
        for (w in werte) {
            for (n in 1..2) {
                val gerundet = Math.round(w * 10.0.pow(n)) / 10.0.pow(n)
                val erwartet = if (Math.abs(gerundet - Math.round(gerundet)) < 1e-9) {
                    String.format(Locale.GERMANY, "%,d", Math.round(gerundet))
                } else {
                    String.format(Locale.GERMANY, "%,.${n}f", gerundet)
                }
                assertEquals("zahlDeutsch($w, $n)", erwartet, zahlDeutsch(w, n))
            }
            val h = Math.round(w * 100.0) / 100.0
            val ein = if (Math.abs(h - Math.round(h)) < 1e-9) Math.round(h).toString()
            else h.toBigDecimal().stripTrailingZeros().toPlainString().replace('.', ',')
            assertEquals("zahlEingabe($w)", ein, zahlEingabe(w))
        }
        for (i in listOf(0, 1, 999, 1000, -1000, 123456789, Int.MAX_VALUE, Int.MIN_VALUE + 1)) {
            assertEquals(String.format(Locale.GERMANY, "%,d", i), zahlDeutsch(i))
        }
    }

    private fun Double.pow(n: Int): Double = Math.pow(this, n.toDouble())

    @Test
    fun dezimalWieBigDecimal() {
        val r = Random(11)
        val texte = listOf("0", "0.0", "-0.0", "1", "10", "100.000", "0.10", "1.5E3", "1.5e-3", "12345678901234567890",
            "1E2", "-2.50", ".5", "5.", "0.000001", "1.23456789E10", "9.99E-7") +
            List(2000) { (r.nextDouble() * 10.0.pow(r.nextInt(-8, 12))).toString() }
        for (t in texte) {
            val erwartet = BigDecimal(t).stripTrailingZeros().toPlainString()
            assertEquals(t, erwartet, dezimalOhneNullen(t))
        }
        listOf("", "abc", "1,5", "--1", "1e", "e5", ".").forEach { assertEquals(it, null, dezimalOhneNullen(it)) }
    }

    @Test
    fun einsatznummerZaehltHoch() {
        fun n(vararg nr: String) = naechsteEinsatznummer(nr.mapIndexed { i, s -> Einsatz(nummer = s, datum = "2026-01-${(i + 1).toString().padStart(2, '0')}") })
        assertEquals("0100", n("0099"))
        assertEquals("1000", n("999"))
        assertEquals("2026-044", n("2026-043"))
        assertEquals("12345678901234567891", n("12345678901234567890"))
    }

    private fun proben(): List<ByteArray> {
        val r = Random(3)
        val xml = buildString {
            append("<?xml version=\"1.0\"?><sheetData>")
            repeat(4000) { append("<row r=\"$it\"><c r=\"A$it\" t=\"s\"><v>${it % 97}</v></c></row>") }
            append("</sheetData>")
        }.encodeToByteArray()
        return listOf(
            ByteArray(0),
            byteArrayOf(42),
            "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa".encodeToByteArray(),
            xml,
            ByteArray(100_000) { r.nextInt(256).toByte() },
            ByteArray(300_000) { (r.nextInt(4) + 'a'.code).toByte() },
            "Grüße äöü ß € 🚑 ".repeat(2000).encodeToByteArray(),
        )
    }

    @Test
    fun inflateWieJava() {
        for (daten in proben()) {
            for (stufe in listOf(0, 1, 6, 9)) {
                for (strategie in listOf(Deflater.DEFAULT_STRATEGY, Deflater.HUFFMAN_ONLY, Deflater.FILTERED)) {
                    val d = Deflater(stufe, true)
                    d.setStrategy(strategie)
                    d.setInput(daten)
                    d.finish()
                    val aus = ByteArrayOutputStream()
                    val puffer = ByteArray(8192)
                    while (!d.finished()) aus.write(puffer, 0, d.deflate(puffer))
                    d.end()
                    val gepackt = aus.toByteArray()
                    assertArrayEquals(Inflate.entpacken(gepackt, 0, gepackt.size, daten.size), daten)
                }
            }
        }
    }

    @Test
    fun deflateLaesstSichMitJavaEntpacken() {
        for (daten in proben()) {
            val gepackt = Deflate.packen(daten)
            val inf = Inflater(true)
            inf.setInput(gepackt + byteArrayOf(0))
            val aus = ByteArray(daten.size + 10)
            var n = 0
            while (!inf.finished()) {
                val k = inf.inflate(aus, n, aus.size - n)
                if (k == 0 && (inf.needsInput() || inf.needsDictionary())) break
                n += k
            }
            assertTrue(inf.finished())
            assertArrayEquals(daten, aus.copyOf(n))
            assertArrayEquals(daten, Inflate.entpacken(gepackt, 0, gepackt.size, daten.size))
            if (daten.size > 50_000 && daten[0] == '<'.code.toByte()) {
                assertTrue("XML soll deutlich kleiner werden", gepackt.size * 4 < daten.size)
            }
        }
    }

    @Test
    fun crcWieJava() {
        for (daten in proben()) {
            val c = CRC32()
            c.update(daten)
            assertEquals(c.value, Crc32.berechnen(daten))
        }
    }

    @Test
    fun zipVonJavaWirdGelesen() {
        val inhalt = linkedMapOf(
            "[Content_Types].xml" to "<Types/>".encodeToByteArray(),
            "xl/workbook.xml" to proben()[3],
            "xl/leer.txt" to ByteArray(0),
            "xl/zufall.bin" to proben()[4],
            "ä/ü.txt" to "Umlaute".encodeToByteArray(),
        )
        val aus = ByteArrayOutputStream()
        ZipOutputStream(aus).use { z ->
            z.putNextEntry(ZipEntry("ordner/"))
            z.closeEntry()
            inhalt.forEach { (name, bytes) ->
                val e = ZipEntry(name)
                if (name.endsWith(".bin")) {
                    e.method = ZipEntry.STORED
                    e.size = bytes.size.toLong()
                    e.crc = CRC32().apply { update(bytes) }.value
                }
                z.putNextEntry(e)
                z.write(bytes)
                z.closeEntry()
            }
        }
        val gelesen = Zip.lesen(aus.toByteArray())
        assertEquals(inhalt.keys, gelesen.keys)
        inhalt.forEach { (name, bytes) -> assertArrayEquals(name, bytes, gelesen[name]) }
    }

    @Test
    fun eigenesZipLiestJava() {
        val inhalt = listOf(
            "[Content_Types].xml" to "<Types/>".encodeToByteArray(),
            "xl/worksheets/sheet1.xml" to proben()[3],
            "zufall.bin" to proben()[4],
            "leer" to ByteArray(0),
        )
        val bytes = Zip.schreiben(inhalt)
        val gelesen = LinkedHashMap<String, ByteArray>()
        ZipInputStream(bytes.inputStream()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                gelesen[e.name] = z.readBytes()
            }
        }
        assertEquals(inhalt.map { it.first }, gelesen.keys.toList())
        inhalt.forEach { (name, b) -> assertArrayEquals(name, b, gelesen[name]) }
        assertEquals(inhalt.map { it.first }, Zip.lesen(bytes).keys.toList())
    }

    @Test
    fun kaputteZipDateienWerdenErkannt() {
        val gut = Zip.schreiben(listOf("a.xml" to proben()[3]))
        listOf(ByteArray(0), "kein zip".encodeToByteArray(), gut.copyOf(gut.size / 2)).forEach {
            try {
                Zip.lesen(it)
                fail("Fehler erwartet")
            } catch (_: IllegalArgumentException) {
            }
        }
        val veraendert = gut.copyOf().also { it[60] = (it[60] + 1).toByte() }
        try {
            Zip.lesen(veraendert)
            fail("Fehler erwartet")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun xmlLeser() {
        val ereignisse = mutableListOf<String>()
        val xml = "﻿<?xml version=\"1.0\" encoding=\"UTF-8\"?>\r\n" +
            "<!DOCTYPE x [<!ENTITY boese \"BOESE\">]>" +
            "<x:root xmlns:x=\"urn:x\" xmlns=\"urn:y\" a='1' x:b=\"2 &amp; 3\" c=\"z&#10;e\">" +
            "<!-- Kommentar <c/> -->" +
            "<t xml:space=\"preserve\">A &lt;B&gt; &quot;C&quot; &apos;D&apos; &#x1F691; &#228; &boese;</t>" +
            "<leer/><cdata><![CDATA[<kein tag> & so]]></cdata>" +
            "<zeilen>eins\r\nzwei\rdrei</zeilen>" +
            "</x:root>"
        object : XmlLeser() {
            override fun start(name: String, attribute: Map<String, String>) {
                ereignisse += "start $name $attribute"
            }

            override fun text(t: String) {
                ereignisse += "text $t"
            }

            override fun ende(name: String) {
                ereignisse += "ende $name"
            }
        }.lesen(xml.encodeToByteArray())
        assertEquals(
            listOf(
                "text \n",
                "start root {a=1, b=2 & 3, c=z\ne}",
                "start t {space=preserve}",
                "text A <B> \"C\" 'D' 🚑 ä &boese;",
                "ende t",
                "start leer {}",
                "ende leer",
                "start cdata {}",
                "text <kein tag> & so",
                "ende cdata",
                "start zeilen {}",
                "text eins\nzwei\ndrei",
                "ende zeilen",
                "ende root",
            ),
            ereignisse,
        )
        try {
            object : XmlLeser() {}.lesen("<a><b></a>".encodeToByteArray())
            fail("Fehler erwartet")
        } catch (_: XmlLeser.XmlFehler) {
        }
    }
}
