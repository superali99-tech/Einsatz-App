package de.firstresponder.einsatzstatistik.excel

/**
 * ZIP-Dateien lesen und schreiben, ohne Fremdbibliotheken und auf allen Geräten gleich
 * (eine .xlsx-Datei ist ein ZIP-Archiv). Gelesen werden die Verfahren "gespeichert" und
 * "Deflate", geschrieben wird mit Deflate ([Deflate]).
 */
object Zip {

    class ZipFehler(meldung: String) : IllegalArgumentException(meldung)

    /**
     * Liest alle Dateien des Archivs: Name → Inhalt. Ordner werden übersprungen.
     * [maxGesamt] begrenzt die entpackte Gesamtgröße (Schutz vor "ZIP-Bomben").
     */
    fun lesen(daten: ByteArray, maxGesamt: Long = 200L * 1024 * 1024): Map<String, ByteArray> {
        val eocd = endeFinden(daten) ?: throw ZipFehler("Keine ZIP-Datei")
        val anzahl = u16(daten, eocd + 10)
        val cdGroesse = u32(daten, eocd + 12)
        val cdStart = u32(daten, eocd + 16)
        if (cdStart == 0xFFFFFFFFL || anzahl == 0xFFFF) throw ZipFehler("ZIP64 wird nicht unterstützt")
        if (cdStart + cdGroesse > eocd) throw ZipFehler("Beschädigte ZIP-Datei")
        val ergebnis = LinkedHashMap<String, ByteArray>()
        var gesamt = 0L
        var p = cdStart.toInt()
        repeat(anzahl) {
            if (p + 46 > daten.size || u32(daten, p) != 0x02014b50L) throw ZipFehler("Beschädigtes Inhaltsverzeichnis")
            val flags = u16(daten, p + 8)
            val methode = u16(daten, p + 10)
            val crc = u32(daten, p + 16)
            val gepackt = u32(daten, p + 20)
            val entpackt = u32(daten, p + 24)
            val nameLaenge = u16(daten, p + 28)
            val extraLaenge = u16(daten, p + 30)
            val kommentarLaenge = u16(daten, p + 32)
            val lokal = u32(daten, p + 42)
            if (p + 46 + nameLaenge > daten.size) throw ZipFehler("Beschädigtes Inhaltsverzeichnis")
            val nameBytes = daten.copyOfRange(p + 46, p + 46 + nameLaenge)
            val name = nameBytes.decodeToString()
            p += 46 + nameLaenge + extraLaenge + kommentarLaenge

            if (name.endsWith("/")) return@repeat
            if (gepackt == 0xFFFFFFFFL || entpackt == 0xFFFFFFFFL || lokal == 0xFFFFFFFFL) {
                throw ZipFehler("ZIP64 wird nicht unterstützt")
            }
            if (flags and 0x0001 != 0) throw ZipFehler("Verschlüsselte Datei")
            gesamt += entpackt
            if (gesamt > maxGesamt) throw ZipFehler("Datei zu groß")

            val l = lokal.toInt()
            if (l + 30 > daten.size || u32(daten, l) != 0x04034b50L) throw ZipFehler("Beschädigter Eintrag")
            val start = l + 30 + u16(daten, l + 26) + u16(daten, l + 28)
            val ende = start + gepackt
            if (ende > daten.size) throw ZipFehler("Beschädigter Eintrag")
            val inhalt = when (methode) {
                0 -> daten.copyOfRange(start, ende.toInt())
                8 -> Inflate.entpacken(daten, start, ende.toInt(), entpackt.toInt())
                else -> throw ZipFehler("Unbekanntes Packverfahren ($methode)")
            }
            if (inhalt.size.toLong() != entpackt) throw ZipFehler("Falsche Größe: $name")
            if (Crc32.berechnen(inhalt) != crc) throw ZipFehler("Prüfsumme falsch: $name")
            ergebnis[name.removePrefix("/")] = inhalt
        }
        return ergebnis
    }

