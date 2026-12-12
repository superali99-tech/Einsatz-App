package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Base32
import de.firstresponder.einsatzstatistik.data.EinladungsCode
import de.firstresponder.einsatzstatistik.data.EinladungsCode.Ergebnis
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.MessageDigest
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.random.Random

/** Einladungscode: Format, Rundreise, Erkennen in Nachrichten, kaputte Codes. Nur erfundene Daten. */
class EinladungsCodeTest {

    private val vorlage = AppDaten.mitVorgaben()

    private val besatzung = listOf(
        Person("Anna Beispiel", "NotSan"),
        Person("Ben Muster", "RS"),
        Person("Carla Fremd", ""),
    )

    /** Typisch: Vorlage plus eigene Fahrzeuge, Orte, Krankenhäuser und Besatzung. */
    private val typisch = vorlage.copy(
        listen = vorlage.listen +
            (ListenTyp.DRK to vorlage.liste(ListenTyp.DRK) + listOf("RTW 1", "KTW 2", "NEF 3")) +
            (ListenTyp.ORTE to vorlage.liste(ListenTyp.ORTE) + listOf("Musterstadt", "Beispielhausen", "Neudorf", "Altdorf")) +
            (ListenTyp.KLINIKEN to vorlage.liste(ListenTyp.KLINIKEN) + listOf("Klinikum Musterstadt", "Kreiskrankenhaus Neudorf")),
        besatzung = besatzung,
    )

    private fun gelesen(text: String): AppDaten {
        val r = EinladungsCode.lesen(text)
        if (r !is Ergebnis.Gelesen) fail("Nicht gelesen: $r")
        return (r as Ergebnis.Gelesen).einladung.daten
    }

    private fun fehler(text: String): String {
        val r = EinladungsCode.lesen(text)
        if (r !is Ergebnis.Fehler) fail("Kein Fehler: $r")
        return (r as Ergebnis.Fehler).text
    }

    private fun assertGleicheStammdaten(erwartet: AppDaten, ist: AppDaten) {
        ListenTyp.entries.forEach { assertEquals(it.name, erwartet.liste(it), ist.liste(it)) }
        assertEquals(erwartet.besatzung, ist.besatzung)
        assertEquals(erwartet.stichworte, ist.stichworte)
    }

    // ------------------------------------------------------------------ Base32

    @Test
    fun base32NachCrockford() {
        assertEquals("", Base32.kodieren(ByteArray(0)))
        assertEquals("CR", Base32.kodieren("f".encodeToByteArray()))
        assertEquals("ZW", Base32.kodieren(byteArrayOf(-1)))
        assertEquals("00", Base32.kodieren(byteArrayOf(0)))
        assertEquals("91GPRV3F41BPAV3M", Base32.kodieren("Hallo Welt".encodeToByteArray()))
        assertEquals("000G40R40M30E209185GR38E1W", Base32.kodieren(ByteArray(16) { it.toByte() }))
        // Nachsichtig beim Lesen: klein geschrieben, O statt 0, I und L statt 1
        assertEquals("Hallo Welt", Base32.dekodieren("91gprv3f41bpav3m")!!.decodeToString())
        assertArrayEquals(ByteArray(16) { it.toByte() }, Base32.dekodieren("OOOG4OR4OM3OE2O9i85GR38EIW"))
        assertArrayEquals(Base32.dekodieren("01"), Base32.dekodieren("Ol"))
        assertNull(Base32.dekodieren("CU"))
        assertNull(Base32.dekodieren("C!"))
        val zufall = Random(7)
        repeat(200) {
            val b = ByteArray(zufall.nextInt(0, 80)).also { zufall.nextBytes(it) }
            val s = Base32.kodieren(b)
            assertTrue(s.none { it in "ILOU" })
            assertArrayEquals(b, Base32.dekodieren(s))
        }
    }

    // ------------------------------------------------------------------ Rundreise

    @Test
    fun vorlageAlleinErgibtKurzenCode() {
        val code = EinladungsCode.erstellen("Max Mustermann", vorlage, mitBesatzung = true)
        assertTrue(code.startsWith("EA1"))
        assertTrue("Zu lang: ${code.length}", code.length < 90)
        val r = EinladungsCode.lesen(code) as Ergebnis.Gelesen
        assertEquals("Max Mustermann", r.einladung.von)
        assertGleicheStammdaten(vorlage, r.einladung.daten)
        assertTrue(r.einladung.daten.einsaetze.isEmpty())
    }

