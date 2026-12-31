package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.update.UpdateSchritt
import de.firstresponder.einsatzstatistik.update.ladeanzeige
import de.firstresponder.einsatzstatistik.update.restSekunden
import de.firstresponder.einsatzstatistik.update.restText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Update-Balken: Prozent, MB, Restzeit und Schritte. */
class LadeanzeigeTest {

    @Test
    fun balkenZeigtMbUndRestzeit() {
        val a = ladeanzeige(0.42f, 9_800_000L, 12)
        assertEquals("42 %", a.prozent)
        assertEquals("4,1 von 9,8 MB · noch etwa 15 Sekunden", a.detail)
        assertEquals(UpdateSchritt.LADEN, a.schritt)
        // Größe oder Tempo unbekannt: weglassen statt raten
        assertEquals("", ladeanzeige(0.42f, null, null).detail)
        assertEquals("4,1 von 9,8 MB", ladeanzeige(0.42f, 9_800_000L, null).detail)
    }

    @Test
    fun amAnfangUndAmEnde() {
        assertNull(ladeanzeige(null, 9_800_000L, null).anteil)
        assertEquals("", ladeanzeige(null, null, null).prozent)
        assertEquals(UpdateSchritt.PRUEFEN, ladeanzeige(1f, 9_800_000L, null).schritt)
    }

    @Test
    fun restzeit() {
        assertNull("Zu früh für eine Schätzung", restSekunden(0.5f, 400L))
        assertNull(restSekunden(0.01f, 5_000L))
        assertNull(restSekunden(1f, 5_000L))
        assertEquals(5, restSekunden(0.5f, 5_000L))
        assertEquals(15, restSekunden(0.25f, 5_000L))
        assertEquals("gleich fertig", restText(4))
        assertEquals("noch etwa 10 Sekunden", restText(6))
        assertEquals("noch etwa 55 Sekunden", restText(55))
        assertEquals("noch etwa 1 Minute", restText(56))
        assertEquals("noch etwa 2 Minuten", restText(110))
    }
}
