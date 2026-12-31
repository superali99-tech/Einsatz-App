package de.firstresponder.einsatzstatistik.plattform

import de.firstresponder.einsatzstatistik.logik.FristErinnerung
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import okio.FileSystem
import okio.Path

/** Dateisystem des Geräts (Android und iPhone). */
expect val DATEISYSTEM: FileSystem

/** Eine Sperre, die derselbe Thread mehrfach betreten darf. */
expect class Sperre() {
    fun <T> mit(block: () -> T): T
}

/** Einfache Schlüssel/Wert-Einstellungen (Android: SharedPreferences, iPhone: NSUserDefaults). */
interface Einstellungen {
    fun text(name: String, sonst: String): String
    fun zahl(name: String, sonst: Long): Long
    fun wahr(name: String, sonst: Boolean): Boolean
    fun setzen(werte: Map<String, Any?>)
}

fun Einstellungen.setzen(vararg werte: Pair<String, Any?>) = setzen(werte.toMap())

fun Einstellungen.ganzzahl(name: String, sonst: Int): Int = zahl(name, sonst.toLong()).toInt()

/** Was die App vom jeweiligen Gerät braucht. */
interface Plattform {
    /** Ordner für die App-Daten (privat, wird nicht geteilt). */
    val datenOrdner: Path

    /** Ordner für vorübergehende Dateien (Teilen, Export). */
    val tempOrdner: Path

    val einstellungen: Einstellungen

    /** "android" oder "ios". */
    val system: String

    /** Versionsname, z. B. "1.2.0". */
    val versionName: String

    /** Fortlaufende Versionsnummer (Android versionCode, iPhone Build-Nummer). */
    val versionNummer: Int

    /** GitHub-Projekt für die Update-Prüfung ("besitzer/projekt"); leer = keine Prüfung. */
    val updateRepo: String

    /** Angehängte Datei für den direkten Download eines Updates (".apk"); null = Release-Seite öffnen. */
    val updateDatei: String?

    /** Wurde die App über eine ältere Version installiert? (Dann einmal "Was ist neu" zeigen.) */
    val istUpdate: Boolean

    /**
     * Wird bei jeder Änderung des laufenden Einsatzes aufgerufen (Benachrichtigung aktualisieren).
     * [erzwingen]: auch senden, wenn sich der Inhalt nicht geändert hat (nach dem Erlauben).
     */
    fun entwurfGeaendert(entwurf: Entwurf?, erzwingen: Boolean = false)

    /** Lädt eine Internetadresse (nur für die Update-Prüfung). Wirft bei Fehlern. */
    suspend fun httpGet(url: String, kopfzeilen: Map<String, String>): HttpAntwort

    /**
     * Anfrage an den eigenen Server (Cloud-Abgleich): [methode] GET, POST, PUT oder DELETE, [inhalt]
     * als JSON. Liefert auch bei Fehlercodes den Text der Antwort; wirft nur, wenn keine Verbindung
     * zustande kommt.
     */
    suspend fun http(methode: String, url: String, kopfzeilen: Map<String, String>, inhalt: String?): HttpAntwort =
        throw UnsupportedOperationException("Auf diesem Gerät ist kein Cloud-Abgleich möglich.")

    /** Kann die App neue Versionen selbst laden und installieren? (Android ja, iPhone nein) */
    val kannUpdateInstallieren: Boolean get() = false

    /**
     * Kann dieses Gerät eigene Updates grundsätzlich ohne Nachfrage installieren?
     * (Android ab Version 12, wenn „Apps installieren“ erlaubt ist – siehe [updateErlaubnisFehlt].)
     */
    val updateStillMoeglich: Boolean get() = false

    /** Fehlt noch die Erlaubnis „Apps installieren“ für diese App? Wird bei jedem Aufruf neu ermittelt. */
    val updateErlaubnisFehlt: Boolean get() = false

    /** Öffnet die Einstellung, in der man der App „Apps installieren“ erlaubt. */
    fun updateErlaubnisOeffnen() {}

    /** Ist die Datei für [update] schon vollständig geladen und geprüft? (Lädt nichts.) */
    suspend fun updateBereit(update: VerfuegbaresUpdate): Boolean = false

    /**
     * Lädt die neue Version (falls noch nicht geschehen) und prüft sie: richtige App, neuer als die
     * installierte, gleiche Signatur, Prüfsumme. [fortschritt] bekommt 0..1 (null = Größe unbekannt).
     * Wirft bei Fehlern, der Text wird angezeigt.
     */
    suspend fun updateLaden(update: VerfuegbaresUpdate, fortschritt: (Float?) -> Unit) {
        throw UnsupportedOperationException("Auf diesem Gerät bitte die Download-Seite benutzen.")
    }

    /**
     * Installiert die geladene Version. [still]: ohne Nachfrage, während die App im Hintergrund ist
     * (nur wenn [updateStillMoeglich] und die Erlaubnis da ist); sonst öffnet sich die Installation
     * des Systems mit Nachfrage. Wirft, wenn die Installation nicht gestartet werden konnte.
     */
    suspend fun updateInstallieren(update: VerfuegbaresUpdate, still: Boolean) {
        throw UnsupportedOperationException("Auf diesem Gerät bitte die Download-Seite benutzen.")
    }

    // ------------------------------------------------------------------ Handy-Funktionen (ab 1.5.0)

    /** Kann das Handy die Anfahrt per GPS messen? */
    val gpsMoeglich: Boolean get() = false

    /** Kann die App die Benachrichtigungen einer Alarm-App mitlesen? (nur Android) */
    val alarmKopplungMoeglich: Boolean get() = false

