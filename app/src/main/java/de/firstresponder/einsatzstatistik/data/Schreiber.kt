package de.firstresponder.einsatzstatistik.data

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Ein einziger Hintergrund-Thread für alle Schreibvorgänge der App (Daten und Entwurf).
 * Die Reihenfolge bleibt dadurch erhalten: Ein gespeicherter Einsatz landet immer erst
 * in der Datendatei, bevor sein Entwurf gelöscht wird – auch wenn der Auftrag aus der
 * Benachrichtigung kommt und die App gar nicht geöffnet ist.
 */
object Schreiber {
    private val thread: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "einsatz-schreiben").apply { isDaemon = true }
    }

    fun ausfuehren(fehler: (Exception) -> Unit = {}, auftrag: () -> Unit) {
        thread.execute {
            try {
                auftrag()
            } catch (ex: Exception) {
                fehler(ex)
            }
        }
    }
}
