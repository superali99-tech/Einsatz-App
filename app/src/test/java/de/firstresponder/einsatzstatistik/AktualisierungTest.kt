package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.NEUIGKEITEN
import de.firstresponder.einsatzstatistik.update.Aktualisierung
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Update-Hinweis: Versionen vergleichen und die Antwort von GitHub lesen. */
class AktualisierungTest {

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
        val mitApk = u.copy(download = "https://example.org/a.apk")
        assertEquals(mitApk, Aktualisierung.ausGespeichert(Aktualisierung.alsJson(mitApk)))
        assertNull(Aktualisierung.ausGespeichert("{}"))
        assertNull(Aktualisierung.ausGespeichert("kaputt"))
    }

    @Test
    fun wasIstNeuPasstZurVersion() {
        val version = BuildConfig.VERSION_NAME.substringBefore('-')
        assertEquals(version, NEUIGKEITEN.first().version)
        assertEquals(NEUIGKEITEN.size, NEUIGKEITEN.map { it.version }.toSet().size)
        assertTrue(NEUIGKEITEN.all { it.punkte.isNotEmpty() })
        // Neueste zuerst
        NEUIGKEITEN.zipWithNext { a, b -> assertTrue(Aktualisierung.istNeuer(a.version, b.version)) }
    }
}
