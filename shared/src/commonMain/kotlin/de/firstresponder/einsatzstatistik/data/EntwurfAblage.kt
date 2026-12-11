package de.firstresponder.einsatzstatistik.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import de.firstresponder.einsatzstatistik.plattform.Sperre
import okio.Path

/**
 * Der Einsatz, der gerade erfasst wird – genau einmal pro App-Prozess.
 *
 * Oberfläche und Benachrichtigungs-Knöpfe ändern denselben Stand. Jede Änderung wird sofort
 * (über den [Schreiber], in Reihenfolge) in entwurf.json gesichert und an [beiAenderung]
 * gemeldet, damit die Benachrichtigung aktuell bleibt.
 */
class EntwurfAblage(
    val ordner: Path,
    private val beiAenderung: (Entwurf?) -> Unit = {},
) {
    private val speicher = Speicher(ordner)
    private val sperre = Sperre()
    private var geladen = false

    /** Aktueller Entwurf; Compose beobachtet Änderungen. */
    var zustand by mutableStateOf<Entwurf?>(null)
        private set

    /** Liest den Entwurf beim ersten Zugriff aus der Datei (sie ist klein). */
    fun laden(): Entwurf? = sperre.mit {
        if (!geladen) {
            geladen = true
            zustand = speicher.entwurfLaden()
            beiAenderung(zustand)
        }
        zustand
    }

    fun setzen(neu: Entwurf?) = sperre.mit {
        val unveraendert = geladen && neu == zustand
        geladen = true
        if (!unveraendert) {
            zustand = neu
            Schreiber.ausfuehren {
                if (neu == null) speicher.entwurfLoeschen() else speicher.entwurfSpeichern(neu)
            }
            beiAenderung(neu)
        }
    }

    /** Setzt [neu] nur, wenn gerade kein Entwurf offen ist (Widget, Alarm-App). True, wenn gesetzt. */
    fun setzenWennLeer(neu: Entwurf): Boolean = sperre.mit {
        if (laden() != null) {
            false
        } else {
            setzen(neu)
            true
        }
    }

    /** Ändert den vorhandenen Entwurf; gibt es keinen, passiert nichts. */
    fun aendern(f: (Entwurf) -> Entwurf) = sperre.mit {
        val z = laden()
        if (z != null) setzen(f(z))
    }

    /** [danach] läuft, sobald alle bis jetzt angestoßenen Schreibvorgänge erledigt sind. */
    fun nachDemSchreiben(danach: () -> Unit) = Schreiber.ausfuehren(auftrag = danach)
}
