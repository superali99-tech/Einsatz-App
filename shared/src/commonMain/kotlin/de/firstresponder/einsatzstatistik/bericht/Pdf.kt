package de.firstresponder.einsatzstatistik.bericht

import de.firstresponder.einsatzstatistik.excel.Deflate

/**
 * Kleiner PDF-Schreiber (PDF 1.4) für den Einsatzbericht: Seiten im A4-Format mit Text in den
 * Standardschriften Helvetica und Helvetica-Bold (Windows-Zeichensatz, also mit Umlauten, ß, €,
 * „…“ und –), Linien und Rechtecken. Koordinaten in Punkt, Ursprung oben links (y wächst nach unten).
 */
class PdfDokument(val breite: Double = 595.28, val hoehe: Double = 841.89) {
    private val seiten = mutableListOf<PdfSeite>()

    fun neueSeite(): PdfSeite = PdfSeite(breite, hoehe).also { seiten += it }

    val seitenZahl: Int get() = seiten.size

    fun bytes(titel: String = ""): ByteArray {
        val aus = ByteSammler()
        val positionen = mutableListOf<Int>()
        fun objekt(inhalt: ByteSammler.() -> Unit) {
            positionen += aus.groesse
            aus.text("${positionen.size} 0 obj\n")
            aus.inhalt()
            aus.text("\nendobj\n")
        }
        aus.text("%PDF-1.4\n")
        aus.bytes(byteArrayOf('%'.code.toByte(), 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), '\n'.code.toByte()))
        // 1: Katalog, 2: Seitenbaum, 3/4: Schriften, 5: Infos, dann je Seite: Seite + Inhalt
        val ersteSeite = 6
        objekt { text("<< /Type /Catalog /Pages 2 0 R >>") }
        objekt {
            val kinder = seiten.indices.joinToString(" ") { "${ersteSeite + it * 2} 0 R" }
            text("<< /Type /Pages /Kids [$kinder] /Count ${seiten.size} >>")
        }
        objekt { text("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>") }
        objekt { text("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>") }
        objekt {
            text("<< /Producer ")
            bytes(pdfText("Einsatz-App"))
            if (titel.isNotEmpty()) {
                text(" /Title ")
                bytes(pdfText(titel))
            }
            text(" >>")
        }
        seiten.forEachIndexed { i, s ->
            val inhalt = zlib(s.inhalt())
            objekt {
                text(
                    "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 ${zahl(breite)} ${zahl(hoehe)}] " +
                        "/Resources << /Font << /F1 3 0 R /F2 4 0 R >> >> /Contents ${ersteSeite + i * 2 + 1} 0 R >>",
                )
            }
            objekt {
                text("<< /Length ${inhalt.size} /Filter /FlateDecode >>\nstream\n")
                bytes(inhalt)
                text("\nendstream")
            }
        }
        val xref = aus.groesse
        aus.text("xref\n0 ${positionen.size + 1}\n0000000000 65535 f \n")
        positionen.forEach { aus.text(it.toString().padStart(10, '0') + " 00000 n \n") }
        aus.text("trailer\n<< /Size ${positionen.size + 1} /Root 1 0 R /Info 5 0 R >>\nstartxref\n$xref\n%%EOF\n")
        return aus.fertig()
    }
}

/** Farbe mit Anteilen 0..1. */
data class PdfFarbe(val r: Double, val g: Double, val b: Double) {
    companion object {
        fun hex(rgb: Int) = PdfFarbe(((rgb shr 16) and 0xff) / 255.0, ((rgb shr 8) and 0xff) / 255.0, (rgb and 0xff) / 255.0)
    }
}

class PdfSeite internal constructor(val breite: Double, val hoehe: Double) {
    private val befehle = StringBuilder()
    private val textTeile = mutableListOf<ByteArray>()

