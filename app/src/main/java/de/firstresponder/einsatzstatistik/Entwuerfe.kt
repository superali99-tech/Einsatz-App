package de.firstresponder.einsatzstatistik

import android.content.Context
import de.firstresponder.einsatzstatistik.benachrichtigung.EinsatzBenachrichtigung
import de.firstresponder.einsatzstatistik.data.EntwurfAblage

/** Liefert die eine [EntwurfAblage] des App-Prozesses, verbunden mit der Benachrichtigung. */
object Entwuerfe {
    @Volatile
    private var ablage: EntwurfAblage? = null

    fun ablage(ctx: Context): EntwurfAblage {
        val app = ctx.applicationContext ?: ctx
        val ordner = app.filesDir
        ablage?.takeIf { it.ordner == ordner }?.let { return it }
        return synchronized(this) {
            ablage?.takeIf { it.ordner == ordner }
                ?: EntwurfAblage(ordner) { e -> EinsatzBenachrichtigung.aktualisieren(app, e) }.also { ablage = it }
        }
    }
}
