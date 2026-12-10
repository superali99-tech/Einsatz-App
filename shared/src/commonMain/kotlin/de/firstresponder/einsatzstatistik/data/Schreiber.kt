package de.firstresponder.einsatzstatistik.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/**
 * Eine einzige Warteschlange für alle Schreibvorgänge der App (Daten und Entwurf).
 * Die Reihenfolge bleibt dadurch erhalten: Ein gespeicherter Einsatz landet immer erst
 * in der Datendatei, bevor sein Entwurf gelöscht wird – auch wenn der Auftrag aus der
 * Benachrichtigung kommt und die App gar nicht geöffnet ist.
 */
object Schreiber {
    private val auftraege = Channel<() -> Unit>(Channel.UNLIMITED)

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            for (auftrag in auftraege) auftrag()
        }
    }

    fun ausfuehren(fehler: (Exception) -> Unit = {}, auftrag: () -> Unit) {
        auftraege.trySend {
            try {
                auftrag()
            } catch (ex: Exception) {
                fehler(ex)
            }
        }
    }
}
