package de.firstresponder.einsatzstatistik.sicherheit

/*
 * Bausteine für verschlüsselte Sicherungen – in reinem Kotlin, damit eine Sicherung vom
 * Android-Handy auch auf dem iPhone aufgeht (und umgekehrt): SHA-256 (FIPS 180-4),
 * HMAC-SHA256 (RFC 2104), PBKDF2-HMAC-SHA256 (RFC 8018) und AES-256 im CBC-Modus mit
 * PKCS#7-Auffüllung (FIPS 197, SP 800-38A). Die Tests prüfen alles mit den Testvektoren der
 * Standards und gegen javax.crypto.
 */

/** Zufällige Bytes aus dem sicheren Zufallsgenerator des Geräts (für Salz und IV). */
expect fun sichereZufallsBytes(anzahl: Int): ByteArray

// ====================================================================== SHA-256

internal object Sha256 {
    private val K = intArrayOf(
        0x428a2f98, 0x71374491, -0x4a3f0431, -0x164a245b, 0x3956c25b, 0x59f111f1, -0x6dc07d5c, -0x54e3a12b,
        -0x27f85568, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, -0x7f214e02, -0x6423f959, -0x3e640e8c,
        -0x1b64963f, -0x1041b87a, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
        -0x67c1aeae, -0x57ce3993, -0x4ffcd838, -0x40a68039, -0x391ff40d, -0x2a586eb9, 0x06ca6351, 0x14292967,
        0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, -0x7e3d36d2, -0x6d8dd37b,
        -0x5d40175f, -0x57e599b5, -0x3db47490, -0x3893ae5d, -0x2e6d17e7, -0x2966f9dc, -0xbf1ca7b, 0x106aa070,
        0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
        0x748f82ee, 0x78a5636f, -0x7b3787ec, -0x7338fdf8, -0x6f410006, -0x5baf9315, -0x41065c09, -0x398e870e,
    )

    val START = intArrayOf(
        0x6a09e667, -0x4498517b, 0x3c6ef372, -0x5ab00ac6, 0x510e527f, -0x64fa9774, 0x1f83d9ab, 0x5be0cd19,
    )

    /** Verarbeitet einen 64-Byte-Block ([w] enthält die ersten 16 Wörter und wird überschrieben). */
    fun block(h: IntArray, w: IntArray) {
        for (t in 16 until 64) {
            val x = w[t - 15]
            val y = w[t - 2]
            val s0 = (x ushr 7 or (x shl 25)) xor (x ushr 18 or (x shl 14)) xor (x ushr 3)
            val s1 = (y ushr 17 or (y shl 15)) xor (y ushr 19 or (y shl 13)) xor (y ushr 10)
            w[t] = w[t - 16] + s0 + w[t - 7] + s1
        }
        var a = h[0]; var b = h[1]; var c = h[2]; var d = h[3]
        var e = h[4]; var f = h[5]; var g = h[6]; var hh = h[7]
        for (t in 0 until 64) {
            val s1 = (e ushr 6 or (e shl 26)) xor (e ushr 11 or (e shl 21)) xor (e ushr 25 or (e shl 7))
            val ch = (e and f) xor (e.inv() and g)
            val t1 = hh + s1 + ch + K[t] + w[t]
            val s0 = (a ushr 2 or (a shl 30)) xor (a ushr 13 or (a shl 19)) xor (a ushr 22 or (a shl 10))
            val maj = (a and b) xor (a and c) xor (b and c)
            val t2 = s0 + maj
            hh = g; g = f; f = e; e = d + t1
            d = c; c = b; b = a; a = t1 + t2
        }
        h[0] += a; h[1] += b; h[2] += c; h[3] += d
        h[4] += e; h[5] += f; h[6] += g; h[7] += hh
    }

    /** Hash über mehrere Teile, die nacheinander kommen. */
    fun hash(vararg teile: ByteArray): ByteArray {
        val s = Strom()
        teile.forEach { s.weiter(it) }
        return s.fertig()
    }

    /** Fortlaufender Hash: Daten in beliebigen Stücken, am Ende [fertig]. */
    class Strom(start: IntArray = START, vorher: Long = 0L) {
        val h = start.copyOf()
        private val puffer = ByteArray(64)
        private var imPuffer = 0
        private var laenge = vorher
        private val w = IntArray(64)

        fun weiter(daten: ByteArray, von: Int = 0, bis: Int = daten.size) {
            var i = von
            while (i < bis) {
                puffer[imPuffer++] = daten[i++]
                if (imPuffer == 64) {
                    verarbeiten()
                    imPuffer = 0
                }
            }
            laenge += (bis - von)
        }

