package de.firstresponder.einsatzstatistik.excel

import kotlin.math.abs
import kotlin.math.floor

/**
 * Schlanker Schreiber und Leser für Excel-Dateien (.xlsx, Office Open XML) ohne
 * Fremdbibliotheken. Unterstützt genau das, was die App braucht: Text, Zahlen,
 * Datum/Uhrzeit, Kopfzeilen-Format, fixierte Kopfzeile und Autofilter.
 */
object Xlsx {

    // ====================================================================== Schreiben

    enum class Stil(val id: Int) { STANDARD(0), DATUM(1), ZEIT(2), KOPF(3), DEZIMAL(4), PROZENT(5), TITEL(6) }

    sealed interface Zelle {
        data class Text(val wert: String, val stil: Stil = Stil.STANDARD) : Zelle
        data class Zahl(val wert: Double, val stil: Stil = Stil.STANDARD) : Zelle
        data object Leer : Zelle
    }

    class Blatt(
        val name: String,
        val zeilen: List<List<Zelle>>,
        val spaltenBreiten: List<Double> = emptyList(),
        /** Zeile (1-basiert) mit Spaltenköpfen für Fixierung und Autofilter; 0 = keine. */
        val kopfZeile: Int = 1,
        val autoFilter: Boolean = true,
    )

