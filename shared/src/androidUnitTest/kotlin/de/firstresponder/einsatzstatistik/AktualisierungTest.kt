package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.NEUIGKEITEN
import de.firstresponder.einsatzstatistik.plattform.HttpAntwort
import de.firstresponder.einsatzstatistik.update.Aktualisierung
import de.firstresponder.einsatzstatistik.update.Pruefergebnis
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Update-Suche: Versionen vergleichen, `updates/neueste.json` und die Antwort von GitHub lesen. */
class AktualisierungTest {

    private val ordner = "https://raw.githubusercontent.com/beispiel/app/HEAD/updates"

    private val manifest = """
        {
          "format": 1,
          "seite": "https://github.com/beispiel/app/tree/HEAD/updates",
          "android": {
            "version": "1.5.0",
            "versionsnummer": 7,
            "titel": "Version 1.5.0",
            "neuerungen": ["Updates kommen von selbst", " ", "Ruhige Seitenwechsel"],
            "datei": "Einsatz-App-1.5.0.apk",
            "sha256": "${"AB".repeat(32)}",
            "groesse": 2001234
          },
          "iphone": {"version": "v1.4.0", "datei": "Einsatz-App-1.4.0.ipa", "neuerungen": "- Erste **iPhone**-Version"}
        }
    """.trimIndent()

    @Test
    fun ordnerUpdatesFuerAndroid() {
        val u = Aktualisierung.ausManifest(manifest, "android", ordner, "https://github.com/beispiel", ".apk")!!
        assertEquals("1.5.0", u.version)
        assertEquals("Version 1.5.0", u.titel)
        assertEquals("$ordner/Einsatz-App-1.5.0.apk", u.download)
        assertEquals("ab".repeat(32), u.sha256)
        assertEquals(2001234L, u.groesse)
        assertEquals("• Updates kommen von selbst\n• Ruhige Seitenwechsel", u.hinweise)
        assertEquals("https://github.com/beispiel/app/tree/HEAD/updates", u.seite)
    }

    @Test
    fun ordnerUpdatesFuerDasIPhone() {
        val u = Aktualisierung.ausManifest(manifest, "ios", ordner, "https://github.com/beispiel", null)!!
        assertEquals("1.4.0", u.version)
        assertNull("Das iPhone öffnet die Seite, keine Datei", u.download)
        assertNull(u.sha256)
        assertNull(u.groesse)
        assertEquals("• Erste iPhone-Version", u.hinweise)
    }

    @Test
    fun ordnerUpdatesOhneEintragOderKaputt() {
        assertNull(Aktualisierung.ausManifest("""{"android":{"version":"1.5.0"}}""", "ios", ordner, "s", null))
        assertThrows(IllegalArgumentException::class.java) { Aktualisierung.ausManifest("kaputt", "android", ordner, "s", ".apk") }
        assertThrows(IllegalArgumentException::class.java) {
            Aktualisierung.ausManifest("""{"android":{"version":""}}""", "android", ordner, "s", ".apk")
        }
        val fremd = Aktualisierung.ausManifest("""{"android":{"version":"2.0","datei":"x.zip","sha256":"123"}}""", "android", ordner, "s", ".apk")!!
        assertNull("Falsche Dateiart: kein direkter Download", fremd.download)
        assertNull(fremd.sha256)
        assertEquals("s", fremd.seite)
        val absolut = Aktualisierung.ausManifest("""{"android":{"version":"2.0","datei":"https://example.org/a.apk"}}""", "android", ordner, "s", ".apk")!!
        assertEquals("https://example.org/a.apk", absolut.download)
    }

