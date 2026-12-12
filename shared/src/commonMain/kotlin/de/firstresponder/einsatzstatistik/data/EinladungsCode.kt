package de.firstresponder.einsatzstatistik.data

import de.firstresponder.einsatzstatistik.sicherheit.Sha256
import de.firstresponder.einsatzstatistik.sicherheit.gleicheBytes
import okio.Buffer
import okio.Deflater
import okio.DeflaterSink
import okio.Inflater
import okio.InflaterSource
import okio.use

/**
 * Einladung als Code in einer Nachricht (WhatsApp, SMS, E-Mail …) – ohne Datei und ohne Server.
 *
 * Einladungen brauchen keinen Server. Deshalb steckt die Liste im Code selbst: Einträge, die genauso in
 * der Vorlage der App stehen, nur als Verweis („Einträge 0 bis 128 der Vorlage“), alles andere als Text –
 * und das Ganze komprimiert. Aufbau:
 *
 *     EA1 + Base32 (Crockford) von: Version (1 Byte) · Vorlagen-Kennung (4) · Inhalt (DEFLATE) · Prüfsumme (4)
 *
 * - Base32 nach Crockford: nur Ziffern und Großbuchstaben ohne I, L, O, U – nichts, was ein Messenger
 *   als Formatierung deutet; beim Lesen sind Groß-/Kleinschreibung, Leerzeichen, Zeilenumbrüche und
 *   Bindestriche egal (O gilt als 0, I und L als 1). So darf man auch die ganze Nachricht einfügen.
 * - Vorlagen-Kennung: SHA-256 der Vorlage (erste 4 Byte), 0 = der Code verweist nicht auf die Vorlage.
 *   Nur wenn beide Apps dieselbe Vorlage haben, lassen sich die Verweise auflösen. Wird die Vorlage
 *   ([Vorgaben]) je geändert, gehen ältere Codes nicht mehr – der Test `vorlagenKennungBleibt` warnt.
 * - Prüfsumme: SHA-256 über alles davor (erste 4 Byte) – erkennt abgeschnittene oder veränderte Codes.
 *
 * Der Code ist nur verpackt, nicht verschlüsselt (wie die Einladungsdatei): wer ihn hat, kann ihn lesen.
 */
object EinladungsCode {
    const val PRAEFIX = "EA1"
    private const val VERSION = 1

    /** Gegen absichtlich aufgeblähte Codes: so viel darf beim Entpacken höchstens herauskommen. */
    private const val HOECHSTENS_ENTPACKT = 1_000_000
    private const val HOECHSTENS_EINTRAEGE = 100_000
    private const val HOECHSTENS_TEXTBYTES = 20_000
    private const val HOECHSTENS_ZEICHEN = 500_000

    /**
     * Grenzen beim Suchen im eingefügten Text, damit auch ein riesiger oder absichtlich gebauter Text die
     * App nicht aufhält: so viele Fundstellen von „EA1“, so lange Codes (echte sind viel kürzer) und so
     * viele Zeichen, die je Aufruf insgesamt dekodiert und geprüft werden.
     */
    private const val HOECHSTENS_FUNDSTELLEN = 5
    private const val HOECHSTENS_CODELAENGE = 100_000
    private const val HOECHSTENS_PRUEFUNG = 1_000_000

    /** Kürzester echter Code (ohne „EA1“): 13 Byte → 21 Zeichen. Kürzeres ist kein Versuch eines Codes. */
    private const val MINDESTLAENGE = 20

    /** Reihenfolge der Listen im Code – nie umstellen, neue Listen nur hinten anhängen. */
    private val LISTEN = listOf(
        ListenTyp.DRK,
        ListenTyp.HLR,
        ListenTyp.KLINIKEN,
        ListenTyp.ORTE,
        ListenTyp.ALARMIERUNG,
        ListenTyp.RTH,
    )