        fun fertig(): ByteArray {
            val bits = laenge * 8
            weiterOhneZaehlen(0x80.toByte())
            while (imPuffer != 56) weiterOhneZaehlen(0)
            for (i in 7 downTo 0) weiterOhneZaehlen((bits ushr (8 * i)).toByte())
            return alsBytes(h)
        }

        private fun weiterOhneZaehlen(b: Byte) {
            puffer[imPuffer++] = b
            if (imPuffer == 64) {
                verarbeiten()
                imPuffer = 0
            }
        }

        private fun verarbeiten() {
            for (t in 0 until 16) {
                val o = t * 4
                w[t] = (puffer[o].toInt() and 0xff shl 24) or (puffer[o + 1].toInt() and 0xff shl 16) or
                    (puffer[o + 2].toInt() and 0xff shl 8) or (puffer[o + 3].toInt() and 0xff)
            }
            block(h, w)
        }
    }

    fun alsBytes(h: IntArray): ByteArray {
        val r = ByteArray(32)
        for (i in 0 until 8) {
            r[i * 4] = (h[i] ushr 24).toByte()
            r[i * 4 + 1] = (h[i] ushr 16).toByte()
            r[i * 4 + 2] = (h[i] ushr 8).toByte()
            r[i * 4 + 3] = h[i].toByte()
        }
        return r
    }
}

// ====================================================================== HMAC-SHA256 und PBKDF2

/** HMAC-SHA256 mit vorberechneten Innen- und Außenzuständen (schnell bei vielen Aufrufen). */
internal class HmacSha256(schluessel: ByteArray) {
    private val innen: IntArray
    private val aussen: IntArray

    init {
        val k = (if (schluessel.size > 64) Sha256.hash(schluessel) else schluessel).copyOf(64)
        innen = zustandNach(ByteArray(64) { (k[it].toInt() xor 0x36).toByte() })
        aussen = zustandNach(ByteArray(64) { (k[it].toInt() xor 0x5c).toByte() })
    }

    fun mac(vararg teile: ByteArray): ByteArray {
        val i = Sha256.Strom(innen, 64)
        teile.forEach { i.weiter(it) }
        val o = Sha256.Strom(aussen, 64)
        o.weiter(i.fertig())
        return o.fertig()
    }

    /**
     * Schneller Weg für PBKDF2: HMAC über genau 32 Byte, gegeben und zurück als 8 Wörter.
     * Zwei Blockberechnungen statt der allgemeinen Pufferung.
     */
    fun mac32(eingabe: IntArray, ausgabe: IntArray, w: IntArray, h: IntArray) {
        innen.copyInto(h)
        eingabe.copyInto(w, 0, 0, 8)
        w[8] = 0x80000000.toInt()
        for (t in 9 until 15) w[t] = 0
        w[15] = (64 + 32) * 8
        Sha256.block(h, w)
        h.copyInto(w, 0, 0, 8)
        aussen.copyInto(h)
        w[8] = 0x80000000.toInt()
        for (t in 9 until 15) w[t] = 0
        w[15] = (64 + 32) * 8
        Sha256.block(h, w)
        h.copyInto(ausgabe, 0, 0, 8)
    }

    private fun zustandNach(block: ByteArray): IntArray {
        val h = Sha256.START.copyOf()
        val w = IntArray(64)
        for (t in 0 until 16) {
            val o = t * 4
            w[t] = (block[o].toInt() and 0xff shl 24) or (block[o + 1].toInt() and 0xff shl 16) or
                (block[o + 2].toInt() and 0xff shl 8) or (block[o + 3].toInt() and 0xff)
        }
        Sha256.block(h, w)
        return h
    }
}

/** PBKDF2-HMAC-SHA256 (RFC 8018) – leitet aus Passwort und Salz einen Schlüssel ab. */
internal fun pbkdf2(passwort: ByteArray, salz: ByteArray, runden: Int, laenge: Int): ByteArray {
    require(runden >= 1 && laenge >= 1)
    val prf = HmacSha256(passwort)
    val ergebnis = ByteArray(laenge)
    val u = IntArray(8)
    val summe = IntArray(8)
    val w = IntArray(64)
    val h = IntArray(8)
    var block = 1
    var pos = 0
    while (pos < laenge) {
        val zaehler = byteArrayOf((block ushr 24).toByte(), (block ushr 16).toByte(), (block ushr 8).toByte(), block.toByte())
        val erstes = prf.mac(salz, zaehler)
        for (i in 0 until 8) {
            u[i] = (erstes[i * 4].toInt() and 0xff shl 24) or (erstes[i * 4 + 1].toInt() and 0xff shl 16) or
                (erstes[i * 4 + 2].toInt() and 0xff shl 8) or (erstes[i * 4 + 3].toInt() and 0xff)
            summe[i] = u[i]
        }
        for (r in 1 until runden) {
            prf.mac32(u, u, w, h)
            for (i in 0 until 8) summe[i] = summe[i] xor u[i]
        }
        val bytes = Sha256.alsBytes(summe)
        val n = minOf(32, laenge - pos)
        bytes.copyInto(ergebnis, pos, 0, n)
        pos += n
        block++
    }
    return ergebnis
}

