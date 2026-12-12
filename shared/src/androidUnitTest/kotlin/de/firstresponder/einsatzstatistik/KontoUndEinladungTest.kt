package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einladung
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.Konto
import de.firstresponder.einsatzstatistik.data.KontoRegeln
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Rechtliches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class KontoUndEinladungTest {

    @Test
    fun telefonnummern() {
        assertEquals("01712345678", KontoRegeln.telefonNormal("+49 171 2345678"))
        assertEquals("01712345678", KontoRegeln.telefonNormal("0049 (171) 234-5678"))
        assertEquals("01712345678", KontoRegeln.telefonNormal("0171/2345678"))
        assertEquals("0043664123456", KontoRegeln.telefonNormal("+43 664 123456"))
        assertTrue(KontoRegeln.telefonGleich("0171 2345678", "+49 171 2345678"))
        assertFalse(KontoRegeln.telefonGleich("0171 2345678", "0171 2345679"))
        assertFalse(KontoRegeln.telefonGleich("", ""))
        assertNull(KontoRegeln.telefonPruefen("0171 2345678"))
        assertNull(KontoRegeln.telefonPruefen("+49 (171) 234-5678"))
        assertNotNull(KontoRegeln.telefonPruefen(""))
        assertNotNull(KontoRegeln.telefonPruefen("0171 abc"))
        assertNotNull(KontoRegeln.telefonPruefen("123"))
        assertNotNull(KontoRegeln.telefonPruefen("0".repeat(20)))
    }

    @Test
    fun emailUndName() {
        assertNull(KontoRegeln.emailPruefen("max.mustermann@beispiel.de"))
        assertNull(KontoRegeln.emailPruefen("  a@b.io "))
        assertNotNull(KontoRegeln.emailPruefen(""))
        assertNotNull(KontoRegeln.emailPruefen("max@beispiel"))
        assertNotNull(KontoRegeln.emailPruefen("max beispiel.de"))
        assertNotNull(KontoRegeln.emailPruefen("max@@beispiel.de"))
        assertNotNull(KontoRegeln.namePruefen(" ", "Vornamen"))
        assertNull(KontoRegeln.namePruefen("Max", "Vornamen"))
    }

    @Test
    fun codeHatImmerSechsZiffern() {
        val r = Random(5)
        repeat(5000) {
            val c = KontoRegeln.neuerCode(r)
            assertEquals(6, c.length)
            assertTrue(c.all { it.isDigit() })
        }
        assertEquals("123 456", KontoRegeln.codeAnzeige("123456"))
    }

    @Test
    fun kontoWirdGespeichert() {
        val k = Konto("Max", "Mustermann", "max@beispiel.de", "0171 2345678", 1234L)
        assertEquals(k, Konto.ausJson(k.alsJson()))
        assertEquals("Max Mustermann", k.name)
        assertNull(Konto.ausJson(""))
        assertNull(Konto.ausJson("kaputt"))

        // Zustimmung zu Datenschutz und Nutzungsbedingungen bleibt gespeichert.
        val mitZustimmung = k.copy(rechtsstand = Rechtliches.STAND, zugestimmt = 1_765_000_000_000L)
        assertEquals(mitZustimmung, Konto.ausJson(mitZustimmung.alsJson()))

        // Konto aus Version 1.2.0 (ohne Zustimmung) lässt sich weiter lesen.
        val alt = Konto.ausJson(
            """{"vorname":"Max","nachname":"Mustermann","email":"max@beispiel.de","telefon":"0171 2345678","registriert":1234}""",
        )
        assertEquals(k, alt)
        assertEquals("", alt!!.rechtsstand)
        assertEquals(0L, alt.zugestimmt)
    }

    @Test
    fun einladungEnthaeltNieEinsaetze() {
        val daten = Beispieldaten.erzeugen()
        assertTrue(daten.einsaetze.isNotEmpty())
        val text = Einladung.schreiben("Max Mustermann", daten, mitBesatzung = false)
        assertTrue(Einladung.istEinladung(text))
        assertFalse(JsonFormat.istBackup(text))
        daten.einsaetze.forEach { assertFalse(text.contains(it.id)) }
        val e = Einladung.lesen(text)!!
        assertEquals("Max Mustermann", e.von)
        assertTrue(e.daten.einsaetze.isEmpty())
        assertTrue(e.daten.besatzung.isEmpty())
        ListenTyp.entries.forEach { assertEquals(daten.liste(it), e.daten.liste(it)) }
        assertEquals(daten.stichworte, e.daten.stichworte)

        val mit = Einladung.lesen(Einladung.schreiben("Max", daten, mitBesatzung = true))!!
        assertEquals(daten.besatzung, mit.daten.besatzung)

        // Ein Backup ist keine Einladung, und umgekehrt.
        assertFalse(Einladung.istEinladung(JsonFormat.schreiben(daten)))
        assertNull(Einladung.lesen(JsonFormat.schreiben(daten)))
        assertNull(Einladung.lesen("{}"))
        assertNull(Einladung.lesen("kein json"))
    }

    @Test
    fun einladungErgaenztOderErsetzt() {
        val daten = Beispieldaten.erzeugen()
        val eigene = AppDaten.mitVorgaben().copy(
            einsaetze = daten.einsaetze.take(3),
            listen = mapOf(ListenTyp.ORTE to listOf("Musterdorf", "büchen")),
            besatzung = listOf(Person("Erika Beispiel", ""), Person(daten.besatzung.first().name.uppercase(), "")),
            stichworte = emptyList(),
        )
        val e = Einladung.lesen(Einladung.schreiben("Kollege", daten, mitBesatzung = true))!!.daten

        val ergaenzt = Einladung.zusammenfuehren(eigene, e)
        assertEquals(eigene.einsaetze, ergaenzt.einsaetze)
        val orte = ergaenzt.liste(ListenTyp.ORTE)
        assertEquals("Eigene Einträge bleiben vorne", listOf("Musterdorf", "büchen"), orte.take(2))
        assertEquals("Keine doppelten Orte", orte.size, orte.map { it.trim().lowercase() }.toSet().size)
        assertTrue(daten.liste(ListenTyp.ORTE).all { o -> orte.any { it.equals(o, ignoreCase = true) } })
        assertEquals(daten.stichworte.size, ergaenzt.stichworte.size)
        // Gleiche Person (andere Schreibweise) wird nicht doppelt angelegt, bekommt aber die Qualifikation.
        val p = ergaenzt.besatzung.filter { it.name.equals(daten.besatzung.first().name, ignoreCase = true) }
        assertEquals(1, p.size)
        assertEquals(daten.besatzung.first().qualifikation, p.single().qualifikation)
        assertEquals(daten.besatzung.size + 1, ergaenzt.besatzung.size)

        val ersetzt = Einladung.ersetzen(eigene, e)
        assertEquals(eigene.einsaetze, ersetzt.einsaetze)
        assertEquals(daten.liste(ListenTyp.ORTE), ersetzt.liste(ListenTyp.ORTE))
        assertEquals(daten.besatzung, ersetzt.besatzung)

        // Ohne mitgeschickte Besatzung bleibt beim Ersetzen die eigene.
        val ohne = Einladung.lesen(Einladung.schreiben("Kollege", daten, mitBesatzung = false))!!.daten
        val ersetztOhne = Einladung.ersetzen(eigene, ohne)
        assertEquals(eigene.besatzung, ersetztOhne.besatzung)
        assertEquals(daten.liste(ListenTyp.ORTE), ersetztOhne.liste(ListenTyp.ORTE))
    }
}