    @Test
    fun suchtZuerstImOrdnerUpdates() = runTest {
        val gefragt = mutableListOf<String>()
        val r = Aktualisierung.abrufen("beispiel/app", "1.4.0", "android", ".apk") { url, kopf ->
            gefragt += url
            assertTrue(kopf.getValue("User-Agent").startsWith("Einsatz-App/"))
            HttpAntwort(200, manifest)
        }
        assertEquals(listOf("$ordner/neueste.json"), gefragt)
        assertEquals("1.5.0", (r as Pruefergebnis.Neu).update.version)
        assertEquals(Pruefergebnis.Aktuell, Aktualisierung.abrufen("beispiel/app", "1.5.0") { _, _ -> HttpAntwort(200, manifest) })
        // Für das iPhone gilt dessen eigener Eintrag (1.4.0).
        assertEquals(Pruefergebnis.Aktuell, Aktualisierung.abrufen("beispiel/app", "1.4.0", "ios", null) { _, _ -> HttpAntwort(200, manifest) })
    }

    @Test
    fun ohneOrdnerUpdatesWieFrueherDieReleases() = runTest {
        val gefragt = mutableListOf<String>()
        val r = Aktualisierung.abrufen("beispiel/app", "1.4.0") { url, _ ->
            gefragt += url
            if (url.endsWith("neueste.json")) {
                HttpAntwort(404, "")
            } else {
                HttpAntwort(200, """{"tag_name":"v1.6.0","html_url":"https://github.com/beispiel/app/releases/tag/v1.6.0","assets":[]}""")
            }
        }
        assertEquals(2, gefragt.size)
        assertEquals("https://api.github.com/repos/beispiel/app/releases/latest", gefragt[1])
        assertEquals("1.6.0", (r as Pruefergebnis.Neu).update.version)
        // Weder Ordner noch Release: nichts Neues.
        assertEquals(Pruefergebnis.Aktuell, Aktualisierung.abrufen("beispiel/app", "1.4.0") { _, _ -> HttpAntwort(404, "") })
        assertTrue(Aktualisierung.abrufen("beispiel/app", "1.4.0") { _, _ -> throw IOException("offline") } is Pruefergebnis.Fehler)
        assertTrue(Aktualisierung.abrufen("beispiel/app", "1.4.0") { _, _ -> HttpAntwort(200, "<html>") } is Pruefergebnis.Fehler)
        assertTrue(Aktualisierung.abrufen("beispiel/app", "1.4.0") { _, _ -> HttpAntwort(429, "") } is Pruefergebnis.Fehler)
    }