    /** Text an (x, y) – y ist die Grundlinie. [ausrichtung]: -1 links, 0 Mitte, 1 rechts von x. */
    fun text(
        x: Double,
        y: Double,
        text: String,
        groesse: Double,
        fett: Boolean = false,
        farbe: PdfFarbe = SCHWARZ,
        ausrichtung: Int = -1,
    ) {
        if (text.isEmpty()) return
        val b = textBreite(text, groesse, fett)
        val links = when (ausrichtung) {
            0 -> x - b / 2
            1 -> x - b
            else -> x
        }
        befehle.append("BT /${if (fett) "F2" else "F1"} ${zahl(groesse)} Tf ")
        befehle.append("${zahl(farbe.r)} ${zahl(farbe.g)} ${zahl(farbe.b)} rg ")
        befehle.append("${zahl(links)} ${zahl(hoehe - y)} Td ")
        befehle.append(platzhalter(pdfText(text)))
        befehle.append(" Tj ET\n")
    }

    /** Gefülltes und/oder umrandetes Rechteck; (x, y) ist die linke obere Ecke. */
    fun rechteck(x: Double, y: Double, b: Double, h: Double, fuellung: PdfFarbe? = null, rand: PdfFarbe? = null, staerke: Double = 0.5) {
        if (fuellung == null && rand == null) return
        befehle.append("q ")
        fuellung?.let { befehle.append("${zahl(it.r)} ${zahl(it.g)} ${zahl(it.b)} rg ") }
        rand?.let { befehle.append("${zahl(it.r)} ${zahl(it.g)} ${zahl(it.b)} RG ${zahl(staerke)} w ") }
        befehle.append("${zahl(x)} ${zahl(hoehe - y - h)} ${zahl(b)} ${zahl(h)} re ")
        befehle.append(
            when {
                fuellung != null && rand != null -> "B"
                fuellung != null -> "f"
                else -> "S"
            },
        )
        befehle.append(" Q\n")
    }

    fun linie(x1: Double, y1: Double, x2: Double, y2: Double, farbe: PdfFarbe = SCHWARZ, staerke: Double = 0.5) {
        befehle.append("q ${zahl(farbe.r)} ${zahl(farbe.g)} ${zahl(farbe.b)} RG ${zahl(staerke)} w ")
        befehle.append("${zahl(x1)} ${zahl(hoehe - y1)} m ${zahl(x2)} ${zahl(hoehe - y2)} l S Q\n")
    }

    /** Schneidet [text] so ab, dass er in [maxBreite] passt (mit „…“). */
    fun kuerzen(text: String, groesse: Double, maxBreite: Double, fett: Boolean = false): String {
        if (textBreite(text, groesse, fett) <= maxBreite) return text
        var t = text
        while (t.isNotEmpty() && textBreite("$t…", groesse, fett) > maxBreite) t = t.dropLast(1)
        return t.trimEnd() + "…"
    }

    /** Bricht [text] in Zeilen um, die höchstens [maxBreite] breit sind. */
    fun umbrechen(text: String, groesse: Double, maxBreite: Double, fett: Boolean = false): List<String> {
        val zeilen = mutableListOf<String>()
        for (absatz in text.split('\n')) {
            var zeile = ""
            for (wort in absatz.split(' ').filter { it.isNotEmpty() }) {
                val probe = if (zeile.isEmpty()) wort else "$zeile $wort"
                if (textBreite(probe, groesse, fett) <= maxBreite) {
                    zeile = probe
                    continue
                }
                if (zeile.isNotEmpty()) zeilen += zeile
                zeile = kuerzen(wort, groesse, maxBreite, fett)
            }
            zeilen += zeile
        }
        return zeilen
    }

    private fun platzhalter(text: ByteArray): String {
        textTeile += text
        return "\u0000${textTeile.size - 1}\u0000"
    }

    /** Inhalt der Seite als Bytes (Texte im Windows-Zeichensatz eingesetzt). */
    internal fun inhalt(): ByteArray {
        val aus = ByteSammler()
        val teile = befehle.toString().split('\u0000')
        teile.forEachIndexed { i, teil ->
            if (i % 2 == 0) aus.text(teil) else aus.bytes(textTeile[teil.toInt()])
        }
        return aus.fertig()
    }

    companion object {
        val SCHWARZ = PdfFarbe(0.0, 0.0, 0.0)
    }
}

