package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.LIZENZ_APACHE_2
import de.firstresponder.einsatzstatistik.data.LIZENZ_BSD_3_SKIA
import de.firstresponder.einsatzstatistik.data.RechtsText
import de.firstresponder.einsatzstatistik.data.Rechtliches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RechtlichesTest {

    private fun RechtsText.ganzerText(): String =
        (listOf(titel) + kurzGesagt + abschnitte.flatMap { listOf(it.ueberschrift) + it.absaetze }).joinToString("\n")

    @Test
    fun texteSindVollstaendig() {
        for (system in listOf("android", "ios")) {
            for (t in listOf(Rechtliches.datenschutz(system, "beispiel/app"), Rechtliches.nutzungsbedingungen(system, "beispiel/app"))) {
                assertTrue(t.titel, t.kurzGesagt.isNotEmpty())
                assertTrue(t.titel, t.abschnitte.size >= 5)
                t.abschnitte.forEach { a ->
                    assertTrue("${t.titel}: ${a.ueberschrift}", a.ueberschrift.isNotBlank() && a.absaetze.all { it.isNotBlank() })
                }
                assertTrue(t.titel, "https://github.com/beispiel/app" in t.ganzerText())
            }
        }
    }

    @Test
    fun datenschutzPasstZumSystem() {
        val android = Rechtliches.datenschutz("android", "beispiel/app").ganzerText()
        val ios = Rechtliches.datenschutz("ios", "beispiel/app").ganzerText()
        // Die Berechtigung zum Installieren von Updates gibt es nur unter Android.
        assertTrue("Apps installieren" in android)
        assertFalse("Apps installieren" in ios)
        assertTrue("iCloud" in ios)
        // Rechte der Nutzer nach DSGVO werden genannt.
        for (artikel in listOf("Art. 15", "Art. 17", "Art. 77")) assertTrue(artikel, artikel in android && artikel in ios)
    }

    @Test
    fun ohneProjektKeinKaputterLink() {
        val t = Rechtliches.datenschutz("android", "").ganzerText()
        assertFalse("https://github.com/\n" in t || "https://github.com/ " in t || t.contains(Regex("https://github\\.com/[^a-zA-Z]")))
    }

    @Test
    fun lizenzen() {
        val android = Rechtliches.bibliotheken("android").map { it.name }
        val ios = Rechtliches.bibliotheken("ios").map { it.name }
        assertTrue(android.any { it.startsWith("AndroidX") })
        assertFalse(ios.any { it.startsWith("AndroidX") })
        assertTrue("Skia" in ios && "Skia" !in android)
        assertEquals(android.size, android.toSet().size)
        assertTrue(LIZENZ_APACHE_2.trimStart().startsWith("Apache License") && "END OF TERMS AND CONDITIONS" in LIZENZ_APACHE_2)
        assertTrue("Redistribution and use in source and binary forms" in LIZENZ_BSD_3_SKIA)
    }

    @Test
    fun abschnitteSindDurchnummeriert() {
        for (system in listOf("android", "ios")) {
            for (t in listOf(Rechtliches.datenschutz(system, "beispiel/app"), Rechtliches.nutzungsbedingungen(system, "beispiel/app"))) {
                t.abschnitte.forEachIndexed { i, a -> assertTrue("${t.titel}: ${a.ueberschrift}", a.ueberschrift.startsWith("${i + 1}. ")) }
            }
        }
    }

    @Test
    fun cloudUndKiSindBeschrieben() {
        for (system in listOf("android", "ios")) {
            val datenschutz = Rechtliches.datenschutz(system, "beispiel/app")
            val text = datenschutz.ganzerText()
            for (stichwort in listOf(
                "Cloudflare", "in der EU", "OpenAI", "Anthropic", "„Patientendaten, Adresse und Notiz freigeben“",
                "Art. 6 Abs. 1 lit. a", "„Konto auf dem Server löschen“", "„Dieses Handy trennen“", "Gerätelink",
            )) {
                assertTrue(stichwort, stichwort in text)
            }
            // Die Kurzfassung behauptet nicht mehr, es gäbe keinen Server.
            assertFalse(datenschutz.kurzGesagt.any { "keinen Server" in it || "keine Weitergabe" in it })
            assertTrue("Cloud & KI" in Rechtliches.nutzungsbedingungen(system, "beispiel/app").ganzerText())
        }
    }

    @Test
    fun standIstEinDatum() {
        assertTrue(Rechtliches.STAND.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
    }
}
