package de.firstresponder.einsatzstatistik.excel

/*
 * Deflate (RFC 1951) zum Entpacken und Packen, in reinem Kotlin.
 * Das Entpacken folgt dem bekannten Referenz-Decoder "puff" von Mark Adler.
 */

private val LAENGE_BASIS = intArrayOf(3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258)
private val LAENGE_EXTRA = intArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0)
private val ABSTAND_BASIS = intArrayOf(1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577)
private val ABSTAND_EXTRA = intArrayOf(0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13)
private const val MAXBITS = 15

object Inflate {
    class DeflateFehler(meldung: String) : IllegalArgumentException(meldung)

    /** Entpackt rohe Deflate-Daten aus [d] von [von] bis [bis]; höchstens [max] Bytes Ergebnis. */
    fun entpacken(d: ByteArray, von: Int, bis: Int, max: Int): ByteArray =
        Entpacker(d, von, bis, max).alles()

    private class Huffman(val anzahl: IntArray = IntArray(MAXBITS + 1), val symbole: IntArray)

    private class Entpacker(val ein: ByteArray, var pos: Int, val ende: Int, val max: Int) {
        val aus = Puffer(minOf(maxOf(max, 64), 1 shl 20))
        var bitPuffer = 0
        var bitAnzahl = 0

        fun bits(n: Int): Int {
            var wert = bitPuffer
            while (bitAnzahl < n) {
                if (pos >= ende) throw DeflateFehler("Daten zu kurz")
                wert = wert or ((ein[pos++].toInt() and 0xff) shl bitAnzahl)
                bitAnzahl += 8
            }
            bitPuffer = wert ushr n
            bitAnzahl -= n
            return wert and ((1 shl n) - 1)
        }

        fun alles(): ByteArray {
            do {
                val letzter = bits(1)
                when (bits(2)) {
                    0 -> gespeichert()
                    1 -> codes(FEST_LAENGEN, FEST_ABSTAENDE)
                    2 -> dynamisch()
                    else -> throw DeflateFehler("Ungültiger Blocktyp")
                }
            } while (letzter == 0)
            return aus.inhalt()
        }

        fun gespeichert() {
            bitPuffer = 0
            bitAnzahl = 0
            if (pos + 4 > ende) throw DeflateFehler("Daten zu kurz")
            val len = (ein[pos].toInt() and 0xff) or ((ein[pos + 1].toInt() and 0xff) shl 8)
            val nlen = (ein[pos + 2].toInt() and 0xff) or ((ein[pos + 3].toInt() and 0xff) shl 8)
            pos += 4
            if (len != (nlen.inv() and 0xffff)) throw DeflateFehler("Ungültiger Block")
            if (pos + len > ende) throw DeflateFehler("Daten zu kurz")
            pruefeGroesse(len)
            aus.bytes(ein, pos, pos + len)
            pos += len
        }

        fun pruefeGroesse(n: Int) {
            if (aus.groesse.toLong() + n > max) throw DeflateFehler("Mehr Daten als angegeben")
        }

        fun dekodieren(h: Huffman): Int {
            var code = 0
            var erster = 0
            var index = 0
            for (len in 1..MAXBITS) {
                code = code or bits(1)
                val anzahl = h.anzahl[len]
                if (code - anzahl < erster) return h.symbole[index + (code - erster)]
                index += anzahl
                erster += anzahl
                erster = erster shl 1
                code = code shl 1
            }
            throw DeflateFehler("Ungültiger Code")
        }

        fun codes(laengen: Huffman, abstaende: Huffman) {
            while (true) {
                var symbol = dekodieren(laengen)
                if (symbol < 256) {
                    pruefeGroesse(1)
                    aus.byte(symbol)
                } else if (symbol == 256) {
                    return
                } else {
                    symbol -= 257
                    if (symbol >= 29) throw DeflateFehler("Ungültige Länge")
                    val len = LAENGE_BASIS[symbol] + bits(LAENGE_EXTRA[symbol])
                    val ds = dekodieren(abstaende)
                    if (ds >= 30) throw DeflateFehler("Ungültiger Abstand")
                    val abstand = ABSTAND_BASIS[ds] + bits(ABSTAND_EXTRA[ds])
                    if (abstand > aus.groesse) throw DeflateFehler("Abstand zu weit")
                    pruefeGroesse(len)
                    aus.zurueckKopieren(abstand, len)
                }
            }
        }