/** Breite eines Textes in Punkt (Helvetica-Laufweiten). */
fun textBreite(text: String, groesse: Double, fett: Boolean = false): Double {
    var summe = 0
    for (c in text) summe += zeichenBreite(c, fett)
    return summe * groesse / 1000.0
}

private fun zeichenBreite(c: Char, fett: Boolean): Int {
    val tabelle = if (fett) BREITEN_FETT else BREITEN
    val code = c.code
    if (code in 32..126) return tabelle[code - 32]
    return when (c) {
        'ä', 'ö', 'ü', 'é', 'è', 'á', 'à', 'â', 'ê', 'ô', 'û', 'ó', 'ò', 'ú', 'ù', 'ñ', 'ç', 'ë', 'ï', 'î', 'í', 'ì' ->
            zeichenBreite(GRUNDBUCHSTABE[c] ?: 'a', fett)
        'Ä', 'Ö', 'Ü', 'É', 'È', 'Á', 'À', 'Ó', 'Ú', 'Ñ', 'Ç' -> zeichenBreite(GRUNDBUCHSTABE[c] ?: 'A', fett)
        'ß' -> 611
        '–', '€' -> 556
        '—', '…', '‰' -> 1000
        '„', '“', '”' -> if (fett) 500 else 333
        '‚', '‘', '’' -> if (fett) 278 else 222
        '•' -> 350
        '·' -> 278
        '°' -> 400
        '×', '±' -> 584
        '²', '³', '¹' -> 333
        '§', 'µ' -> 556
        '«', '»' -> 556
        else -> 556
    }
}

private val GRUNDBUCHSTABE = mapOf(
    'ä' to 'a', 'ö' to 'o', 'ü' to 'u', 'é' to 'e', 'è' to 'e', 'á' to 'a', 'à' to 'a', 'â' to 'a', 'ê' to 'e',
    'ô' to 'o', 'û' to 'u', 'ó' to 'o', 'ò' to 'o', 'ú' to 'u', 'ù' to 'u', 'ñ' to 'n', 'ç' to 'c', 'ë' to 'e',
    'ï' to 'i', 'î' to 'i', 'í' to 'i', 'ì' to 'i',
    'Ä' to 'A', 'Ö' to 'O', 'Ü' to 'U', 'É' to 'E', 'È' to 'E', 'Á' to 'A', 'À' to 'A', 'Ó' to 'O', 'Ú' to 'U',
    'Ñ' to 'N', 'Ç' to 'C',
)

// Laufweiten der Zeichen 32–126 (Adobe-Metriken für Helvetica und Helvetica-Bold).
private val BREITEN = intArrayOf(
    278, 278, 355, 556, 556, 889, 667, 191, 333, 333, 389, 584, 278, 333, 278, 278,
    556, 556, 556, 556, 556, 556, 556, 556, 556, 556, 278, 278, 584, 584, 584, 556,
    1015, 667, 667, 722, 722, 667, 611, 778, 722, 278, 500, 667, 556, 833, 722, 778,
    667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 278, 278, 278, 469, 556,
    333, 556, 556, 500, 556, 556, 278, 556, 556, 222, 222, 500, 222, 833, 556, 556,
    556, 556, 333, 500, 278, 556, 500, 722, 500, 500, 500, 334, 260, 334, 584,
)
private val BREITEN_FETT = intArrayOf(
    278, 333, 474, 556, 556, 889, 722, 238, 333, 333, 389, 584, 278, 333, 278, 278,
    556, 556, 556, 556, 556, 556, 556, 556, 556, 556, 333, 333, 584, 584, 584, 611,
    975, 722, 722, 722, 722, 667, 611, 778, 722, 278, 556, 722, 611, 833, 722, 778,
    667, 778, 722, 667, 611, 722, 667, 944, 667, 667, 611, 333, 278, 333, 584, 556,
    333, 556, 611, 556, 611, 556, 333, 611, 611, 278, 278, 556, 278, 889, 611, 611,
    611, 611, 389, 556, 333, 611, 556, 778, 556, 556, 500, 389, 280, 389, 584,
)