    const val FEHLER_UNVOLLSTAENDIG =
        "Der Einladungscode ist unvollständig oder verändert. Bitte die ganze Nachricht noch einmal kopieren und einfügen."
    const val FEHLER_NEUERE_VERSION =
        "Dieser Einladungscode stammt aus einer neueren App-Version. Bitte die Einsatz-App aktualisieren."
    const val FEHLER_ANDERE_VORLAGE =
        "Dieser Einladungscode passt nicht zu deiner App-Version. Bitte bei euch beiden die neueste Version installieren."

    sealed interface Ergebnis {
        data class Gelesen(val einladung: Einladung) : Ergebnis
        data class Fehler(val text: String) : Ergebnis
        data object KeinCode : Ergebnis
    }

    private val vorlage: AppDaten by lazy { AppDaten.mitVorgaben() }

    /** Kennung der Vorlage, auf die sich Verweise beziehen (nie 0). */
    internal val vorlagenKennung: Int by lazy {
        val s = Schreiber()
        LISTEN.forEach { typ ->
            val l = vorlage.liste(typ)
            s.zahl(l.size)
            l.forEach { s.text(it) }
        }
        s.zahl(vorlage.stichworte.size)
        vorlage.stichworte.forEach { s.stichwort(it) }
        val h = Sha256.hash(s.bytes())
        val k = (h[0].toInt() and 0xff shl 24) or (h[1].toInt() and 0xff shl 16) or
            (h[2].toInt() and 0xff shl 8) or (h[3].toInt() and 0xff)
        if (k == 0) 1 else k
    }

    // ------------------------------------------------------------------ Erstellen

    /** Einladungscode für die eigenen Stammdaten (niemals Einsätze oder Dienste). */
    fun erstellen(von: String, d: AppDaten, mitBesatzung: Boolean): String {
        val inhalt = Schreiber()
        var verweise = false
        inhalt.text(von.trim().take(120))
        LISTEN.forEach { typ ->
            if (inhalt.liste(d.liste(typ), vorlage.liste(typ)) { text(it) }) verweise = true
        }
        val besatzung = if (mitBesatzung) d.besatzung else emptyList()
        inhalt.zahl(besatzung.size)
        besatzung.forEach {
            inhalt.text(it.name)
            inhalt.text(it.qualifikation)
        }
        if (inhalt.liste(d.stichworte, vorlage.stichworte) { stichwort(it) }) verweise = true

        val basis = if (verweise) vorlagenKennung else 0
        val kopf = byteArrayOf(
            VERSION.toByte(),
            (basis ushr 24).toByte(),
            (basis ushr 16).toByte(),
            (basis ushr 8).toByte(),
            basis.toByte(),
        )
        val ohnePruefung = kopf + packen(inhalt.bytes())
        val pruefung = Sha256.hash(ohnePruefung).copyOf(4)
        return PRAEFIX + Base32.kodieren(ohnePruefung + pruefung)
    }

    // ------------------------------------------------------------------ Lesen

    /**
     * Sucht im Text (Code allein oder ganze Nachricht) einen Einladungscode und liest ihn.
     * [Ergebnis.Fehler] nur, wenn wirklich ein Code-Versuch dasteht – sonst [Ergebnis.KeinCode].
     */
    fun lesen(text: String): Ergebnis {
        var fehler: Ergebnis.Fehler? = null
        var rest = HOECHSTENS_PRUEFUNG
        for (stuecke in fundstellen(text)) {
            // Kandidaten: das erste Stück, die ersten zwei zusammen usw. – Messenger oder E-Mail-Programme
            // brechen lange Codes manchmal um, und von Hand tippt man in Gruppen.
            var bester: Ergebnis.Fehler? = null
            val kandidat = StringBuilder()
            for (stueck in stuecke) {
                kandidat.append(stueck)
                rest -= kandidat.length
                if (kandidat.length > HOECHSTENS_CODELAENGE || rest < 0) break
                when (val r = dekodieren(kandidat.toString())) {
                    is Ergebnis.Gelesen -> return r
                    is Ergebnis.Fehler -> if (bester == null || r.text != FEHLER_UNVOLLSTAENDIG) bester = r
                    Ergebnis.KeinCode -> Unit
                }
            }
            // Jede Fundstelle ist ein Code-Versuch – auch wenn sie zu lang war, um sie zu prüfen.
            val hier = bester ?: Ergebnis.Fehler(FEHLER_UNVOLLSTAENDIG)
            if (fehler == null || fehler.text == FEHLER_UNVOLLSTAENDIG) fehler = hier
            if (rest < 0) break
        }
        return fehler ?: Ergebnis.KeinCode
    }

