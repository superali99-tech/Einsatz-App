package de.firstresponder.einsatzstatistik.excel

/**
 * Sehr kleiner XML-Leser für die Teile einer Excel-Datei (ähnlich SAX).
 *
 * Er meldet Start- und End-Tags (ohne Namensraum-Präfix) mit ihren Attributen und den Text
 * dazwischen. Kommentare, Verarbeitungsanweisungen und DOCTYPE werden übersprungen;
 * eigene Entitäten werden bewusst nicht ausgewertet (Schutz vor manipulierten Dateien).
 */
internal abstract class XmlLeser {
    open fun start(name: String, attribute: Map<String, String>) {}
    open fun text(t: String) {}
    open fun ende(name: String) {}

    class XmlFehler(meldung: String) : IllegalArgumentException(meldung)

    fun lesen(bytes: ByteArray) {
        val s = dekodieren(bytes)
        var i = 0
        val n = s.length
        val stapel = ArrayList<String>()
        val text = StringBuilder()

        fun textMelden() {
            if (text.isNotEmpty()) {
                text(text.toString())
                text.clear()
            }
        }

        while (i < n) {
            val c = s[i]
            if (c != '<') {
                val lt = s.indexOf('<', i).let { if (it < 0) n else it }
                zeichenUndEntitaeten(s, i, lt, text, attribut = false)
                i = lt
                continue
            }
            when {
                s.startsWith("<!--", i) -> {
                    val e = s.indexOf("-->", i + 4)
                    if (e < 0) throw XmlFehler("Kommentar nicht beendet")
                    i = e + 3
                }
                s.startsWith("<![CDATA[", i) -> {
                    val e = s.indexOf("]]>", i + 9)
                    if (e < 0) throw XmlFehler("CDATA nicht beendet")
                    zeilenEnden(s, i + 9, e, text)
                    i = e + 3
                }
                s.startsWith("<?", i) -> {
                    val e = s.indexOf("?>", i + 2)
                    if (e < 0) throw XmlFehler("Anweisung nicht beendet")
                    i = e + 2
                }
                s.startsWith("<!", i) -> {
                    // DOCTYPE (auch mit internem Teil in [...]) überspringen
                    var tiefe = 0
                    var k = i + 2
                    while (k < n) {
                        val z = s[k]
                        if (z == '[') tiefe++ else if (z == ']') tiefe-- else if (z == '>' && tiefe <= 0) break
                        k++
                    }
                    if (k >= n) throw XmlFehler("DOCTYPE nicht beendet")
                    i = k + 1
                }
                s.startsWith("</", i) -> {
                    textMelden()
                    val e = s.indexOf('>', i + 2)
                    if (e < 0) throw XmlFehler("End-Tag nicht beendet")
                    val name = s.substring(i + 2, e).trim()
                    if (stapel.isEmpty() || stapel.last() != name) throw XmlFehler("Unerwartetes </$name>")
                    stapel.removeAt(stapel.size - 1)
                    ende(lokal(name))
                    i = e + 1
                }
                else -> {
                    textMelden()
                    var k = i + 1
                    while (k < n && !s[k].istLeer() && s[k] != '>' && s[k] != '/') k++
                    val name = s.substring(i + 1, k)
                    if (name.isEmpty()) throw XmlFehler("Tag ohne Namen")
                    val attribute = LinkedHashMap<String, String>()
                    var leer = false
                    while (true) {
                        while (k < n && s[k].istLeer()) k++
                        if (k >= n) throw XmlFehler("Tag nicht beendet")
                        if (s[k] == '>') {
                            k++
                            break
                        }
                        if (s[k] == '/') {
                            if (k + 1 >= n || s[k + 1] != '>') throw XmlFehler("Ungültiges Tag")
                            leer = true
                            k += 2
                            break
                        }
                        val a = k
                        while (k < n && s[k] != '=' && !s[k].istLeer() && s[k] != '>' && s[k] != '/') k++
                        val aName = s.substring(a, k)
                        while (k < n && s[k].istLeer()) k++
                        if (k >= n || s[k] != '=') throw XmlFehler("Attribut ohne Wert")
                        k++
                        while (k < n && s[k].istLeer()) k++
                        if (k >= n || (s[k] != '"' && s[k] != '\'')) throw XmlFehler("Attributwert ohne Anführungszeichen")
                        val q = s[k]
                        val e = s.indexOf(q, k + 1)
                        if (e < 0) throw XmlFehler("Attributwert nicht beendet")
                        if (aName != "xmlns" && !aName.startsWith("xmlns:")) {
                            val wert = StringBuilder()
                            zeichenUndEntitaeten(s, k + 1, e, wert, attribut = true)
                            val schluessel = lokal(aName)
                            if (schluessel !in attribute) attribute[schluessel] = wert.toString()
                        }
                        k = e + 1
                    }
                    val lokalerName = lokal(name)
                    start(lokalerName, attribute)
                    if (leer) ende(lokalerName) else stapel.add(name)
                    i = k
                }
            }
        }
        textMelden()
        if (stapel.isNotEmpty()) throw XmlFehler("Datei endet mitten im Element <${stapel.last()}>")
    }