        fun dynamisch() {
            val nlen = bits(5) + 257
            val nabst = bits(5) + 1
            val ncode = bits(4) + 4
            if (nlen > 286 || nabst > 30) throw DeflateFehler("Ungültige Codeanzahl")
            val laengen = IntArray(320)
            for (i in 0 until ncode) laengen[REIHENFOLGE[i]] = bits(3)
            val codeCodes = bauen(laengen, 19)
            if (codeCodes.second != 0) throw DeflateFehler("Unvollständige Codes")
            var index = 0
            while (index < nlen + nabst) {
                var symbol = dekodieren(codeCodes.first)
                if (symbol < 16) {
                    laengen[index++] = symbol
                } else {
                    var len = 0
                    when (symbol) {
                        16 -> {
                            if (index == 0) throw DeflateFehler("Wiederholung ohne Vorgänger")
                            len = laengen[index - 1]
                            symbol = 3 + bits(2)
                        }
                        17 -> symbol = 3 + bits(3)
                        else -> symbol = 11 + bits(7)
                    }
                    if (index + symbol > nlen + nabst) throw DeflateFehler("Zu viele Längen")
                    repeat(symbol) { laengen[index++] = len }
                }
            }
            if (laengen[256] == 0) throw DeflateFehler("Kein Blockende")
            val l = bauen(laengen, nlen)
            if (l.second < 0 || (l.second > 0 && nlen != l.first.anzahl[0] + l.first.anzahl[1])) {
                throw DeflateFehler("Ungültige Längencodes")
            }
            val a = bauen(laengen.copyOfRange(nlen, nlen + nabst), nabst)
            if (a.second < 0 || (a.second > 0 && nabst != a.first.anzahl[0] + a.first.anzahl[1])) {
                throw DeflateFehler("Ungültige Abstandscodes")
            }
            codes(l.first, a.first)
        }
    }

    /** Baut eine kanonische Huffman-Tabelle; zweiter Wert: 0 = vollständig, > 0 unvollständig, < 0 überbelegt. */
    private fun bauen(laengen: IntArray, n: Int): Pair<Huffman, Int> {
        val h = Huffman(symbole = IntArray(n))
        for (s in 0 until n) h.anzahl[laengen[s]]++
        if (h.anzahl[0] == n) return h to 0
        var uebrig = 1
        for (len in 1..MAXBITS) {
            uebrig = uebrig shl 1
            uebrig -= h.anzahl[len]
            if (uebrig < 0) return h to uebrig
        }
        val offs = IntArray(MAXBITS + 1)
        for (len in 1 until MAXBITS) offs[len + 1] = offs[len] + h.anzahl[len]
        for (s in 0 until n) if (laengen[s] != 0) h.symbole[offs[laengen[s]]++] = s
        return h to uebrig
    }

    private val REIHENFOLGE = intArrayOf(16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15)

    private val FEST_LAENGEN: Huffman = bauen(
        IntArray(288) { s -> if (s < 144) 8 else if (s < 256) 9 else if (s < 280) 7 else 8 },
        288,
    ).first
    private val FEST_ABSTAENDE: Huffman = bauen(IntArray(30) { 5 }, 30).first
}

/** Packt Daten mit Deflate (LZ77 und feste Huffman-Codes) – genug für XML in Excel-Dateien. */
object Deflate {
    private const val FENSTER = 32768
    private const val HASH_BITS = 15
    private const val MAX_KETTE = 48
    private const val MIN_TREFFER = 3
    private const val MAX_TREFFER = 258