    /** Steht im Text etwas, das wie ein Einladungscode aussieht (auch ein kaputter)? */
    fun siehtAusWieCode(text: String): Boolean = fundstellen(text).isNotEmpty()

    /**
     * Jede Fundstelle von „EA1“ (am Wortanfang) mit den Stücken danach – getrennt durch Leerzeichen,
     * Zeilenumbrüche oder Striche, nur solange sie aus gültigen Zeichen bestehen (z. B. „ABCD EFGH …“
     * abgetippt in Gruppen). Nur Fundstellen mit mindestens [MINDESTLAENGE] gültigen Zeichen.
     */
    private fun fundstellen(text: String): List<List<String>> {
        val t = if (text.length > HOECHSTENS_ZEICHEN) text.substring(0, HOECHSTENS_ZEICHEN) else text
        val ergebnis = mutableListOf<List<String>>()
        var ab = 0
        while (ergebnis.size < HOECHSTENS_FUNDSTELLEN) {
            val p = t.indexOf(PRAEFIX, ab, ignoreCase = true)
            if (p < 0) break
            ab = p + PRAEFIX.length
            if (p > 0 && t[p - 1].isLetterOrDigit()) continue
            val stuecke = mutableListOf<String>()
            var laenge = 0
            val sb = StringBuilder()
            // Schließt das aktuelle Stück ab; false, wenn es ungültige Zeichen hat (dann endet der Code davor).
            fun abschliessen(): Boolean {
                if (sb.isEmpty()) return true
                val stueck = sb.toString()
                sb.clear()
                if (!stueck.all { Base32.wert(it) >= 0 }) return false
                stuecke += stueck
                laenge += stueck.length
                return true
            }
            var j = ab
            while (j < t.length && stuecke.size < 100 && laenge + sb.length <= HOECHSTENS_CODELAENGE) {
                val c = t[j++]
                when {
                    c in '0'..'9' || c in 'A'..'Z' || c in 'a'..'z' -> sb.append(c)
                    c in UNSICHTBAR -> Unit
                    c.isWhitespace() || c in STRICHE -> if (!abschliessen()) break
                    else -> break
                }
            }
            abschliessen()
            if (laenge >= MINDESTLAENGE) ergebnis += stuecke
        }
        return ergebnis
    }

    private val UNSICHTBAR = setOf('­', '​', '‌', '‍', '⁠', '﻿')
    private val STRICHE = setOf('-', '‐', '‑', '‒', '–', '—', '−', '_', '.', '·')