    private fun Char.istLeer(): Boolean = this == ' ' || this == '\t' || this == '\n' || this == '\r'

    private fun lokal(name: String): String = name.substringAfter(':')

    /** Text mit Zeilenende-Normalisierung (\r\n und \r → \n). */
    private fun zeilenEnden(s: String, von: Int, bis: Int, aus: StringBuilder) {
        var i = von
        while (i < bis) {
            val c = s[i]
            if (c == '\r') {
                aus.append('\n')
                if (i + 1 < bis && s[i + 1] == '\n') i++
            } else {
                aus.append(c)
            }
            i++
        }
    }

    private fun zeichenUndEntitaeten(s: String, von: Int, bis: Int, aus: StringBuilder, attribut: Boolean) {
        var i = von
        while (i < bis) {
            val c = s[i]
            when {
                c == '&' -> {
                    val e = s.indexOf(';', i + 1)
                    if (e < 0 || e >= bis || e - i > 12) {
                        aus.append(c)
                        i++
                        continue
                    }
                    val name = s.substring(i + 1, e)
                    val ersatz: String? = when {
                        name == "lt" -> "<"
                        name == "gt" -> ">"
                        name == "amp" -> "&"
                        name == "quot" -> "\""
                        name == "apos" -> "'"
                        name.startsWith("#x") || name.startsWith("#X") -> name.substring(2).toIntOrNull(16)?.let { zeichen(it) }
                        name.startsWith("#") -> name.substring(1).toIntOrNull()?.let { zeichen(it) }
                        else -> null
                    }
                    if (ersatz == null) {
                        aus.appendRange(s, i, e + 1)
                    } else {
                        aus.append(ersatz)
                    }
                    i = e + 1
                }
                c == '\r' -> {
                    aus.append(if (attribut) ' ' else '\n')
                    if (i + 1 < bis && s[i + 1] == '\n') i++
                    i++
                }
                attribut && (c == '\n' || c == '\t') -> {
                    aus.append(' ')
                    i++
                }
                else -> {
                    aus.append(c)
                    i++
                }
            }
        }
    }

    private fun zeichen(code: Int): String? {
        if (code < 0 || code > 0x10FFFF || code in 0xD800..0xDFFF) return null
        return if (code < 0x10000) {
            code.toChar().toString()
        } else {
            val v = code - 0x10000
            charArrayOf((0xD800 + (v shr 10)).toChar(), (0xDC00 + (v and 0x3FF)).toChar()).concatToString()
        }
    }

    private fun dekodieren(b: ByteArray): String {
        if (b.size >= 2 && b[0] == 0xFE.toByte() && b[1] == 0xFF.toByte()) return utf16(b, 2, grossEndian = true)
        if (b.size >= 2 && b[0] == 0xFF.toByte() && b[1] == 0xFE.toByte()) return utf16(b, 2, grossEndian = false)
        val start = if (b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()) 3 else 0
        return b.decodeToString(start, b.size)
    }

    private fun utf16(b: ByteArray, von: Int, grossEndian: Boolean): String {
        val sb = StringBuilder((b.size - von) / 2)
        var i = von
        while (i + 1 < b.size) {
            val hi = b[i].toInt() and 0xff
            val lo = b[i + 1].toInt() and 0xff
            sb.append((if (grossEndian) (hi shl 8) or lo else (lo shl 8) or hi).toChar())
            i += 2
        }
        return sb.toString()
    }
}
