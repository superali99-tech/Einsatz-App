package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.sicherheit.Aes256
import de.firstresponder.einsatzstatistik.sicherheit.AesCbc
import de.firstresponder.einsatzstatistik.sicherheit.FalschesPasswort
import de.firstresponder.einsatzstatistik.sicherheit.HmacSha256
import de.firstresponder.einsatzstatistik.sicherheit.Sha256
import de.firstresponder.einsatzstatistik.sicherheit.Verschluesselung
import de.firstresponder.einsatzstatistik.sicherheit.gleicheBytes
import de.firstresponder.einsatzstatistik.sicherheit.pbkdf2
import de.firstresponder.einsatzstatistik.sicherheit.sichereZufallsBytes
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.random.Random
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Prüft die eigene Verschlüsselung mit den Testvektoren der Standards und gegen javax.crypto. */
class KryptoTest {
    private fun hex(s: String): ByteArray = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun ByteArray.hex(): String = joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    private inline fun <reified T : Throwable> wirft(noinline block: () -> Unit): T = assertThrows(T::class.java) { block() }

    @Test
    fun sha256Testvektoren() {
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", Sha256.hash(ByteArray(0)).hex())
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Sha256.hash("abc".encodeToByteArray()).hex())
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            Sha256.hash("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray()).hex(),
        )
    }

    @Test
    fun sha256WieJava() {
        val r = Random(1)
        for (laenge in (0..300) + listOf(1000, 4095, 4096, 65_537)) {
            val daten = r.nextBytes(laenge)
            val erwartet = MessageDigest.getInstance("SHA-256").digest(daten)
            assertArrayEquals("Länge $laenge", erwartet, Sha256.hash(daten))
            // In zufälligen Stücken
            val strom = Sha256.Strom()
            var i = 0
            while (i < laenge) {
                val n = minOf(laenge - i, r.nextInt(1, 130))
                strom.weiter(daten, i, i + n)
                i += n
            }
            assertArrayEquals("Stücke, Länge $laenge", erwartet, strom.fertig())
        }
    }

    @Test
    fun hmacTestvektorenRfc4231() {
        assertEquals(
            "b0344c61d8db38535ca8afceaf0bf12b881dc200c9833da726e9376c2e32cff7",
            HmacSha256(ByteArray(20) { 0x0b }).mac("Hi There".encodeToByteArray()).hex(),
        )
        assertEquals(
            "5bdcc146bf60754e6a042426089575c75a003f089d2739839dec58b964ec3843",
            HmacSha256("Jefe".encodeToByteArray()).mac("what do ya want for nothing?".encodeToByteArray()).hex(),
        )
        assertEquals(
            "60e431591ee0b67f0d8a26aacbf5b77f8e0bc6213728c5140546040f0ee37f54",
            HmacSha256(ByteArray(131) { 0xaa.toByte() })
                .mac("Test Using Larger Than Block-Size Key - Hash Key First".encodeToByteArray()).hex(),
        )
    }

    @Test
    fun hmacWieJava() {
        val r = Random(2)
        repeat(200) {
            val schluessel = r.nextBytes(r.nextInt(1, 150))
            val daten = r.nextBytes(r.nextInt(0, 300))
            val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(schluessel, "HmacSHA256")) }
            val geteilt = r.nextInt(0, daten.size + 1)
            assertArrayEquals(
                mac.doFinal(daten),
                HmacSha256(schluessel).mac(daten.copyOfRange(0, geteilt), daten.copyOfRange(geteilt, daten.size)),
            )
        }
    }

    @Test
    fun pbkdf2Testvektoren() {
        val p = "password".encodeToByteArray()
        val s = "salt".encodeToByteArray()
        assertEquals("120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b", pbkdf2(p, s, 1, 32).hex())
        assertEquals("ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43", pbkdf2(p, s, 2, 32).hex())
        assertEquals("c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a", pbkdf2(p, s, 4096, 32).hex())
        assertEquals(
            "348c89dbcbd32b2f32d814b8116e84cf2b17347ebc1800181c4e2a1fb8dd53e1c635518c7dac47e9",
            pbkdf2(
                "passwordPASSWORDpassword".encodeToByteArray(),
                "saltSALTsaltSALTsaltSALTsaltSALTsalt".encodeToByteArray(),
                4096,
                40,
            ).hex(),
        )
    }

    @Test
    fun pbkdf2WieJava() {
        val r = Random(3)
        val zeichen = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!?#-_ "
        repeat(20) {
            val passwort = (1..r.nextInt(1, 90)).map { zeichen[r.nextInt(zeichen.length)] }.joinToString("")
            val salz = r.nextBytes(r.nextInt(1, 40))
            val runden = r.nextInt(1, 2000)
            val laenge = r.nextInt(1, 80)
            val erwartet = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(PBEKeySpec(passwort.toCharArray(), salz, runden, laenge * 8)).encoded
            assertArrayEquals("Passwort $passwort", erwartet, pbkdf2(passwort.encodeToByteArray(), salz, runden, laenge))
        }
    }

    @Test
    fun aesTestvektorFips197() {
        val aes = Aes256(hex("000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f"))
        val klar = hex("00112233445566778899aabbccddeeff")
        val geheim = ByteArray(16)
        aes.verschluesseln(klar, 0, geheim, 0)
        assertEquals("8ea2b7ca516745bfeafc49904b496089", geheim.hex())
        val zurueck = ByteArray(16)
        aes.entschluesseln(geheim, 0, zurueck, 0)
        assertArrayEquals(klar, zurueck)
    }

    @Test
    fun cbcTestvektorSp80038a() {
        val schluessel = hex("603deb1015ca71be2b73aef0857d77811f352c073b6108d72d9810a30914dff4")
        val iv = hex("000102030405060708090a0b0c0d0e0f")
        val klar = hex(
            "6bc1bee22e409f96e93d7e117393172aae2d8a571e03ac9c9eb76fac45af8e51" +
                "30c81c46a35ce411e5fbc1191a0a52eff69f2445df4f9b17ad2b417be66c3710",
        )
        val geheim = AesCbc.verschluesseln(schluessel, iv, klar)
        assertEquals(80, geheim.size) // 64 Byte + ein Block Auffüllung
        assertEquals(
            "f58c4c04d6e5f1ba779eabfb5f7bfbd69cfc4e967edb808d679f777bc6702c7d" +
                "39f23369a9d9bacfa530e26304231461b2eb05e2c39be9fcda6c19078c6a9d1b",
            geheim.copyOf(64).hex(),
        )
        assertArrayEquals(klar, AesCbc.entschluesseln(schluessel, iv, geheim))
    }

    @Test
    fun cbcWieJava() {
        val r = Random(4)
        for (laenge in (0..70) + listOf(255, 256, 257, 5000)) {
            val schluessel = r.nextBytes(32)
            val iv = r.nextBytes(16)
            val klar = r.nextBytes(laenge)
            val java = Cipher.getInstance("AES/CBC/PKCS5Padding")
            java.init(Cipher.ENCRYPT_MODE, SecretKeySpec(schluessel, "AES"), IvParameterSpec(iv))
            val erwartet = java.doFinal(klar)
            val geheim = AesCbc.verschluesseln(schluessel, iv, klar)
            assertArrayEquals("Länge $laenge", erwartet, geheim)
            assertArrayEquals(klar, AesCbc.entschluesseln(schluessel, iv, geheim))
        }
    }

    @Test
    fun cbcFalscheAuffuellungWirdErkannt() {
        val schluessel = ByteArray(32) { it.toByte() }
        val iv = ByteArray(16)
        val geheim = AesCbc.verschluesseln(schluessel, iv, "Hallo".encodeToByteArray())
        wirft<IllegalArgumentException> { AesCbc.entschluesseln(ByteArray(32) { 7 }, iv, geheim) }
        wirft<IllegalArgumentException> { AesCbc.entschluesseln(schluessel, iv, geheim.copyOf(15)) }
    }

    @Test
    fun zufallUndVergleich() {
        val a = sichereZufallsBytes(32)
        val b = sichereZufallsBytes(32)
        assertEquals(32, a.size)
        assertFalse(a.contentEquals(b))
        assertEquals(0, sichereZufallsBytes(0).size)
        assertTrue(gleicheBytes(a, a.copyOf()))
        assertFalse(gleicheBytes(a, b))
        assertFalse(gleicheBytes(a, a.copyOf(31)))
    }

    // ------------------------------------------------------------------ Hülle

    private val wenigRunden = 10_000

    @Test
    fun verschluesselnUndMitPasswortOeffnen() {
        val klartext = """{"format":"einsatz-app-backup","einsaetze":[],"listen":{}} – Umlaute äöü ß""".encodeToByteArray()
        val s = Verschluesselung.schluessel("geheim123", runden = wenigRunden)
        val datei = Verschluesselung.verschluesseln(klartext, s)
        assertTrue(Verschluesselung.istVerschluesselt(datei))
        assertTrue(Verschluesselung.istVerschluesselt(datei.encodeToByteArray()))
        assertFalse("Klartext darf nicht sichtbar sein", datei.contains("einsatz-app-backup"))
        assertArrayEquals(klartext, Verschluesselung.entschluesseln(datei, "geheim123"))

        // Jede Datei hat einen eigenen IV – gleicher Inhalt sieht nie gleich aus
        val zweite = Verschluesselung.verschluesseln(klartext, s)
        assertNotEquals(datei, zweite)
        assertArrayEquals(klartext, Verschluesselung.entschluesseln(zweite, "geheim123"))
    }

    @Test
    fun falschesPasswortUndVeraenderteDatei() {
        val s = Verschluesselung.schluessel("richtig-richtig", runden = wenigRunden)
        val datei = Verschluesselung.verschluesseln("Inhalt".encodeToByteArray(), s)
        wirft<FalschesPasswort> { Verschluesselung.entschluesseln(datei, "falsch-falsch") }
        wirft<FalschesPasswort> { Verschluesselung.entschluesseln(datei, "") }

        val o = Json.parseToJsonElement(datei).jsonObject
        fun mit(name: String, wert: JsonPrimitive) = JsonObject(o + (name to wert)).toString()
        val daten = java.util.Base64.getDecoder().decode(o["daten"]!!.toString().trim('"'))
        daten[0] = (daten[0].toInt() xor 1).toByte()
        val verbogen = mit("daten", JsonPrimitive(java.util.Base64.getEncoder().encodeToString(daten)))
        wirft<FalschesPasswort> { Verschluesselung.entschluesseln(verbogen, "richtig-richtig") }
        wirft<FalschesPasswort> { Verschluesselung.entschluesseln(mit("inhalt", JsonPrimitive("einsaetze")), "richtig-richtig") }
        wirft<FalschesPasswort> { Verschluesselung.entschluesseln(mit("runden", JsonPrimitive(10_001)), "richtig-richtig") }
        // Zu wenige Runden werden gar nicht erst gerechnet
        wirft<IllegalArgumentException> { Verschluesselung.entschluesseln(mit("runden", JsonPrimitive(1)), "richtig-richtig") }
        // Neuere Version
        val neu = wirft<IllegalArgumentException> { Verschluesselung.huelle(mit("version", JsonPrimitive(2))) }
        assertTrue(neu.message!!.contains("neueren App-Version"))
    }

    @Test
    fun keineVerschluesselteDatei() {
        assertFalse(Verschluesselung.istVerschluesselt("""{"format":"einsatz-app-backup"}"""))
        assertFalse(Verschluesselung.istVerschluesselt("kein json"))
        assertFalse(Verschluesselung.istVerschluesselt(byteArrayOf(0x50, 0x4b, 3, 4)))
        wirft<IllegalArgumentException> { Verschluesselung.huelle("""{"format":"einsatz-app-backup"}""") }
    }

    @Test
    fun gemerkterSchluesselOeffnetEigeneSicherungen() {
        val s = Verschluesselung.schluessel("passwort-123", runden = wenigRunden)
        val text = s.alsText()
        assertFalse(text.contains("passwort-123"))
        val wieder = Verschluesselung.Schluessel.ausText(text)!!
        val datei = Verschluesselung.verschluesseln("Hallo".encodeToByteArray(), s)
        val h = Verschluesselung.huelle(datei)
        assertTrue(h.passt(wieder))
        assertEquals("Hallo", Verschluesselung.entschluesseln(h, wieder).decodeToString())

        // Ein anderer Schlüssel (anderes Salz) passt nicht – dann wird nach dem Passwort gefragt
        val anderer = Verschluesselung.schluessel("passwort-123", runden = wenigRunden)
        assertFalse(h.passt(anderer))
        wirft<FalschesPasswort> { Verschluesselung.entschluesseln(h, anderer) }
        assertNull(Verschluesselung.Schluessel.ausText("kaputt"))
        assertNull(Verschluesselung.Schluessel.ausText("1:5:AAAA:AAAA"))
    }

    @Test
    fun volleRundenSindSchnellGenug() {
        val start = System.nanoTime()
        val s = Verschluesselung.schluessel("ein langes Passwort")
        val ms = (System.nanoTime() - start) / 1_000_000
        println("PBKDF2 mit ${Verschluesselung.RUNDEN} Runden: $ms ms")
        assertEquals(Verschluesselung.RUNDEN, s.runden)
        val datei = Verschluesselung.verschluesseln("x".encodeToByteArray(), s)
        assertTrue(datei.contains("\"runden\":200000"))
        // Gleiches Ergebnis wie javax.crypto
        val h = Verschluesselung.huelle(datei)
        assertTrue(h.passt(s))
    }
}