    /** Hat die App den Benachrichtigungszugriff? Wird bei jedem Aufruf neu ermittelt. */
    val alarmZugriffErlaubt: Boolean get() = false

    /** Öffnet die Einstellung „Benachrichtigungszugriff“ für diese App. */
    fun alarmZugriffOeffnen() {}

    /** Apps, die zuletzt Benachrichtigungen geschickt haben (Auswahl der Alarm-App). */
    fun alarmKandidaten(): List<AlarmApp> = emptyList()

    /** Gibt es ein Widget für den Startbildschirm? (nur Android) */
    val widgetMoeglich: Boolean get() = false

    /** Bittet das Handy, das Widget auf den Startbildschirm zu legen. False, wenn das nicht geht. */
    fun widgetAnheften(): Boolean = false

    /** Wo die automatische Sicherung standardmäßig landet (für die Anzeige). */
    val sicherungStandardOrt: String get() = ""

    /**
     * Schreibt die Sicherung: die aktuelle Datei [name] und eine Monatsfassung [monatsName]
     * (z. B. „Einsatz-App-Sicherung-2026-12.json“). Wirft bei Fehlern.
     */
    suspend fun sicherungSchreiben(inhalt: ByteArray, name: String, monatsName: String) {
        throw UnsupportedOperationException("Automatische Sicherung ist auf diesem Gerät nicht möglich.")
    }

    /** Kann die App Einsätze in den Kalender des Handys eintragen? */
    val kalenderMoeglich: Boolean get() = false

    /** Kalender, in die geschrieben werden darf (nach der Erlaubnis). */
    suspend fun kalenderListe(): List<KalenderInfo> = emptyList()

    /**
     * Trägt einen Termin ein oder ändert ihn. [bisherige] ist die Kennung eines früheren Eintrags
     * desselben Einsatzes (dann wird er geändert statt doppelt angelegt). Liefert die Kennung.
     */
    suspend fun kalenderEintragen(
        kalenderId: String,
        bisherige: String?,
        titel: String,
        ort: String,
        beschreibung: String,
        beginnMillis: Long,
        endeMillis: Long,
    ): String? = null

    suspend fun kalenderEntfernen(eintrag: String) {}

    /** Erinnert nach [nachMinuten] an fehlende Angaben eines gespeicherten Einsatzes. */
    fun erinnerungPlanen(einsatzId: String, titel: String, text: String, nachMinuten: Int) {}

    fun erinnerungEntfernen(einsatzId: String) {}

    /** Plant die Erinnerungen an ablaufende Nachweise; ersetzt alle bisher geplanten. */
    fun fristenPlanen(erinnerungen: List<FristErinnerung>) {}

    /** Eine der [Schalter]-Einstellungen hat sich geändert (z. B. Knöpfe der Benachrichtigung anpassen). */
    fun einstellungenGeaendert() {}
}

class HttpAntwort(val status: Int, val text: String)

/** Eine App, die Benachrichtigungen schickt und als Alarm-App gewählt werden kann. */
data class AlarmApp(val paket: String, val name: String, val zuletzt: Long = 0L)

/** Ein Kalender des Handys, in den Einsätze eingetragen werden können. */
data class KalenderInfo(val id: String, val name: String, val konto: String = "")

/**
 * Schlüssel der Einstellungen für die Handy-Funktionen (ab 1.5.0). Sie stehen in denselben
 * Einstellungen wie alles andere, damit auch Widget, Alarm-Kopplung und GPS-Messung sie lesen können.
 */
object Schalter {
    const val BESATZUNG_MERKEN = "besatzung_merken"
    const val ERINNERUNG = "erinnerung_luecken"

    /** Bis zu welchem Zeitpunkt schon an Fristen erinnert wurde (Millisekunden, nur Android). */
    const val FRISTEN_BIS = "fristen_erinnert_bis"
    const val SPERRE = "sperre_an"
    const val SPERRE_MINUTEN = "sperre_minuten"
    const val GPS = "gps_an"
    const val ALARM = "alarm_an"
    const val ALARM_APPS = "alarm_apps"
    const val ALARM_WOERTER = "alarm_woerter"
    const val ALARM_KANDIDATEN = "alarm_kandidaten"
    const val ALARM_ZULETZT = "alarm_zuletzt"
    const val SICHERUNG = "sicherung_an"
    const val SICHERUNG_ZIEL = "sicherung_ziel"
    const val SICHERUNG_ZIEL_NAME = "sicherung_ziel_name"
    const val SICHERUNG_ZULETZT = "sicherung_zuletzt"
    const val SICHERUNG_FEHLER = "sicherung_fehler"
    const val KALENDER = "kalender_an"
    const val KALENDER_ID = "kalender_id"
    const val KALENDER_NAME = "kalender_name"
    const val KALENDER_EINTRAEGE = "kalender_eintraege"

    /** Aus dem Backup-Passwort abgeleiteter Schlüssel (nie das Passwort selbst). */
    const val BACKUP_SCHLUESSEL = "backup_schluessel"

    /** Was „Konto und alle Daten löschen“ zurücksetzt. */
    val ALLE = listOf(
        BESATZUNG_MERKEN, ERINNERUNG, FRISTEN_BIS, SPERRE, SPERRE_MINUTEN, GPS, ALARM, ALARM_APPS, ALARM_WOERTER,
        ALARM_KANDIDATEN, ALARM_ZULETZT, SICHERUNG, SICHERUNG_ZIEL, SICHERUNG_ZIEL_NAME, SICHERUNG_ZULETZT,
        SICHERUNG_FEHLER, KALENDER, KALENDER_ID, KALENDER_NAME, KALENDER_EINTRAEGE, BACKUP_SCHLUESSEL,
    )
}
