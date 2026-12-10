package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.EntwurfAblage
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
import de.firstresponder.einsatzstatistik.logik.aktionAnwenden
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlinx.datetime.LocalTime
import okio.Path.Companion.toOkioPath
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Der laufende Einsatz wird sofort gesichert – auch wenn ihn ein Benachrichtigungs-Knopf ändert. */
class EntwurfAblageTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val entwurf = Entwurf(
        Einsatz(datum = "2026-12-09", alarmzeit = "12:18", eigenesFahrzeug = "RTW 1"),
        neu = true,
        laufend = true,
    )

    private fun abwarten(ablage: EntwurfAblage) {
        val fertig = CountDownLatch(1)
        ablage.nachDemSchreiben { fertig.countDown() }
        assertTrue("Schreiben dauert zu lange", fertig.await(10, TimeUnit.SECONDS))
    }

    @Test
    fun aenderungenLandenInDerDateiUndBeiDerBenachrichtigung() {
        val ordner = tmp.newFolder().toOkioPath()
        val meldungen = CopyOnWriteArrayList<Entwurf?>()
        val ablage = EntwurfAblage(ordner) { meldungen += it }

        assertNull(ablage.laden())
        ablage.setzen(entwurf)
        ablage.setzen(entwurf) // unverändert: keine zweite Meldung
        ablage.aendern { aktionAnwenden(it, EinsatzAktion.STATUS3, LocalTime(12, 20)) }
        abwarten(ablage)

        val gespeichert = Speicher(ordner).entwurfLaden()!!
        assertEquals("12:20", gespeichert.einsatz.status3)
        assertTrue(gespeichert.laufend)
        assertEquals(gespeichert, ablage.zustand)
        assertEquals(listOf(null, entwurf, gespeichert), meldungen.toList())

        // Nach einem Neustart der App ist der Einsatz noch da.
        assertEquals(gespeichert, EntwurfAblage(ordner).laden())

        ablage.setzen(null)
        abwarten(ablage)
        assertNull(Speicher(ordner).entwurfLaden())
        assertNull(meldungen.last())
    }

    @Test
    fun aendernOhneEntwurfTutNichts() {
        val ordner = tmp.newFolder().toOkioPath()
        val ablage = EntwurfAblage(ordner)
        ablage.aendern { error("darf nicht aufgerufen werden") }
        abwarten(ablage)
        assertNull(ablage.zustand)
        assertNull(Speicher(ordner).entwurfLaden())
    }

    @Test
    fun vieleSchnelleAenderungenBleibenInDerReihenfolge() {
        val ordner = tmp.newFolder().toOkioPath()
        val ablage = EntwurfAblage(ordner)
        ablage.setzen(entwurf)
        for (km in 1..50) ablage.aendern { it.copy(einsatz = it.einsatz.copy(kilometer = km.toDouble())) }
        abwarten(ablage)
        assertEquals(50.0, Speicher(ordner).entwurfLaden()!!.einsatz.kilometer)
    }
}
