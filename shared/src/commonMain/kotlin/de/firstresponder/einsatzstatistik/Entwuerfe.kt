package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.data.EntwurfAblage
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.plattform.Sperre

/** Liefert die eine [EntwurfAblage] des App-Prozesses, verbunden mit der Benachrichtigung. */
object Entwuerfe {
    private val sperre = Sperre()
    private var ablage: EntwurfAblage? = null

    fun ablage(plattform: Plattform): EntwurfAblage = sperre.mit {
        val ordner = plattform.datenOrdner
        ablage?.takeIf { it.ordner == ordner }
            ?: EntwurfAblage(ordner) { e -> plattform.entwurfGeaendert(e) }.also { ablage = it }
    }
}