    /**
     * Der veröffentlichte Ordner „updates“ im Projekt passt zusammen: lesbare Datei, die APK liegt
     * daneben, Größe und Prüfsumme stimmen, die Neuerungen stehen auch in der App.
     */
    @Test
    fun veroeffentlichteVersionPasst() {
        val wurzel = generateSequence(File(System.getProperty("user.dir")).absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").isFile } ?: return
        val datei = File(wurzel, "updates/neueste.json")
        if (!datei.isFile) return
        val u = Aktualisierung.ausManifest(datei.readText(), "android", ordner, "s", ".apk")
            ?: throw AssertionError("Kein Android-Eintrag in updates/neueste.json")
        val apk = File(wurzel, "updates/" + u.download!!.substringAfterLast('/'))
        assertTrue("${apk.name} fehlt in updates/", apk.isFile)
        assertEquals(u.groesse, apk.length())
        val summe = MessageDigest.getInstance("SHA-256").digest(apk.readBytes()).joinToString("") { "%02x".format(it) }
        assertEquals(u.sha256, summe)
        val punkte = NEUIGKEITEN.first { it.version == u.version }.punkte
        assertEquals(punkte.joinToString("\n") { "• $it" }, u.hinweise)
    }

    @Test
    fun versionenVergleichen() {
        assertTrue(Aktualisierung.istNeuer("1.1.0", "1.0.0"))
        assertTrue(Aktualisierung.istNeuer("v1.10.0", "1.9.3"))
        assertTrue(Aktualisierung.istNeuer("2", "1.9.9"))
        assertTrue(Aktualisierung.istNeuer("1.1.1", "1.1.0-debug"))
        assertFalse(Aktualisierung.istNeuer("1.1.0", "1.1.0-debug"))
        assertFalse(Aktualisierung.istNeuer("1.1", "1.1.0"))
        assertFalse(Aktualisierung.istNeuer("1.0.9", "1.1.0"))
        assertEquals(0, Aktualisierung.versionVergleichen("V1.2.0", "1.2"))
    }

    @Test
    fun releaseMitApk() {
        val json = """
            {
              "tag_name": "v1.2.0",
              "name": "Version 1.2.0",
              "html_url": "https://github.com/beispiel/app/releases/tag/v1.2.0",
              "body": "## Neu\r\n- **Schneller** Start\r\n* Dunkles `Design`\r\n\r\n\r\n\r\nDanke!",
              "assets": [
                {"name": "notizen.txt", "browser_download_url": "https://example.org/notizen.txt"},
                {"name": "Einsatz-App-1.2.0.APK", "browser_download_url": "https://example.org/app.apk"}
              ]
            }
        """.trimIndent()
        val u = Aktualisierung.ausReleaseJson(json)!!
        assertEquals("1.2.0", u.version)
        assertEquals("Version 1.2.0", u.titel)
        assertEquals("https://example.org/app.apk", u.download)
        assertEquals("https://example.org/app.apk", u.ziel)
        assertEquals("Neu\n• Schneller Start\n• Dunkles Design\n\nDanke!", u.hinweise)
    }

    @Test
    fun ohneApkFuehrtDerKnopfZurReleaseSeite() {
        // GitHub schickt null, wenn Titel oder Text fehlen.
        val u = Aktualisierung.ausReleaseJson(
            """{"tag_name":"1.3.0","name":null,"body":null,
               "html_url":"https://github.com/beispiel/app/releases/tag/1.3.0","assets":[]}""",
        )!!
        assertNull(u.download)
        assertEquals(u.seite, u.ziel)
        assertEquals("Version 1.3.0", u.titel)
        assertEquals("", u.hinweise)
    }

    @Test
    fun unbrauchbareAntwortenWerdenIgnoriert() {
        assertNull(Aktualisierung.ausReleaseJson("kein json"))
        assertNull(Aktualisierung.ausReleaseJson("{}"))
        assertNull(Aktualisierung.ausReleaseJson("""{"tag_name":"latest","html_url":"https://example.org"}"""))
        assertNull(Aktualisierung.ausReleaseJson("""{"tag_name":"v1.0.0"}"""))
    }

    @Test
    fun gefundenesUpdateWirdGemerkt() {
        val u = VerfuegbaresUpdate("1.2.0", "Version 1.2.0", "• Neu", "https://github.com/beispiel", null)
        assertEquals(u, Aktualisierung.ausGespeichert(Aktualisierung.alsJson(u)))
        val mitApk = u.copy(download = "https://example.org/a.apk", sha256 = "ab".repeat(32), groesse = 1234L)
        assertEquals(mitApk, Aktualisierung.ausGespeichert(Aktualisierung.alsJson(mitApk)))
        // So hat Version 1.3 das Update gespeichert (ohne Prüfsumme und Größe).
        val alt = """{"version":"1.4.0","titel":"Version 1.4.0","hinweise":"","seite":"https://github.com/b","download":"https://example.org/a.apk"}"""
        assertEquals(VerfuegbaresUpdate("1.4.0", "Version 1.4.0", "", "https://github.com/b", "https://example.org/a.apk"), Aktualisierung.ausGespeichert(alt))
        assertNull(Aktualisierung.ausGespeichert("{}"))
        assertNull(Aktualisierung.ausGespeichert("kaputt"))
    }

    @Test
    fun neuigkeitenSindSortiert() {
        assertEquals(NEUIGKEITEN.size, NEUIGKEITEN.map { it.version }.toSet().size)
        assertTrue(NEUIGKEITEN.all { it.punkte.isNotEmpty() })
        // Neueste zuerst
        NEUIGKEITEN.zipWithNext { a, b -> assertTrue(Aktualisierung.istNeuer(a.version, b.version)) }
    }
}