    @Test
    fun typischeListeKommtGenauSoAn() {
        val code = EinladungsCode.erstellen("Max Mustermann", typisch, mitBesatzung = true)
        assertTrue("Zu lang: ${code.length}", code.length < 400)
        assertGleicheStammdaten(typisch, gelesen(code))
        println("Einladungscode typisch: ${code.length} Zeichen, nur Vorlage: " +
            "${EinladungsCode.erstellen("Max Mustermann", vorlage, false).length} Zeichen")
    }

    @Test
    fun ohneBesatzung() {
        val d = gelesen(EinladungsCode.erstellen("Max", typisch, mitBesatzung = false))
        assertTrue(d.besatzung.isEmpty())
        assertEquals(typisch.liste(ListenTyp.ORTE), d.liste(ListenTyp.ORTE))
    }

    @Test
    fun umsortiertGeloeschtGeaendertUndSonderzeichen() {
        val geaendertesStichwort = vorlage.stichworte[3].copy(hinweis = "Eigener Hinweis – mit „Anführungszeichen“")
        val d = vorlage.copy(
            listen = vorlage.listen +
                (ListenTyp.HLR to vorlage.liste(ListenTyp.HLR).sorted().reversed()) +
                (ListenTyp.RTH to vorlage.liste(ListenTyp.RTH).filterIndexed { i, _ -> i % 3 != 0 }) +
                (ListenTyp.DRK to listOf("RTW 1", "RTW 1", "Großraum-RTW ⚕", "Ärztlicher Leiter", "ÖEL", "Straße 🚑")) +
                (ListenTyp.ALARMIERUNG to emptyList()),
            stichworte = listOf(Stichwort("Eigenes Stichwort", "Gruppe", "", "")) +
                vorlage.stichworte.take(3) + geaendertesStichwort + vorlage.stichworte.drop(4).shuffled(Random(3)),
            besatzung = listOf(Person("Zoë Ñandú-Øster", "Ärztin")),
        )
        assertGleicheStammdaten(d, gelesen(EinladungsCode.erstellen("Jürgen Groß", d, mitBesatzung = true)))
    }

    @Test
    fun leereListeOhneVerweisAufDieVorlage() {
        val code = EinladungsCode.erstellen("", AppDaten(), mitBesatzung = true)
        val bytes = Base32.dekodieren(code.removePrefix("EA1"))!!
        assertEquals(1, bytes[0].toInt())
        assertEquals(listOf(0, 0, 0, 0), bytes.slice(1..4).map { it.toInt() })
        val r = EinladungsCode.lesen(code) as Ergebnis.Gelesen
        assertEquals("", r.einladung.von)
        assertGleicheStammdaten(AppDaten(), r.einladung.daten)
    }

    @Test
    fun ganzEigeneListeOhneVorlage() {
        val eigene = AppDaten(
            listen = ListenTyp.entries.associateWith { typ -> (1..25).map { "${typ.einzahl} $it" } },
            besatzung = (1..20).map { Person("Person $it", if (it % 2 == 0) "RS" else "NotSan") },
            stichworte = (1..140).map { Stichwort("Stichwort Nummer $it", "Gruppe ${it % 7}", "Eigene", "") },
        )
        val code = EinladungsCode.erstellen("Max", eigene, mitBesatzung = true)
        assertEquals(0, Base32.dekodieren(code.removePrefix("EA1"))!!.slice(1..4).sumOf { it.toInt() and 0xff })
        assertGleicheStammdaten(eigene, gelesen(code))
        assertTrue("Zu lang: ${code.length}", code.length < 3000)
    }

