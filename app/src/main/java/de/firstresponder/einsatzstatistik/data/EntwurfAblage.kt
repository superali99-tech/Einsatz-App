package de.firstresponder.einsatzstatistik.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

/**
 * Der Einsatz, der gerade erfasst wird – genau einmal pro App-Prozess.
 *
 * Oberfläche und Benachrichtigungs-Knöpfe ändern denselben Stand. Jede Änderung wird sofort
 * (über den [Schreiber], in Reihenfolge) in entwurf.json gesichert und an [beiAenderung]
 * gemeldet, damit die Benachrichtigung aktuell bleibt.
 */
class EntwurfAblage(
    val ordner: File,
    private val beiAenderung: (Entwurf?) -> Unit = {},
) {
    private val speicher = Speicher(ordner)
    private var geladen = false

    /** Aktueller Entwurf; Compose beobachtet Änderungen. */
    var zustand by mutableStateOf<Entwurf?>(null)
        private set

    /** Liest den Entwurf beim ersten Zugriff aus der Datei (sie ist klein). */
    @Synchronized
    fun laden(): Entwurf? {
        if (!geladen) {
            geladen = true
            zustand = speicher.entwurfLaden()
            beiAenderung(zustand)
        }
        return zustand
    }

    @Synchronized
    fun setzen(neu: Entwurf?) {
        val unveraendert = geladen && neu == zustand
        geladen = true
        if (unveraendert) return
        zustand = neu
        Schreiber.ausfuehren {
            if (neu == null) speicher.entwurfLoeschen() else speicher.entwurfSpeichern(neu)
        }
        beiAenderung(neu)
    }

    /** Ändert den vorhandenen Entwurf; gibt es keinen, passiert nichts. */
    @Synchronized
    fun aendern(f: (Entwurf) -> Entwurf) {
        val z = laden() ?: return
        setzen(f(z))
    }

    /** [danach] läuft, sobald alle bis jetzt angestoßenen Schreibvorgänge erledigt sind. */
    fun nachDemSchreiben(danach: () -> Unit) = Schreiber.ausfuehren(auftrag = danach)
}