    fun packen(d: ByteArray): ByteArray {
        val aus = BitSchreiber(d.size / 4 + 64)
        aus.bits(1, 1) // letzter Block
        aus.bits(1, 2) // feste Huffman-Codes
        val kopf = IntArray(1 shl HASH_BITS) { -1 }
        val vorher = IntArray(FENSTER)
        var i = 0
        fun hash(p: Int): Int =
            (((d[p].toInt() and 0xff) shl 10) xor ((d[p + 1].toInt() and 0xff) shl 5) xor (d[p + 2].toInt() and 0xff)) and
                ((1 shl HASH_BITS) - 1)
        fun eintragen(p: Int) {
            if (p + MIN_TREFFER > d.size) return
            val h = hash(p)
            vorher[p and (FENSTER - 1)] = kopf[h]
            kopf[h] = p
        }
        while (i < d.size) {
            var besteLaenge = 0
            var besterAbstand = 0
            if (i + MIN_TREFFER <= d.size) {
                var kandidat = kopf[hash(i)]
                var kette = MAX_KETTE
                val grenze = minOf(MAX_TREFFER, d.size - i)
                while (kandidat >= 0 && i - kandidat <= FENSTER && kette-- > 0) {
                    if (d[kandidat + besteLaenge] == d[i + besteLaenge]) {
                        var l = 0
                        while (l < grenze && d[kandidat + l] == d[i + l]) l++
                        if (l > besteLaenge) {
                            besteLaenge = l
                            besterAbstand = i - kandidat
                            if (l == grenze) break
                        }
                    }
                    val naechster = vorher[kandidat and (FENSTER - 1)]
                    if (naechster >= kandidat) break
                    kandidat = naechster
                }
            }
            if (besteLaenge >= MIN_TREFFER) {
                laengeSchreiben(aus, besteLaenge)
                abstandSchreiben(aus, besterAbstand)
                repeat(besteLaenge) { eintragen(i++) }
            } else {
                symbolSchreiben(aus, d[i].toInt() and 0xff)
                eintragen(i++)
            }
        }
        symbolSchreiben(aus, 256)
        return aus.fertig()
    }

    private fun symbolSchreiben(aus: BitSchreiber, s: Int) {
        when {
            s < 144 -> aus.code(0x30 + s, 8)
            s < 256 -> aus.code(0x190 + (s - 144), 9)
            s < 280 -> aus.code(s - 256, 7)
            else -> aus.code(0xC0 + (s - 280), 8)
        }
    }

    private fun laengeSchreiben(aus: BitSchreiber, laenge: Int) {
        val i = if (laenge == 258) 28 else {
            var k = 27
            while (LAENGE_BASIS[k] > laenge) k--
            k
        }
        symbolSchreiben(aus, 257 + i)
        if (LAENGE_EXTRA[i] > 0) aus.bits(laenge - LAENGE_BASIS[i], LAENGE_EXTRA[i])
    }

    private fun abstandSchreiben(aus: BitSchreiber, abstand: Int) {
        var k = 29
        while (ABSTAND_BASIS[k] > abstand) k--
        aus.code(k, 5)
        if (ABSTAND_EXTRA[k] > 0) aus.bits(abstand - ABSTAND_BASIS[k], ABSTAND_EXTRA[k])
    }

    private class BitSchreiber(anfang: Int) {
        val puffer = Puffer(maxOf(anfang, 64))
        var wert = 0
        var anzahl = 0

        /** Schreibt [n] Bits von [v], niedrigstes Bit zuerst. */
        fun bits(v: Int, n: Int) {
            wert = wert or (v shl anzahl)
            anzahl += n
            while (anzahl >= 8) {
                puffer.byte(wert and 0xff)
                wert = wert ushr 8
                anzahl -= 8
            }
        }

        /** Huffman-Codes werden mit dem höchsten Bit zuerst geschrieben. */
        fun code(c: Int, n: Int) {
            var r = 0
            var x = c
            repeat(n) {
                r = (r shl 1) or (x and 1)
                x = x ushr 1
            }
            bits(r, n)
        }

        fun fertig(): ByteArray {
            if (anzahl > 0) puffer.byte(wert and 0xff)
            wert = 0
            anzahl = 0
            return puffer.inhalt()
        }
    }
}