// ====================================================================== AES-256-CBC

internal class Aes256(schluessel: ByteArray) {
    private val runden: IntArray

    init {
        require(schluessel.size == 32) { "AES-256 braucht 32 Byte" }
        // Schlüsselerweiterung: 15 Rundenschlüssel à 16 Byte (60 Wörter)
        val w = IntArray(60)
        for (i in 0 until 8) {
            w[i] = (schluessel[4 * i].toInt() and 0xff shl 24) or (schluessel[4 * i + 1].toInt() and 0xff shl 16) or
                (schluessel[4 * i + 2].toInt() and 0xff shl 8) or (schluessel[4 * i + 3].toInt() and 0xff)
        }
        var rcon = 1
        for (i in 8 until 60) {
            var t = w[i - 1]
            if (i % 8 == 0) {
                t = (t shl 8) or (t ushr 24)
                t = subWort(t) xor (rcon shl 24)
                rcon = xtime(rcon)
            } else if (i % 8 == 4) {
                t = subWort(t)
            }
            w[i] = w[i - 8] xor t
        }
        runden = w
    }

    fun verschluesseln(ein: ByteArray, von: Int, aus: ByteArray, nach: Int) {
        val s = IntArray(16) { ein[von + it].toInt() and 0xff }
        rundenschluessel(s, 0)
        for (r in 1 until 14) {
            for (i in 0 until 16) s[i] = SBOX[s[i]]
            zeilenSchieben(s)
            spaltenMischen(s)
            rundenschluessel(s, r)
        }
        for (i in 0 until 16) s[i] = SBOX[s[i]]
        zeilenSchieben(s)
        rundenschluessel(s, 14)
        for (i in 0 until 16) aus[nach + i] = s[i].toByte()
    }

    fun entschluesseln(ein: ByteArray, von: Int, aus: ByteArray, nach: Int) {
        val s = IntArray(16) { ein[von + it].toInt() and 0xff }
        rundenschluessel(s, 14)
        for (r in 13 downTo 1) {
            zeilenZurueck(s)
            for (i in 0 until 16) s[i] = INV_SBOX[s[i]]
            rundenschluessel(s, r)
            spaltenZurueck(s)
        }
        zeilenZurueck(s)
        for (i in 0 until 16) s[i] = INV_SBOX[s[i]]
        rundenschluessel(s, 0)
        for (i in 0 until 16) aus[nach + i] = s[i].toByte()
    }

    // Zustand spaltenweise: s[4*c + r]
    private fun rundenschluessel(s: IntArray, runde: Int) {
        for (c in 0 until 4) {
            val k = runden[runde * 4 + c]
            s[4 * c] = s[4 * c] xor (k ushr 24 and 0xff)
            s[4 * c + 1] = s[4 * c + 1] xor (k ushr 16 and 0xff)
            s[4 * c + 2] = s[4 * c + 2] xor (k ushr 8 and 0xff)
            s[4 * c + 3] = s[4 * c + 3] xor (k and 0xff)
        }
    }

    private fun zeilenSchieben(s: IntArray) {
        var t = s[1]; s[1] = s[5]; s[5] = s[9]; s[9] = s[13]; s[13] = t
        t = s[2]; s[2] = s[10]; s[10] = t
        t = s[6]; s[6] = s[14]; s[14] = t
        t = s[15]; s[15] = s[11]; s[11] = s[7]; s[7] = s[3]; s[3] = t
    }

    private fun zeilenZurueck(s: IntArray) {
        var t = s[13]; s[13] = s[9]; s[9] = s[5]; s[5] = s[1]; s[1] = t
        t = s[2]; s[2] = s[10]; s[10] = t
        t = s[6]; s[6] = s[14]; s[14] = t
        t = s[3]; s[3] = s[7]; s[7] = s[11]; s[11] = s[15]; s[15] = t
    }

    private fun spaltenMischen(s: IntArray) {
        for (c in 0 until 4) {
            val o = 4 * c
            val a0 = s[o]; val a1 = s[o + 1]; val a2 = s[o + 2]; val a3 = s[o + 3]
            val alle = a0 xor a1 xor a2 xor a3
            s[o] = a0 xor alle xor xtime(a0 xor a1)
            s[o + 1] = a1 xor alle xor xtime(a1 xor a2)
            s[o + 2] = a2 xor alle xor xtime(a2 xor a3)
            s[o + 3] = a3 xor alle xor xtime(a3 xor a0)
        }
    }

