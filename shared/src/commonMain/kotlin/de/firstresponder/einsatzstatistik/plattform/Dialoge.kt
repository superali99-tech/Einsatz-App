package de.firstresponder.einsatzstatistik.plattform

import androidx.compose.runtime.Composable

/** Ziel, das der Nutzer zum Speichern gewählt hat. Liefert true, wenn gespeichert/geteilt wurde. */
fun interface Ausgabe {
    suspend fun schreiben(inhalt: ByteArray): Boolean
}

/** Vom Nutzer gewählte Datei zum Einlesen. */
fun interface Eingabe {
    suspend fun lesen(): ByteArray
}

/** Eine Datei zum Teilen (WhatsApp, E-Mail, …). */
class TeilDatei(val name: String, val mimeTyp: String, val inhalt: ByteArray)

/** Inhalt für das Teilen-Menü des Geräts. [appMitsenden]: Android hängt die eigene APK an. */
class Teilen(
    val betreff: String,
    val text: String,
    val dateien: List<TeilDatei>,
    val appMitsenden: Boolean = false,
)

/** Erlaubnis für die Einsatz-Benachrichtigung. */
interface BenachrichtigungsErlaubnis {
    /** Aktueller Stand; wird beim Zurückkehren in die App aufgefrischt. */
    val erlaubt: Boolean

    /** Fragt nach der Erlaubnis (oder öffnet die Einstellungen); [ergebnis] meldet, ob sie erteilt ist. */
    fun anfragen(ergebnis: (Boolean) -> Unit)

    /** Öffnet die Benachrichtigungs-Einstellungen der App. */
    fun einstellungenOeffnen()
}

/** "Speichern unter …" (Android) bzw. Teilen/In Dateien sichern (iPhone). */
@Composable
expect fun rememberSpeichernUnter(mimeTyp: String, gewaehlt: (Ausgabe) -> Unit): (dateiname: String) -> Unit

/** Datei öffnen (Excel, Backup oder Einladung). */
@Composable
expect fun rememberDateiOeffnen(gewaehlt: (Eingabe) -> Unit): () -> Unit

/** Teilen-Menü des Geräts. */
@Composable
expect fun rememberTeilen(fehler: (String) -> Unit): (Teilen) -> Unit

@Composable
expect fun rememberBenachrichtigungsErlaubnis(): BenachrichtigungsErlaubnis

/** Zurück-Taste bzw. -Geste des Geräts abfangen (auf dem iPhone ohne Wirkung). */
@Composable
expect fun ZurueckTaste(aktiv: Boolean = true, aktion: () -> Unit)

/** Kann die App eine eigene Installationsdatei mitsenden? (nur Android) */
expect val KANN_APP_MITSENDEN: Boolean