    private fun dekodieren(kandidat: String): Ergebnis {
        val bytes = Base32.dekodieren(kandidat) ?: return Ergebnis.Fehler(FEHLER_UNVOLLSTAENDIG)
        if (bytes.size < 1 + 4 + 4 + 1) return Ergebnis.Fehler(FEHLER_UNVOLLSTAENDIG)
        val ohnePruefung = bytes.copyOf(bytes.size - 4)
        val pruefung = bytes.copyOfRange(bytes.size - 4, bytes.size)
        if (!gleicheBytes(Sha256.hash(ohnePruefung).copyOf(4), pruefung)) return Ergebnis.Fehler(FEHLER_UNVOLLSTAENDIG)
        val version = ohnePruefung[0].toInt() and 0xff
        if (version != VERSION) {
            return Ergebnis.Fehler(if (version > VERSION) FEHLER_NEUERE_VERSION else FEHLER_UNVOLLSTAENDIG)
        }
        val basis = (ohnePruefung[1].toInt() and 0xff shl 24) or (ohnePruefung[2].toInt() and 0xff shl 16) or
            (ohnePruefung[3].toInt() and 0xff shl 8) or (ohnePruefung[4].toInt() and 0xff)
        val grundlage = when (basis) {
            0 -> AppDaten()
            vorlagenKennung -> vorlage
            else -> return Ergebnis.Fehler(FEHLER_ANDERE_VORLAGE)
        }
        return try {
            val l = Leser(entpacken(ohnePruefung.copyOfRange(5, ohnePruefung.size)))
            val von = l.text()
            val listen = LISTEN.associateWith { typ -> l.liste(grundlage.liste(typ)) { text() } }
            val anzahl = l.zahl()
            require(anzahl <= HOECHSTENS_EINTRAEGE)
            val besatzung = List(anzahl) { Person(l.text(), l.text()) }
            val stichworte = l.liste(grundlage.stichworte) { Stichwort(text(), text(), text(), text()) }
            require(l.fertig)
            val daten = AppDaten(
                listen = ListenTyp.entries.associateWith { typ -> listen[typ].orEmpty().filter { it.isNotBlank() } },
                besatzung = besatzung.filter { it.name.isNotBlank() },
                stichworte = stichworte.filter { it.stichwort.isNotBlank() },
            )
            Ergebnis.Gelesen(Einladung(von, 0L, daten))
        } catch (_: Exception) {
            Ergebnis.Fehler(FEHLER_UNVOLLSTAENDIG)
        }
    }

    // ------------------------------------------------------------------ Listen als Verweise + Texte

    /**
     * Schreibt [werte] als Abschnitte: Läufe aufeinanderfolgender Einträge der [vorlage] (Start, Länge)
     * und Blöcke eigener Einträge. Ergibt die Liste genau so wieder (Reihenfolge, Doppelte).
     * Liefert true, wenn auf die Vorlage verwiesen wurde.
     */
    private fun <T> Schreiber.liste(werte: List<T>, vorlage: List<T>, eintrag: Schreiber.(T) -> Unit): Boolean {
        val stelle = HashMap<T, Int>()
        vorlage.forEachIndexed { i, v -> if (v !in stelle) stelle[v] = i }
        val abschnitte = mutableListOf<Pair<Int, List<T>>>() // Start in der Vorlage (oder -1) und Einträge
        var i = 0
        while (i < werte.size) {
            val start = stelle[werte[i]]
            if (start != null) {
                var n = 1
                while (i + n < werte.size && start + n < vorlage.size && vorlage[start + n] == werte[i + n]) n++
                abschnitte += start to werte.subList(i, i + n)
                i += n
            } else {
                val von = i
                while (i < werte.size && stelle[werte[i]] == null) i++
                abschnitte += -1 to werte.subList(von, i)
            }
        }
        zahl(abschnitte.size)
        abschnitte.forEach { (start, eintraege) ->
            if (start >= 0) {
                zahl((eintraege.size shl 1) or 1)
                zahl(start)
            } else {
                zahl(eintraege.size shl 1)
                eintraege.forEach { eintrag(it) }
            }
        }
        return abschnitte.any { it.first >= 0 }
    }

    private fun <T> Leser.liste(vorlage: List<T>, eintrag: Leser.() -> T): List<T> {
        val abschnitte = zahl()
        require(abschnitte <= HOECHSTENS_EINTRAEGE)
        val aus = ArrayList<T>()
        repeat(abschnitte) {
            val kopf = zahl()
            val n = kopf ushr 1
            require(aus.size + n <= HOECHSTENS_EINTRAEGE)
            if (kopf and 1 == 1) {
                val start = zahl()
                require(start <= vorlage.size && n <= vorlage.size - start)
                aus.addAll(vorlage.subList(start, start + n))
            } else {
                repeat(n) { aus += eintrag() }
            }
        }
        return aus
    }

    private fun Schreiber.stichwort(s: Stichwort) {
        text(s.stichwort)
        text(s.gruppe)
        text(s.herkunft)
        text(s.hinweis)
    }