    private fun spaltenZurueck(s: IntArray) {
        for (c in 0 until 4) {
            val o = 4 * c
            val a0 = s[o]; val a1 = s[o + 1]; val a2 = s[o + 2]; val a3 = s[o + 3]
            s[o] = mul(a0, 14) xor mul(a1, 11) xor mul(a2, 13) xor mul(a3, 9)
            s[o + 1] = mul(a0, 9) xor mul(a1, 14) xor mul(a2, 11) xor mul(a3, 13)
            s[o + 2] = mul(a0, 13) xor mul(a1, 9) xor mul(a2, 14) xor mul(a3, 11)
            s[o + 3] = mul(a0, 11) xor mul(a1, 13) xor mul(a2, 9) xor mul(a3, 14)
        }
    }

    companion object {
        private val SBOX = IntArray(256)
        private val INV_SBOX = IntArray(256)

        init {
            // S-Box aus dem multiplikativen Inversen in GF(2^8) und der affinen Abbildung (FIPS 197, 5.1.1)
            var p = 1
            var q = 1
            do {
                p = p xor (p shl 1) xor (if (p and 0x80 != 0) 0x1b else 0)
                p = p and 0xff
                q = q xor (q shl 1)
                q = q xor (q shl 2)
                q = q xor (q shl 4)
                q = q and 0xff
                if (q and 0x80 != 0) q = q xor 0x09
                val x = q xor rotl8(q, 1) xor rotl8(q, 2) xor rotl8(q, 3) xor rotl8(q, 4)
                SBOX[p] = (x xor 0x63) and 0xff
            } while (p != 1)
            SBOX[0] = 0x63
            for (i in 0 until 256) INV_SBOX[SBOX[i]] = i
        }

        private fun rotl8(x: Int, n: Int): Int = ((x shl n) or (x ushr (8 - n))) and 0xff

        private fun xtime(x: Int): Int = ((x shl 1) xor (if (x and 0x80 != 0) 0x1b else 0)) and 0xff

        private fun mul(a: Int, b: Int): Int {
            var x = a
            var y = b
            var r = 0
            while (y != 0) {
                if (y and 1 != 0) r = r xor x
                x = xtime(x)
                y = y ushr 1
            }
            return r
        }

        private fun subWort(w: Int): Int =
            (SBOX[w ushr 24 and 0xff] shl 24) or (SBOX[w ushr 16 and 0xff] shl 16) or
                (SBOX[w ushr 8 and 0xff] shl 8) or SBOX[w and 0xff]
    }
}

/** AES-256-CBC mit PKCS#7-Auffüllung. */
internal object AesCbc {
    fun verschluesseln(schluessel: ByteArray, iv: ByteArray, klartext: ByteArray): ByteArray {
        require(iv.size == 16)
        val aes = Aes256(schluessel)
        val auffuellen = 16 - klartext.size % 16
        val daten = klartext.copyOf(klartext.size + auffuellen)
        for (i in klartext.size until daten.size) daten[i] = auffuellen.toByte()
        val aus = ByteArray(daten.size)
        val kette = iv.copyOf()
        var o = 0
        while (o < daten.size) {
            for (i in 0 until 16) kette[i] = (kette[i].toInt() xor daten[o + i].toInt()).toByte()
            aes.verschluesseln(kette, 0, aus, o)
            aus.copyInto(kette, 0, o, o + 16)
            o += 16
        }
        return aus
    }

    /** Wirft bei falscher Länge oder falscher Auffüllung. */
    fun entschluesseln(schluessel: ByteArray, iv: ByteArray, geheim: ByteArray): ByteArray {
        require(iv.size == 16)
        require(geheim.isNotEmpty() && geheim.size % 16 == 0) { "Ungültige Länge" }
        val aes = Aes256(schluessel)
        val aus = ByteArray(geheim.size)
        var vorher = iv
        var o = 0
        while (o < geheim.size) {
            aes.entschluesseln(geheim, o, aus, o)
            for (i in 0 until 16) aus[o + i] = (aus[o + i].toInt() xor vorher[i].toInt()).toByte()
            vorher = geheim.copyOfRange(o, o + 16)
            o += 16
        }
        val n = aus.last().toInt() and 0xff
        require(n in 1..16 && (aus.size - n until aus.size).all { (aus[it].toInt() and 0xff) == n }) { "Ungültige Auffüllung" }
        return aus.copyOf(aus.size - n)
    }
}

/** Vergleich in konstanter Zeit (für Prüfsummen). */
internal fun gleicheBytes(a: ByteArray, b: ByteArray): Boolean {
    if (a.size != b.size) return false
    var d = 0
    for (i in a.indices) d = d or (a[i].toInt() xor b[i].toInt())
    return d == 0
}