    @Test
    fun standardDeflateDasJavaLesenKann() {
        // Gleiches Format wie zlib auf dem iPhone: rohes DEFLATE zwischen Kopf (5 Byte) und Prüfsumme (4 Byte)
        val code = EinladungsCode.erstellen("Max", typisch, mitBesatzung = true)
        val bytes = Base32.dekodieren(code.removePrefix("EA1"))!!
        val inflater = Inflater(true)
        inflater.setInput(bytes, 5, bytes.size - 9)
        val aus = ByteArray(100_000)
        val n = inflater.inflate(aus)
        assertTrue(inflater.finished())
        inflater.end()
        assertTrue(aus.copyOf(n).decodeToString().contains("Musterstadt"))
    }

    // ------------------------------------------------------------------ Erkennen in Nachrichten

    @Test
    fun erkenntCodeInDerGanzenNachricht() {
        val code = EinladungsCode.erstellen("Max Mustermann", typisch, mitBesatzung = true)
        val nachricht = "Einladung von Max zur Einsatz-App.\n1. App installieren\n2. Registrieren\n\n" +
            "Einladungscode:\n$code"
        assertGleicheStammdaten(typisch, gelesen(nachricht))
        // Mit Gruß dahinter, umgebrochen, klein, mit Leerzeichen, Bindestrichen und unsichtbaren Zeichen
        assertGleicheStammdaten(typisch, gelesen("$nachricht\nViele Grüße"))
        assertGleicheStammdaten(typisch, gelesen("Code: " + code.chunked(40).joinToString("\n") + "\nDanke dir!"))
        assertGleicheStammdaten(typisch, gelesen(code.lowercase()))
        assertGleicheStammdaten(typisch, gelesen(code.chunked(4).joinToString(" ")))
        assertGleicheStammdaten(typisch, gelesen(code.chunked(5).joinToString("-")))
        assertGleicheStammdaten(typisch, gelesen(code.chunked(7).joinToString("​")))
        assertGleicheStammdaten(typisch, gelesen("»$code«"))
        // Abgetippt mit O statt 0 und l statt 1 (außer im Präfix)
        val abgetippt = "EA1" + code.removePrefix("EA1").replace('0', 'O').replace('1', 'l')
        assertGleicheStammdaten(typisch, gelesen(abgetippt))
    }

    @Test
    fun keinCodeInGewoehnlichemText() {
        listOf(
            "",
            "Hallo, wie geht's?",
            "Einsatzabschnitt EA1 Wohnungsbrand, Musterstadt, Hauptstraße 1",
            "EA1 RTW 1 an Leitstelle",
            "TEA1ABCDEFGHJKMNPQRSTVWXYZ0123",
            "EA1",
            "EA1ABC",
        ).forEach { text ->
            assertEquals(text, Ergebnis.KeinCode, EinladungsCode.lesen(text))
            assertFalse(text, EinladungsCode.siehtAusWieCode(text))
        }
    }

    // ------------------------------------------------------------------ Kaputte Codes

    @Test
    fun abgeschnittenOderVeraendert() {
        val code = EinladungsCode.erstellen("Max Mustermann", typisch, mitBesatzung = true)
        assertTrue(EinladungsCode.siehtAusWieCode(code.dropLast(5)))
        assertEquals(EinladungsCode.FEHLER_UNVOLLSTAENDIG, fehler(code.dropLast(5)))
        assertEquals(EinladungsCode.FEHLER_UNVOLLSTAENDIG, fehler(code.substring(0, code.length / 2)))
        // Jede einzelne Änderung fällt auf – nie ein falsches Ergebnis. (Das letzte Zeichen trägt
        // Füllbits; ändern sich nur die, bleiben die Daten gleich – daher ohne die letzte Stelle.)
        val zeichen = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        for (i in 3 until code.length - 1) {
            val alt = code[i]
            val neu = zeichen[(zeichen.indexOf(alt) + 1 + i % 30) % 32]
            val r = EinladungsCode.lesen(code.substring(0, i) + neu + code.substring(i + 1))
            assertTrue("Stelle $i: $r", r is Ergebnis.Fehler)
        }
        // Ein U gibt es in Crockford-Base32 nicht: kein Code
        assertTrue(EinladungsCode.lesen(code.substring(0, 30) + "U" + code.substring(30)) !is Ergebnis.Gelesen)
    }