    // ------------------------------------------------------------------ Packen

    private fun packen(daten: ByteArray): ByteArray {
        val ziel = Buffer()
        DeflaterSink(ziel, Deflater(9, true)).use { senke ->
            val quelle = Buffer().write(daten)
            senke.write(quelle, quelle.size)
        }
        return ziel.readByteArray()
    }

    private fun entpacken(daten: ByteArray): ByteArray {
        val aus = Buffer()
        InflaterSource(Buffer().write(daten), Inflater(true)).use { quelle ->
            while (quelle.read(aus, 8192) != -1L) {
                require(aus.size <= HOECHSTENS_ENTPACKT) { "Zu groß" }
            }
        }
        return aus.readByteArray()
    }

    // ------------------------------------------------------------------ Bytes schreiben und lesen

    /** Zahlen als Varint (7 Bit je Byte), Texte als UTF-8 mit Länge davor. */
    private class Schreiber {
        private val puffer = Buffer()

        fun zahl(n: Int) {
            require(n >= 0)
            var v = n
            while (v >= 0x80) {
                puffer.writeByte((v and 0x7f) or 0x80)
                v = v ushr 7
            }
            puffer.writeByte(v)
        }

        fun text(t: String) {
            val b = t.encodeToByteArray()
            zahl(b.size)
            puffer.write(b)
        }

        fun bytes(): ByteArray = puffer.readByteArray()
    }

    private class Leser(private val b: ByteArray) {
        private var pos = 0
        val fertig: Boolean get() = pos == b.size

        fun zahl(): Int {
            var ergebnis = 0
            var schiebe = 0
            while (true) {
                require(pos < b.size && schiebe <= 28)
                val x = b[pos++].toInt() and 0xff
                require(schiebe < 28 || x <= 7)
                ergebnis = ergebnis or ((x and 0x7f) shl schiebe)
                if (x < 0x80) return ergebnis
                schiebe += 7
            }
        }

        fun text(): String {
            val n = zahl()
            require(n <= HOECHSTENS_TEXTBYTES && n <= b.size - pos)
            val t = b.decodeToString(pos, pos + n)
            pos += n
            return t
        }
    }
}

/**
 * Base32 nach Douglas Crockford: 0–9 und A–Z ohne I, L, O, U. Beim Lesen sind Kleinbuchstaben erlaubt,
 * O zählt als 0, I und L als 1. Ohne Auffüllzeichen.
 */
internal object Base32 {
    private const val ZEICHEN = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

    fun kodieren(b: ByteArray): String {
        val sb = StringBuilder((b.size * 8 + 4) / 5)
        var puffer = 0
        var bits = 0
        for (x in b) {
            puffer = (puffer shl 8) or (x.toInt() and 0xff)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                sb.append(ZEICHEN[(puffer ushr bits) and 31])
            }
            puffer = puffer and ((1 shl bits) - 1)
        }
        if (bits > 0) sb.append(ZEICHEN[(puffer shl (5 - bits)) and 31])
        return sb.toString()
    }

    /** Wert eines Zeichens (0–31) oder -1. */
    fun wert(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        'O', 'o' -> 0
        'I', 'i', 'L', 'l' -> 1
        in 'a'..'z' -> ZEICHEN.indexOf(c.uppercaseChar())
        in 'A'..'Z' -> ZEICHEN.indexOf(c)
        else -> -1
    }

    /** null, wenn ein ungültiges Zeichen (z. B. U) dabei ist. */
    fun dekodieren(s: String): ByteArray? {
        val aus = ByteArray(s.length * 5 / 8)
        var puffer = 0
        var bits = 0
        var n = 0
        for (c in s) {
            val v = wert(c)
            if (v < 0) return null
            puffer = (puffer shl 5) or v
            bits += 5
            if (bits >= 8) {
                bits -= 8
                aus[n++] = (puffer ushr bits).toByte()
                puffer = puffer and ((1 shl bits) - 1)
            }
        }
        return aus
    }
}
