package de.firstresponder.einsatzstatistik.plattform

import de.firstresponder.einsatzstatistik.data.Entwurf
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

    /** Kann „Aktualisieren“ die neue Version selbst laden und installieren? (Android ja, iPhone nein) */
    val kannUpdateInstallieren: Boolean get() = false

    /**
     * Lädt die neue Version von [url] und öffnet die Installation des Systems.
     * [fortschritt] bekommt 0..1 (null = Größe unbekannt). Wirft bei Fehlern, der Text wird angezeigt.
     */
    suspend fun updateInstallieren(url: String, version: String, fortschritt: (Float?) -> Unit) {
        throw UnsupportedOperationException("Auf diesem Gerät bitte die Download-Seite benutzen.")
    }
}

class HttpAntwort(val status: Int, val text: String)