    @Test
    fun andereVersionOderAndereVorlage() {
        val code = EinladungsCode.erstellen("Max", typisch, mitBesatzung = true)
        val bytes = Base32.dekodieren(code.removePrefix("EA1"))!!
        fun mitKopf(aendern: (ByteArray) -> Unit): String {
            val b = bytes.copyOf(bytes.size - 4)
            aendern(b)
            val pruefung = MessageDigest.getInstance("SHA-256").digest(b).copyOf(4)
            return "EA1" + Base32.kodieren(b + pruefung)
        }
        assertEquals(EinladungsCode.FEHLER_NEUERE_VERSION, fehler(mitKopf { it[0] = 2 }))
        assertEquals(EinladungsCode.FEHLER_ANDERE_VORLAGE, fehler(mitKopf { it[1] = (it[1] + 1).toByte() }))
        // Unverändert neu verpackt: geht
        assertGleicheStammdaten(typisch, gelesen(mitKopf { }))
    }

    @Test
    fun aufgeblaehterCodeWirdAbgelehnt() {
        // 50 MB Nullen, gepackt nur ein paar KB: darf nicht entpackt werden
        val deflater = Deflater(9, true)
        val nullen = ByteArray(1_000_000)
        val gepackt = java.io.ByteArrayOutputStream()
        val puffer = ByteArray(65_536)
        repeat(50) {
            deflater.setInput(nullen)
            while (!deflater.needsInput()) gepackt.write(puffer, 0, deflater.deflate(puffer))
        }
        deflater.finish()
        while (!deflater.finished()) gepackt.write(puffer, 0, deflater.deflate(puffer))
        deflater.end()
        val b = byteArrayOf(1, 0, 0, 0, 0) + gepackt.toByteArray()
        val code = "EA1" + Base32.kodieren(b + MessageDigest.getInstance("SHA-256").digest(b).copyOf(4))
        val start = System.nanoTime()
        assertEquals(EinladungsCode.FEHLER_UNVOLLSTAENDIG, fehler(code))
        assertTrue((System.nanoTime() - start) / 1_000_000 < 3000)
    }

    @Test
    fun riesigeTexteBleibenSchnell() {
        // Viele „EA1“ mit langen, gültig aussehenden Stücken (absichtlich oder aus Versehen eingefügt):
        // darf die App nicht einfrieren und nicht den Speicher füllen.
        val stueck = "ABCDEFGH".repeat(20)
        val viele = (1..40).joinToString(" ") { "EA1 " + (1..100).joinToString(" ") { stueck } }
        val einRiese = "EA1" + "K".repeat(400_000)
        val echt = EinladungsCode.erstellen("Max Mustermann", AppDaten.mitVorgaben(), mitBesatzung = false)
        for (text in listOf(viele, einRiese, "$viele $echt")) {
            val start = System.nanoTime()
            val r = EinladungsCode.lesen(text)
            val ms = (System.nanoTime() - start) / 1_000_000
            println("riesig: ${text.length} Zeichen → ${r::class.simpleName} in $ms ms")
            assertTrue("$ms ms", ms < 1500)
            assertTrue(r is Ergebnis.Fehler)
        }
        // Der echte Code direkt am Anfang wird trotz des Rests gefunden.
        assertTrue(EinladungsCode.lesen("$echt $viele") is Ergebnis.Gelesen)
    }

    @Test
    fun zufallsDatenWerfenNie() {
        val zufall = Random(11)
        val zeichen = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        repeat(300) {
            val text = "EA1" + (1..zufall.nextInt(20, 200)).map { zeichen[zufall.nextInt(32)] }.joinToString("")
            val r = EinladungsCode.lesen(text)
            assertTrue(r is Ergebnis.Fehler)
        }
    }

    // ------------------------------------------------------------------ Vorlage

    /**
     * Verweise im Code beziehen sich auf die Vorlage der App. Schlägt dieser Test fehl, wurde die Vorlage
     * geändert – dann lassen sich Einladungscodes älterer Versionen nicht mehr lesen (und umgekehrt).
     * Vorher überlegen, ob die alte Vorlage für Codes erhalten bleiben muss.
     */
    @Test
    fun vorlagenKennungBleibt() {
        assertEquals(VORLAGEN_KENNUNG, EinladungsCode.vorlagenKennung)
    }

    private companion object {
        const val VORLAGEN_KENNUNG = 1_005_662_784
    }
}