    /** Schreibt ein Archiv mit den angegebenen Dateien (Name → Inhalt), gepackt mit Deflate. */
    fun schreiben(dateien: List<Pair<String, ByteArray>>): ByteArray {
        val aus = Puffer()
        val verzeichnis = Puffer()
        for ((name, inhalt) in dateien) {
            val nameBytes = name.encodeToByteArray()
            val crc = Crc32.berechnen(inhalt)
            val gepackt = Deflate.packen(inhalt)
            val (methode, daten) = if (gepackt.size < inhalt.size) 8 to gepackt else 0 to inhalt
            val offset = aus.groesse
            // lokaler Kopf
            aus.u32(0x04034b50L); aus.u16(20); aus.u16(0x0800); aus.u16(methode)
            aus.u16(ZEIT); aus.u16(DATUM)
            aus.u32(crc); aus.u32(daten.size.toLong()); aus.u32(inhalt.size.toLong())
            aus.u16(nameBytes.size); aus.u16(0)
            aus.bytes(nameBytes); aus.bytes(daten)
            // Eintrag im Inhaltsverzeichnis
            verzeichnis.u32(0x02014b50L); verzeichnis.u16(20); verzeichnis.u16(20); verzeichnis.u16(0x0800)
            verzeichnis.u16(methode); verzeichnis.u16(ZEIT); verzeichnis.u16(DATUM)
            verzeichnis.u32(crc); verzeichnis.u32(daten.size.toLong()); verzeichnis.u32(inhalt.size.toLong())
            verzeichnis.u16(nameBytes.size); verzeichnis.u16(0); verzeichnis.u16(0)
            verzeichnis.u16(0); verzeichnis.u16(0); verzeichnis.u32(0)
            verzeichnis.u32(offset.toLong())
            verzeichnis.bytes(nameBytes)
        }
        val cdStart = aus.groesse
        aus.bytes(verzeichnis.inhalt())
        aus.u32(0x06054b50L); aus.u16(0); aus.u16(0)
        aus.u16(dateien.size); aus.u16(dateien.size)
        aus.u32(verzeichnis.groesse.toLong()); aus.u32(cdStart.toLong()); aus.u16(0)
        return aus.inhalt()
    }

    /** 1.1.1980 00:00 im DOS-Format (feste Angabe, damit gleiche Daten gleiche Dateien ergeben). */
    private const val ZEIT = 0
    private const val DATUM = (0 shl 9) or (1 shl 5) or 1

    private fun endeFinden(d: ByteArray): Int? {
        val min = maxOf(0, d.size - 22 - 0xFFFF)
        var i = d.size - 22
        while (i >= min) {
            if (d[i] == 0x50.toByte() && d[i + 1] == 0x4b.toByte() && d[i + 2] == 0x05.toByte() && d[i + 3] == 0x06.toByte()) {
                return i
            }
            i--
        }
        return null
    }

    private fun u16(d: ByteArray, i: Int): Int {
        if (i + 2 > d.size) throw ZipFehler("Beschädigte ZIP-Datei")
        return (d[i].toInt() and 0xff) or ((d[i + 1].toInt() and 0xff) shl 8)
    }

    private fun u32(d: ByteArray, i: Int): Long {
        if (i + 4 > d.size) throw ZipFehler("Beschädigte ZIP-Datei")
        return (u16(d, i).toLong()) or (u16(d, i + 2).toLong() shl 16)
    }
}

/** Wachsender Byte-Puffer. */
internal class Puffer(anfang: Int = 4096) {
    private var daten = ByteArray(anfang)
    var groesse = 0
        private set

    private fun platz(n: Int) {
        if (groesse + n <= daten.size) return
        var neu = daten.size * 2
        while (neu < groesse + n) neu *= 2
        daten = daten.copyOf(neu)
    }

    fun byte(b: Int) {
        platz(1)
        daten[groesse++] = b.toByte()
    }

    fun u16(v: Int) {
        byte(v and 0xff)
        byte((v ushr 8) and 0xff)
    }

    fun u32(v: Long) {
        u16((v and 0xffff).toInt())
        u16(((v ushr 16) and 0xffff).toInt())
    }

    fun bytes(b: ByteArray, von: Int = 0, bis: Int = b.size) {
        val n = bis - von
        platz(n)
        b.copyInto(daten, groesse, von, bis)
        groesse += n
    }

    /** Kopiert [laenge] Bytes, die [abstand] Bytes zurück liegen (Überlappung erlaubt). */
    fun zurueckKopieren(abstand: Int, laenge: Int) {
        platz(laenge)
        var q = groesse - abstand
        repeat(laenge) { daten[groesse++] = daten[q++] }
    }

    fun inhalt(): ByteArray = daten.copyOf(groesse)
}

/** CRC-32 (wie in ZIP verwendet). */
object Crc32 {
    private val TABELLE = IntArray(256) { n ->
        var c = n
        repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }
        c
    }

    fun berechnen(d: ByteArray, von: Int = 0, bis: Int = d.size): Long {
        var c = -1
        for (i in von until bis) c = TABELLE[(c xor d[i].toInt()) and 0xff] xor (c ushr 8)
        return (c.inv().toLong()) and 0xFFFFFFFFL
    }
}