    fun schreiben(blaetter: List<Blatt>): ByteArray {
        require(blaetter.isNotEmpty())
        val dateien = mutableListOf<Pair<String, ByteArray>>()
        fun eintrag(name: String, inhalt: String) {
            dateien += name to inhalt.encodeToByteArray()
        }
        val kopf = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" + "\n"

        eintrag("[Content_Types].xml", buildString {
            append(kopf)
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
            append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
            blaetter.indices.forEach {
                append("""<Override PartName="/xl/worksheets/sheet${it + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
            append("</Types>")
        })
        eintrag("_rels/.rels", kopf +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            "</Relationships>")

        eintrag("xl/workbook.xml", buildString {
            append(kopf)
            append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
            append("""<bookViews><workbookView activeTab="0"/></bookViews><sheets>""")
            blaetter.forEachIndexed { i, b ->
                append("""<sheet name="${attr(blattName(b.name))}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""")
            }
            append("</sheets>")
            val filter = blaetter.withIndex().filter { (_, b) -> b.autoFilter && b.kopfZeile > 0 && b.zeilen.size >= b.kopfZeile }
            if (filter.isNotEmpty()) {
                append("<definedNames>")
                filter.forEach { (i, b) ->
                    val name = "'" + blattName(b.name).replace("'", "''") + "'"
                    append("""<definedName name="_xlnm._FilterDatabase" localSheetId="$i" hidden="1">""")
                    append(text("$name!${filterBereich(b, absolut = true)}"))
                    append("</definedName>")
                }
                append("</definedNames>")
            }
            append("</workbook>")
        })
        eintrag("xl/_rels/workbook.xml.rels", buildString {
            append(kopf)
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            blaetter.indices.forEach {
                append("""<Relationship Id="rId${it + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${it + 1}.xml"/>""")
            }
            append("""<Relationship Id="rId${blaetter.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            append("</Relationships>")
        })
        eintrag("xl/styles.xml", kopf + STYLES)
        blaetter.forEachIndexed { i, b -> eintrag("xl/worksheets/sheet${i + 1}.xml", blattXml(b, i == 0)) }
        return Zip.schreiben(dateien)
    }

    private const val STYLES =
        """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<numFmts count="4">""" +
            """<numFmt numFmtId="164" formatCode="dd.mm.yyyy"/>""" +
            """<numFmt numFmtId="165" formatCode="hh:mm"/>""" +
            """<numFmt numFmtId="166" formatCode="0.0"/>""" +
            """<numFmt numFmtId="167" formatCode="0.0%"/>""" +
            "</numFmts>" +
            """<fonts count="3">""" +
            """<font><sz val="11"/><name val="Calibri"/><family val="2"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FF8FE6FF"/><name val="Calibri"/><family val="2"/></font>""" +
            """<font><b/><sz val="14"/><name val="Calibri"/><family val="2"/></font>""" +
            "</fonts>" +
            """<fills count="3">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF273B49"/><bgColor indexed="64"/></patternFill></fill>""" +
            "</fills>" +
            """<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="7">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
            """<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
            """<xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>""" +
            """<xf numFmtId="166" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
            """<xf numFmtId="167" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>""" +
            """<xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>""" +
            "</cellXfs>" +
            """<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>""" +
            "</styleSheet>"

    private fun blattXml(b: Blatt, aktiv: Boolean): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""").append('\n')
        append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheetViews><sheetView workbookViewId=\"0\"")
        if (aktiv) append(" tabSelected=\"1\"")
        append(">")
        if (b.kopfZeile > 0 && b.zeilen.size > b.kopfZeile) {
            val oben = "A${b.kopfZeile + 1}"
            append("""<pane ySplit="${b.kopfZeile}" topLeftCell="$oben" activePane="bottomLeft" state="frozen"/>""")
            append("""<selection pane="bottomLeft" activeCell="$oben" sqref="$oben"/>""")
        }
        append("</sheetView></sheetViews>")
        append("""<sheetFormatPr defaultRowHeight="15"/>""")
        if (b.spaltenBreiten.isNotEmpty()) {
            append("<cols>")
            b.spaltenBreiten.forEachIndexed { i, w ->
                append("""<col min="${i + 1}" max="${i + 1}" width="$w" customWidth="1"/>""")
            }
            append("</cols>")
        }
        append("<sheetData>")
        b.zeilen.forEachIndexed { zi, zeile ->
            val r = zi + 1
            append("<row r=\"").append(r).append("\">")
            zeile.forEachIndexed { si, z ->
                val ref = spaltenName(si) + r
                when (z) {
                    is Zelle.Text -> if (z.wert.isNotEmpty() || z.stil != Stil.STANDARD) {
                        append("<c r=\"").append(ref).append("\" t=\"inlineStr\"")
                        if (z.stil != Stil.STANDARD) append(" s=\"").append(z.stil.id).append('"')
                        append("><is><t xml:space=\"preserve\">").append(text(z.wert)).append("</t></is></c>")
                    }
                    is Zelle.Zahl -> if (!z.wert.isNaN() && !z.wert.isInfinite()) {
                        append("<c r=\"").append(ref).append('"')
                        if (z.stil != Stil.STANDARD) append(" s=\"").append(z.stil.id).append('"')
                        append("><v>").append(zahl(z.wert)).append("</v></c>")
                    }
                    Zelle.Leer -> Unit
                }
            }
            append("</row>")
        }
        append("</sheetData>")
        if (b.autoFilter && b.kopfZeile > 0 && b.zeilen.size >= b.kopfZeile) {
            append("""<autoFilter ref="${filterBereich(b, absolut = false)}"/>""")
        }
        append("""<pageMargins left="0.7" right="0.7" top="0.787" bottom="0.787" header="0.3" footer="0.3"/>""")
        append("</worksheet>")
    }

    private fun filterBereich(b: Blatt, absolut: Boolean): String {
        val breite = b.zeilen.getOrNull(b.kopfZeile - 1)?.size?.coerceAtLeast(1) ?: 1
        val von = spaltenName(0)
        val bis = spaltenName(breite - 1)
        val ende = b.zeilen.size.coerceAtLeast(b.kopfZeile)
        return if (absolut) "\$$von\$${b.kopfZeile}:\$$bis\$$ende" else "$von${b.kopfZeile}:$bis$ende"
    }

    /** Excel erlaubt höchstens 31 Zeichen und keine Zeichen aus []:*?/\ im Blattnamen. */
    private fun blattName(name: String): String =
        name.replace(Regex("""[\[\]:*?/\\]"""), " ").take(31).ifBlank { "Blatt" }

    fun spaltenName(index: Int): String {
        var i = index + 1
        val sb = StringBuilder()
        while (i > 0) {
            val rest = (i - 1) % 26
            sb.append('A' + rest)
            i = (i - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun zahl(d: Double): String =
        if (d == floor(d) && abs(d) < 1e15) d.toLong().toString() else d.toString()

    private fun gueltig(c: Char): Boolean =
        c == '\t' || c == '\n' || c == '\r' || (c in ' '..'퟿') || (c in ''..'�') ||
            c.isSurrogate()

    private fun text(s: String): String {
        val sb = StringBuilder(s.length + 8)
        for (c in s) {
            if (!gueltig(c)) continue
            when (c) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun attr(s: String): String = text(s).replace("\"", "&quot;")

    // ====================================================================== Lesen

    /** Ein gelesener Zellwert; [istZahl] für numerische Zellen (auch Datum/Uhrzeit). */
    data class Wert(val text: String, val istZahl: Boolean) {
        val zahl: Double? get() = if (istZahl) text.toDoubleOrNull() else null
    }

    /** Ein gelesenes Tabellenblatt: Zeile → Spalte → Wert (jeweils 1-basiert). */
    class GelesenesBlatt(val name: String, val zellen: Map<Int, Map<Int, Wert>>) {
        fun wert(zeile: Int, spalte: Int): Wert? = zellen[zeile]?.get(spalte)
        val letzteZeile: Int get() = zellen.keys.maxOrNull() ?: 0
    }

    fun lesen(daten: ByteArray): List<GelesenesBlatt> {
        val dateien = try {
            Zip.lesen(daten)
        } catch (ex: Zip.ZipFehler) {
            throw IllegalArgumentException("Keine Excel-Datei (.xlsx): ${ex.message}")
        }
        val workbook = dateien["xl/workbook.xml"] ?: throw IllegalArgumentException("Keine Excel-Datei (.xlsx)")
        val rels = dateien["xl/_rels/workbook.xml.rels"]?.let { relsLesen(it) }.orEmpty()
        val geteilt = dateien["xl/sharedStrings.xml"]?.let { geteilteTexteLesen(it) }.orEmpty()
        return blattListeLesen(workbook).mapNotNull { (name, rid) ->
            val ziel = rels[rid] ?: return@mapNotNull null
            val pfad = when {
                ziel.startsWith("/") -> ziel.removePrefix("/")
                ziel.startsWith("xl/") -> ziel
                else -> "xl/" + ziel.removePrefix("./")
            }
            val bytes = dateien[pfad] ?: return@mapNotNull null
            GelesenesBlatt(name, zellenLesen(bytes, geteilt))
        }
    }

    private fun blattListeLesen(bytes: ByteArray): List<Pair<String, String>> {
        val liste = mutableListOf<Pair<String, String>>()
        object : XmlLeser() {
            override fun start(name: String, attribute: Map<String, String>) {
                if (name == "sheet") {
                    val blatt = attribute["name"] ?: return
                    val id = attribute["id"] ?: return
                    liste += blatt to id
                }
            }
        }.lesen(bytes)
        return liste
    }

    private fun relsLesen(bytes: ByteArray): Map<String, String> {
        val map = HashMap<String, String>()
        object : XmlLeser() {
            override fun start(name: String, attribute: Map<String, String>) {
                if (name == "Relationship") {
                    val id = attribute["Id"] ?: return
                    val target = attribute["Target"] ?: return
                    map[id] = target
                }
            }
        }.lesen(bytes)
        return map
    }

    private fun geteilteTexteLesen(bytes: ByteArray): List<String> {
        val liste = mutableListOf<String>()
        object : XmlLeser() {
            val sb = StringBuilder()
            var inT = false
            var inPhonetik = 0

            override fun start(name: String, attribute: Map<String, String>) {
                when (name) {
                    "si" -> sb.clear()
                    "rPh" -> inPhonetik++
                    "t" -> inT = inPhonetik == 0
                }
            }

            override fun text(t: String) {
                if (inT) sb.append(t)
            }

            override fun ende(name: String) {
                when (name) {
                    "si" -> liste += sb.toString()
                    "rPh" -> inPhonetik--
                    "t" -> inT = false
                }
            }
        }.lesen(bytes)
        return liste
    }

    private fun zellenLesen(bytes: ByteArray, geteilt: List<String>): Map<Int, Map<Int, Wert>> {
        val zeilen = HashMap<Int, HashMap<Int, Wert>>()
        object : XmlLeser() {
            var zeile = 0
            var spalte = 0
            var typ: String? = null
            val v = StringBuilder()
            val inline = StringBuilder()
            var inV = false
            var inT = false
            var inIs = false

            override fun start(name: String, attribute: Map<String, String>) {
                when (name) {
                    "row" -> {
                        zeile = attribute["r"]?.toIntOrNull() ?: (zeile + 1)
                        spalte = 0
                    }
                    "c" -> {
                        val ref = attribute["r"]
                        spalte = if (ref != null) spaltenIndex(ref) else spalte + 1
                        if (ref != null) {
                            ref.dropWhile { it.isLetter() }.toIntOrNull()?.let { zeile = it }
                        }
                        typ = attribute["t"]
                        v.clear()
                        inline.clear()
                    }
                    "v" -> inV = true
                    "is" -> inIs = true
                    "t" -> inT = inIs
                }
            }

            override fun text(t: String) {
                if (inV) v.append(t)
                if (inT) inline.append(t)
            }

            override fun ende(name: String) {
                when (name) {
                    "v" -> inV = false
                    "t" -> inT = false
                    "is" -> inIs = false
                    "c" -> {
                        val wert: Wert? = when (typ) {
                            "s" -> v.toString().trim().toIntOrNull()?.let { geteilt.getOrNull(it) }?.let { Wert(it, false) }
                            "inlineStr" -> Wert(inline.toString(), false)
                            "str" -> Wert(v.toString(), false)
                            "b" -> Wert(if (v.toString().trim() == "1") "Ja" else "Nein", false)
                            "e" -> null
                            else -> v.toString().trim().takeIf { it.isNotEmpty() }?.let { Wert(it, true) }
                        }
                        if (wert != null && wert.text.isNotEmpty() && spalte > 0 && zeile > 0) {
                            zeilen.getOrPut(zeile) { HashMap() }[spalte] = wert
                        }
                    }
                }
            }
        }.lesen(bytes)
        return zeilen
    }

    /** "AB12" → 28 (1-basiert) */
    fun spaltenIndex(ref: String): Int {
        var n = 0
        for (c in ref) {
            if (!c.isLetter()) break
            n = n * 26 + (c.uppercaseChar() - 'A' + 1)
        }
        return n
    }
}