/** Zeichen im Windows-Zeichensatz (WinAnsiEncoding); Unbekanntes wird zu „?“. */
internal fun winAnsi(c: Char): Int {
    val code = c.code
    if (code in 32..126 || code in 0xA0..0xFF) return code
    return when (c) {
        '€' -> 0x80; '‚' -> 0x82; 'ƒ' -> 0x83; '„' -> 0x84; '…' -> 0x85; '†' -> 0x86; '‡' -> 0x87
        'ˆ' -> 0x88; '‰' -> 0x89; 'Š' -> 0x8A; '‹' -> 0x8B; 'Œ' -> 0x8C; 'Ž' -> 0x8E
        '‘' -> 0x91; '’' -> 0x92; '“' -> 0x93; '”' -> 0x94; '•' -> 0x95; '–' -> 0x96; '—' -> 0x97
        '˜' -> 0x98; '™' -> 0x99; 'š' -> 0x9A; '›' -> 0x9B; 'œ' -> 0x9C; 'ž' -> 0x9E; 'Ÿ' -> 0x9F
        '\t' -> ' '.code
        else -> '?'.code
    }
}

/** PDF-Zeichenkette "( … )" mit maskierten Sonderzeichen; Zeichen außerhalb von ASCII als Oktalcode. */
internal fun pdfText(text: String): ByteArray {
    val aus = ByteSammler()
    aus.text("(")
    for (c in text) {
        val code = winAnsi(c)
        when {
            code == '('.code || code == ')'.code || code == '\\'.code -> aus.text("\\" + code.toChar())
            code in 32..126 -> aus.byte(code)
            else -> aus.text("\\" + code.toString(8).padStart(3, '0'))
        }
    }
    aus.text(")")
    return aus.fertig()
}

/** Zahl ohne Exponent und mit höchstens zwei Nachkommastellen ("12.5", "0", "-3.25"). */
internal fun zahl(d: Double): String {
    val r = kotlin.math.round(d * 100.0) / 100.0
    val ganz = r.toLong()
    val rest = kotlin.math.round(kotlin.math.abs(r - ganz) * 100.0).toInt()
    val vorzeichen = if (r < 0 && ganz == 0L) "-" else ""
    return when {
        rest == 0 -> "$vorzeichen$ganz"
        rest % 10 == 0 -> "$vorzeichen$ganz.${rest / 10}"
        else -> "$vorzeichen$ganz.${rest.toString().padStart(2, '0')}"
    }
}

/** zlib-Rahmen um Deflate (für /FlateDecode). */
private fun zlib(daten: ByteArray): ByteArray {
    val gepackt = Deflate.packen(daten)
    var a = 1L
    var b = 0L
    for (x in daten) {
        a = (a + (x.toInt() and 0xff)) % 65521
        b = (b + a) % 65521
    }
    val adler = (b shl 16) or a
    val aus = ByteSammler()
    aus.byte(0x78)
    aus.byte(0x01)
    aus.bytes(gepackt)
    aus.byte(((adler shr 24) and 0xff).toInt())
    aus.byte(((adler shr 16) and 0xff).toInt())
    aus.byte(((adler shr 8) and 0xff).toInt())
    aus.byte((adler and 0xff).toInt())
    return aus.fertig()
}

/** Wachsender Byte-Puffer. */
internal class ByteSammler {
    private var puffer = ByteArray(4096)
    var groesse = 0
        private set

    private fun platz(n: Int) {
        if (groesse + n <= puffer.size) return
        var neu = puffer.size * 2
        while (neu < groesse + n) neu *= 2
        puffer = puffer.copyOf(neu)
    }

    fun byte(b: Int) {
        platz(1)
        puffer[groesse++] = b.toByte()
    }

    fun bytes(b: ByteArray) {
        platz(b.size)
        b.copyInto(puffer, groesse)
        groesse += b.size
    }

    /** Nur ASCII-Text (Befehle, Zahlen). */
    fun text(s: String) {
        platz(s.length)
        for (c in s) puffer[groesse++] = c.code.toByte()
    }

    fun fertig(): ByteArray = puffer.copyOf(groesse)
}
