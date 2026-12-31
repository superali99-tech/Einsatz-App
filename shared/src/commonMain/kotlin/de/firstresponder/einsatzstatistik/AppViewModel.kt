package de.firstresponder.einsatzstatistik

import de.firstresponder.einsatzstatistik.update.restSekunden
import de.firstresponder.einsatzstatistik.data.Checkliste
import de.firstresponder.einsatzstatistik.data.Nachweis
import de.firstresponder.einsatzstatistik.data.Verbrauch
import de.firstresponder.einsatzstatistik.logik.SprachErkennung
import de.firstresponder.einsatzstatistik.logik.spracheErkennen
import de.firstresponder.einsatzstatistik.logik.abgeschlossen
import de.firstresponder.einsatzstatistik.logik.aufgefuellt
import de.firstresponder.einsatzstatistik.logik.fristErinnerungen
import de.firstresponder.einsatzstatistik.logik.offeneDienstListen
import de.firstresponder.einsatzstatistik.logik.mitAlarmVonGestern
import de.firstresponder.einsatzstatistik.logik.datumAus
import de.firstresponder.einsatzstatistik.data.Ziele
import de.firstresponder.einsatzstatistik.logik.erfolge
import de.firstresponder.einsatzstatistik.logik.neueErfolge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.firstresponder.einsatzstatistik.bericht.Bericht
import de.firstresponder.einsatzstatistik.bericht.BerichtZeitraum
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Dienst
import de.firstresponder.einsatzstatistik.data.Einladung
import de.firstresponder.einsatzstatistik.data.EinladungsCode
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.EinsatzPaket
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.GpsStand
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.Konto
import de.firstresponder.einsatzstatistik.data.KontoRegeln
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.plattform.DATEISYSTEM
import de.firstresponder.einsatzstatistik.data.Rechtliches
import de.firstresponder.einsatzstatistik.data.Schreiber
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.data.enthaeltWert
import de.firstresponder.einsatzstatistik.data.gleichWie
import de.firstresponder.einsatzstatistik.excel.ExcelExport
import de.firstresponder.einsatzstatistik.excel.ExcelImport
import de.firstresponder.einsatzstatistik.excel.ImportPaket
import de.firstresponder.einsatzstatistik.logik.AlarmErkennung
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
import de.firstresponder.einsatzstatistik.logik.EinsatzFilter
import de.firstresponder.einsatzstatistik.logik.Sortierung
import de.firstresponder.einsatzstatistik.logik.alarmErkennen
import de.firstresponder.einsatzstatistik.logik.anwenden
import de.firstresponder.einsatzstatistik.logik.datenPruefen
import de.firstresponder.einsatzstatistik.logik.datumDeutsch
import de.firstresponder.einsatzstatistik.logik.doppelteIds
import de.firstresponder.einsatzstatistik.logik.einsatzSchluessel
import de.firstresponder.einsatzstatistik.logik.inPapierkorb
import de.firstresponder.einsatzstatistik.logik.kopieVon
import de.firstresponder.einsatzstatistik.logik.papierkorbAufraeumen
import de.firstresponder.einsatzstatistik.logik.plusTage
import de.firstresponder.einsatzstatistik.logik.schreibweisenAngleichen
import de.firstresponder.einsatzstatistik.logik.unbekannteAufnehmen
import de.firstresponder.einsatzstatistik.logik.vorlageAus
import de.firstresponder.einsatzstatistik.logik.vorlageLeer
import de.firstresponder.einsatzstatistik.logik.zeitAus
import de.firstresponder.einsatzstatistik.logik.zurueckholen
import de.firstresponder.einsatzstatistik.sicherheit.FalschesPasswort
import de.firstresponder.einsatzstatistik.sicherheit.Verschluesselung
import de.firstresponder.einsatzstatistik.logik.SICHERUNG_DATEI
import de.firstresponder.einsatzstatistik.logik.aktionAnwenden
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.alsIsoMinute
import de.firstresponder.einsatzstatistik.logik.alsText
import de.firstresponder.einsatzstatistik.logik.dauerMin
import de.firstresponder.einsatzstatistik.logik.dauerText
import de.firstresponder.einsatzstatistik.logik.fehlendeAngaben
import de.firstresponder.einsatzstatistik.logik.gpsKilometer
import de.firstresponder.einsatzstatistik.logik.einsatzJetzt
import de.firstresponder.einsatzstatistik.logik.erinnerungInMinuten
import de.firstresponder.einsatzstatistik.logik.erinnerungNoetig
import de.firstresponder.einsatzstatistik.logik.erinnerungText
import de.firstresponder.einsatzstatistik.logik.erinnerungTitel
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.inZeitspanne
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.kalenderTermin
import de.firstresponder.einsatzstatistik.logik.minutenIndex
import de.firstresponder.einsatzstatistik.logik.neujahr
import de.firstresponder.einsatzstatistik.logik.sicherungMonatsName
import de.firstresponder.einsatzstatistik.logik.vorbelegung
import de.firstresponder.einsatzstatistik.logik.zeitpunktAus
import de.firstresponder.einsatzstatistik.logik.zeitpunktText
import de.firstresponder.einsatzstatistik.logik.zuordnungLesen
import de.firstresponder.einsatzstatistik.logik.zuordnungText
import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.logik.jetztZeit
import de.firstresponder.einsatzstatistik.logik.naechsteEinsatznummer
import de.firstresponder.einsatzstatistik.logik.nachZeit
import de.firstresponder.einsatzstatistik.plattform.AlarmApp
import de.firstresponder.einsatzstatistik.plattform.Ausgabe
import de.firstresponder.einsatzstatistik.plattform.Eingabe
import de.firstresponder.einsatzstatistik.plattform.KalenderInfo
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.plattform.Schalter
import de.firstresponder.einsatzstatistik.plattform.Sperre
import de.firstresponder.einsatzstatistik.plattform.TeilDatei
import de.firstresponder.einsatzstatistik.plattform.Teilen
import de.firstresponder.einsatzstatistik.plattform.ganzzahl
import de.firstresponder.einsatzstatistik.plattform.setzen
import de.firstresponder.einsatzstatistik.update.Aktualisierung
import de.firstresponder.einsatzstatistik.update.Pruefergebnis
import de.firstresponder.einsatzstatistik.update.UpdateSchluessel
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

enum class Darstellung(val schluessel: String, val titel: String) {
    DUNKEL("dunkel", "Dunkel"),
    HELL("hell", "Hell"),
    SYSTEM("system", "System"),
}

/** Vorschau eines Imports, die der Nutzer bestätigen muss. */
sealed interface ImportVorschau {
    data class Excel(
        val paket: ImportPaket,
        val neueEinsaetze: List<Einsatz>,
        val doppelte: Int,
        /** Stammdaten der Datei plus Werte, die in den neuen Einsätzen verwendet werden. */
        val listen: Map<ListenTyp, List<String>>,
        val stichworte: List<Stichwort>,
        val neueListenEintraege: Int,
        val neuePersonen: Int,
        val neueStichworte: Int,
        /** Dienste aus der Datei, die es hier noch nicht gibt (gleicher Beginn = vorhanden). */
        val neueDienste: List<Dienst> = emptyList(),
        /** Einsätze von Kollegen statt Excel-Datei: wer sie geschickt hat. */
        val von: String? = null,
    ) : ImportVorschau

    data class Backup(val daten: AppDaten, val zeitpunkt: Long?) : ImportVorschau
}

/** Meldung mit Knopf, z. B. „Einsatz gelöscht · Rückgängig“. */
class AktionsMeldung(val text: String, val knopf: String, val aktion: () -> Unit)

/** Eine verschlüsselte Datei wartet auf ihr Passwort. */
data class PasswortAbfrage(val text: String, val fehler: String? = null)

/** Akzentfarbe der App (nur die Hauptfarbe ändert sich). */
enum class Akzent(val schluessel: String, val titel: String) {
    TUERKIS("tuerkis", "Türkis"),
    ROT("rot", "Rot"),
    BLAU("blau", "Blau"),
    GRUEN("gruen", "Grün"),
    ORANGE("orange", "Orange"),
    LILA("lila", "Lila"),
    ;

    companion object {
        fun aus(s: String): Akzent = entries.firstOrNull { it.schluessel == s } ?: TUERKIS
    }
}

/** Schriftgröße in der App, zusätzlich zur Einstellung des Handys. */
enum class Schriftgroesse(val schluessel: String, val titel: String, val faktor: Float) {
    NORMAL("normal", "Normal", 1f),
    GROSS("gross", "Groß", 1.15f),
    SEHR_GROSS("sehr_gross", "Sehr groß", 1.3f),
    ;

    companion object {
        fun aus(s: String): Schriftgroesse = entries.firstOrNull { it.schluessel == s } ?: NORMAL
    }
}

/** Nachtdienst-Modus: schwarzer Bildschirm mit gedämpftem Rot. */
enum class Nachtmodus(val schluessel: String, val titel: String) {
    AUS("aus", "Aus"),
    AUTO("auto", "Automatisch"),
    AN("an", "An"),
    ;

    companion object {
        fun aus(s: String): Nachtmodus = entries.firstOrNull { it.schluessel == s } ?: AUS
    }
}

/** Seiten über den Bereichen, die nur Daten zeigen und keinen eigenen Zustand brauchen. */
enum class ExtraSeite { ERFOLGE, BILD, CHECKLISTEN, MATERIAL, FRISTEN }

/** Unterseiten von „Mehr“ – je eine Kachel in der Übersicht. */
enum class MehrSeite { PROFIL, KOLLEGEN, DIENST, BERICHTE, EINSATZ, HANDY, DATEN, CLOUD, AUSSEHEN, SICHERHEIT, UPDATES, HILFE }

/** Karten auf den Unterseiten von „Mehr“; die Funktionssuche springt direkt zu ihnen. */
enum class MehrKarte(val seite: MehrSeite) {
    PROFIL(MehrSeite.PROFIL),
    KOLLEGEN(MehrSeite.KOLLEGEN),
    DIENSTE(MehrSeite.DIENST), AUSRUESTUNG(MehrSeite.DIENST), NACHWEISE(MehrSeite.DIENST),
    WEITERGEBEN(MehrSeite.BERICHTE), RUECKBLICK(MehrSeite.BERICHTE),
    ERFASSEN(MehrSeite.EINSATZ), BENACHRICHTIGUNG(MehrSeite.EINSATZ), SCHNELLSTART(MehrSeite.EINSATZ),
    ALARM(MehrSeite.HANDY), GPS(MehrSeite.HANDY), KALENDER(MehrSeite.HANDY),
    AUSTAUSCH(MehrSeite.DATEN), SICHERUNG(MehrSeite.DATEN), PFLEGE(MehrSeite.DATEN),
    HELL_DUNKEL(MehrSeite.AUSSEHEN), FARBE(MehrSeite.AUSSEHEN), GROESSE(MehrSeite.AUSSEHEN),
    SPERRE(MehrSeite.SICHERHEIT), RECHTLICHES(MehrSeite.SICHERHEIT),
    UPDATES(MehrSeite.UPDATES),
    HINWEISE(MehrSeite.HILFE), UEBER(MehrSeite.HILFE), QUELLEN(MehrSeite.HILFE),
}

/** Womit eine neue Liste beginnt. */
enum class ListenStart { LEER, VORLAGE }

/** Seiten zu Datenschutz und Recht; sie öffnen sich über allem anderen. */
enum class RechtsSeite(val titel: String) {
    DATENSCHUTZ("Datenschutzerklärung"),
    NUTZUNG("Nutzungsbedingungen"),
    LIZENZEN("Open-Source-Lizenzen"),
}

class AppViewModel(private val plattform: Plattform) : ViewModel() {

    private val speicher = Speicher(plattform.datenOrdner)
    private val prefs = plattform.einstellungen

    /** Der Entwurf gehört dem ganzen Prozess, damit auch die Benachrichtigungs-Knöpfe ihn ändern können. */
    private val ablage = Entwuerfe.ablage(plattform)

    val versionName: String get() = plattform.versionName
    val system: String get() = plattform.system

    private val _daten = MutableStateFlow(AppDaten())
    val daten: StateFlow<AppDaten> = _daten.asStateFlow()

    var geladen by mutableStateOf(false)
        private set

    private val _meldungen = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val meldungen: SharedFlow<String> = _meldungen

    /** Cloud-Abgleich und KI-Zugang (nur wenn unter „Cloud & KI“ verbunden). */
    val cloud = CloudSteuerung(
        plattform = plattform,
        scope = viewModelScope,
        daten = { _daten.value },
        aendern = { f -> aendern(vomServer = true, transform = f) },
        meldung = { meldung(it) },
        bereit = { geladen },
    )

    var darstellung by mutableStateOf(
        Darstellung.entries.firstOrNull { it.schluessel == prefs.text(P_DARSTELLUNG, "") }
            ?: Darstellung.DUNKEL
    )
        private set

    // ------------------------------------------------------------ Konto (nur auf diesem Handy)

    var konto by mutableStateOf(Konto.ausJson(prefs.text(P_KONTO, "")))
        private set
    var angemeldet by mutableStateOf(konto != null && prefs.wahr(P_ANGEMELDET, false))
        private set

    /** Der zuletzt "gesendete" Code – er wird in der App angezeigt, nicht per SMS verschickt. */
    var angezeigterCode by mutableStateOf<String?>(null)
        private set
    private var codeFuerTelefon: String? = null

    /** Erster Start ohne gespeicherte Daten: nach der Registrierung die Liste wählen. */
    var listeWaehlen by mutableStateOf(false)
        private set
    private var ersterStart = false

    /** Empfangene Einladung, die bestätigt werden muss. */
    var einladungVorschau by mutableStateOf<Einladung?>(null)
        private set

    // ------------------------------------------------------------ Einsatz-Editor

    val entwurf: Einsatz? get() = ablage.zustand?.einsatz
    val entwurfIstNeu: Boolean get() = ablage.zustand?.neu == true

    /** Einsatz findet gerade statt (Benachrichtigung aktiv, darf im Hintergrund warten). */
    val entwurfLaeuft: Boolean get() = ablage.zustand?.laufend == true

    /** GPS-Messung des laufenden Einsatzes (Kilometer, Ort und Straße als Vorschlag). */
    val entwurfGps: GpsStand? get() = ablage.zustand?.gps

    /** Formular sichtbar? Ein laufender Einsatz kann geparkt werden, während man die App nutzt. */
    var editorSichtbar by mutableStateOf(false)
        private set
    private var editorGewuenscht = false
    private var entwurfStart: Einsatz? = null
    var entwurfWiederhergestellt by mutableStateOf(false)
        private set

    /** Hinweis "Erst den laufenden Einsatz abschließen". */
    var laufendHinweis by mutableStateOf(false)
        private set

    var importVorschau by mutableStateOf<ImportVorschau?>(null)
        private set
    var arbeitet by mutableStateOf(false)
        private set

    fun meldung(text: String) {
        _meldungen.tryEmit(text)
    }

    private val _aktionsMeldungen = MutableSharedFlow<AktionsMeldung>(extraBufferCapacity = 4)

    /** Meldungen mit Knopf (z. B. „Rückgängig“) – die Oberfläche zeigt sie etwas länger. */
    val aktionsMeldungen: SharedFlow<AktionsMeldung> = _aktionsMeldungen

    private fun meldung(text: String, knopf: String, aktion: () -> Unit) {
        _aktionsMeldungen.tryEmit(AktionsMeldung(text, knopf, aktion))
    }

    fun darstellungSetzen(d: Darstellung) {
        darstellung = d
        prefs.setzen(P_DARSTELLUNG to d.schluessel)
    }

    // ------------------------------------------------------------ Registrieren & Anmelden

    /** "Code senden": erzeugt einen sechsstelligen Code und zeigt ihn in der App an. */
    fun codeSenden(telefon: String): String? {
        KontoRegeln.telefonPruefen(telefon)?.let { return it }
        codeFuerTelefon = KontoRegeln.telefonNormal(telefon)
        angezeigterCode = KontoRegeln.neuerCode()
        return null
    }

    fun codeAusblenden() {
        angezeigterCode = null
    }

    private fun codePruefen(telefon: String, code: String): String? {
        val erwartet = angezeigterCode
        return when {
            erwartet == null || codeFuerTelefon != KontoRegeln.telefonNormal(telefon) ->
                "Bitte zuerst auf „Code senden“ tippen."
            code.filter { it.isDigit() } != erwartet -> "Der Code stimmt nicht. Bitte noch einmal eingeben."
            else -> null
        }
    }

    /** Prüft die Angaben ohne Code (vor "Code senden"), auch die Zustimmung zu Datenschutz und Bedingungen. */
    fun registrierungPruefen(vorname: String, nachname: String, email: String, telefon: String, zugestimmt: Boolean): String? =
        KontoRegeln.namePruefen(vorname, "Vornamen")
            ?: KontoRegeln.namePruefen(nachname, "Nachnamen")
            ?: KontoRegeln.emailPruefen(email)
            ?: KontoRegeln.telefonPruefen(telefon)
            ?: if (zugestimmt) null else ZUSTIMMUNG_FEHLT

    /** Registrieren mit dem angezeigten Code. Rückgabe: Fehlermeldung oder null. */
    fun registrieren(vorname: String, nachname: String, email: String, telefon: String, code: String, zugestimmt: Boolean): String? {
        registrierungPruefen(vorname, nachname, email, telefon, zugestimmt)?.let { return it }
        codePruefen(telefon, code)?.let { return it }
        val jetzt = jetztMillis()
        val k = Konto(
            vorname.trim(), nachname.trim(), email.trim(), telefon.trim(), jetzt,
            rechtsstand = Rechtliches.STAND,
            zugestimmt = jetzt,
        )
        konto = k
        angemeldet = true
        angezeigterCode = null
        prefs.setzen(P_KONTO to k.alsJson(), P_ANGEMELDET to true)
        if (ersterStart) listeWaehlen = true
        meldung("Willkommen, ${k.vorname}!")
        return null
    }

    /** Anmelden mit Telefonnummer und angezeigtem Code. */
    fun anmelden(telefon: String, code: String): String? {
        val k = konto ?: return "Auf diesem Handy ist noch niemand registriert. Bitte zuerst registrieren."
        KontoRegeln.telefonPruefen(telefon)?.let { return it }
        if (!KontoRegeln.telefonGleich(k.telefon, telefon)) {
            return "Diese Telefonnummer ist auf diesem Handy nicht registriert."
        }
        codePruefen(telefon, code)?.let { return it }
        angemeldet = true
        angezeigterCode = null
        prefs.setzen(P_ANGEMELDET to true)
        if (ersterStart) listeWaehlen = true
        meldung("Hallo ${k.vorname}, schön dass du da bist!")
        return null
    }

    /** Ist die Nummer hier registriert? (Für den Hinweis vor "Code senden".) */
    fun telefonBekannt(telefon: String): Boolean = konto?.let { KontoRegeln.telefonGleich(it.telefon, telefon) } == true

    fun abmelden() {
        angemeldet = false
        angezeigterCode = null
        prefs.setzen(P_ANGEMELDET to false)
    }

    fun profilSpeichern(vorname: String, nachname: String, email: String): String? {
        val k = konto ?: return null
        KontoRegeln.namePruefen(vorname, "Vornamen")?.let { return it }
        KontoRegeln.namePruefen(nachname, "Nachnamen")?.let { return it }
        KontoRegeln.emailPruefen(email)?.let { return it }
        val neu = k.copy(vorname = vorname.trim(), nachname = nachname.trim(), email = email.trim())
        konto = neu
        prefs.setzen(P_KONTO to neu.alsJson())
        meldung("Profil gespeichert")
        return null
    }

    // ------------------------------------------------------------ Datenschutz & Rechtliches

    /** Geöffnete Seite (Datenschutz, Nutzungsbedingungen, Lizenzen) oder null. */
    var rechtsSeite by mutableStateOf<RechtsSeite?>(null)
        private set

    fun rechtsSeiteOeffnen(s: RechtsSeite) {
        rechtsSeite = s
    }

    fun rechtsSeiteSchliessen() {
        rechtsSeite = null
    }

    /** GitHub-Projekt der App (Kontakt in den Rechtstexten). */
    val projekt: String get() = plattform.updateRepo

    /** Angemeldet, aber dem aktuellen Stand der Texte noch nicht zugestimmt (z. B. nach einem Update). */
    val zustimmungNoetig: Boolean
        get() = angemeldet && konto.let { it != null && it.rechtsstand != Rechtliches.STAND }

    /** Einer älteren Fassung wurde schon zugestimmt – die Texte sind also nur ergänzt. */
    val zustimmungErneut: Boolean
        get() = konto?.rechtsstand?.isNotBlank() == true

    fun zustimmen() {
        val k = konto ?: return
        val neu = k.copy(rechtsstand = Rechtliches.STAND, zugestimmt = jetztMillis())
        konto = neu
        prefs.setzen(P_KONTO to neu.alsJson())
    }

    /**
     * „Konto und alle Daten löschen“: Konto, Einsätze, Listen, laufender Einsatz, vorbereitete Dateien
     * und Einstellungen verschwinden von diesem Handy – danach ist die App wie neu installiert.
     */
    fun allesLoeschen() {
        // Zuerst den Abgleich beenden, damit das Löschen hier nicht auf den Server übertragen wird.
        cloud.allesLoeschen()
        ablage.setzen(null)
        editorSichtbar = false
        laufendHinweis = false
        importVorschau = null
        einladungVorschau = null
        einladungsCodeDialog = null
        _daten.value = AppDaten.mitVorgaben()
        val temp = plattform.tempOrdner
        Schreiber.ausfuehren(fehler = { ex -> meldung("Löschen fehlgeschlagen: ${ex.message}") }) {
            speicher.allesLoeschen()
            listOf("teilen", "export", "update").forEach { DATEISYSTEM.deleteRecursively(temp / it, mustExist = false) }
        }
        prefs.setzen(GELOESCHTE_EINSTELLUNGEN.associateWith { null })
        handyFunktionenZuruecksetzen()
        konto = null
        angemeldet = false
        angezeigterCode = null
        codeFuerTelefon = null
        ersterStart = true
        listeWaehlen = false
        update = null
        updateDialogOffen = false
        updateStatus = null
        updateZuletztGeprueft = 0L
        updateAusgeblendet = null
        automatischeUpdates = true
        updateBereit = false
        updateFehler = null
        updateWirdInstalliert = false
        updateStillGescheitert = false
        nachLadenInstallieren = false
        bereitGezeigt = null
        ladeFehler = null
        stillWarten?.cancel()
        darstellung = Darstellung.DUNKEL
        akzent = Akzent.TUERKIS
        schrift = Schriftgroesse.NORMAL
        nachtmodus = Nachtmodus.AUS
        nachtVon = NACHT_VON
        nachtBis = NACHT_BIS
        bunteKarten = true
        grosseKnoepfe = false
        festlichAus = ""
        sortierung = Sortierung.NEUESTE
        listenFilter = EinsatzFilter()
        statistikFilter = EinsatzFilter()
        backupPasswortAn = false
        passwortAbfrage = null
        alarmTextDialog = null
        spracheOffen = false
        fristenPlanen()
        cockpitOffen = false
        papierkorbOffen = false
        datenCheckOffen = false
        extraSeite = null
        cloudSeiteOffen = false
        mehrUebersicht()
        rechtsSeite = null
        meldung("Alle Daten wurden von diesem Handy gelöscht")
    }

    // ------------------------------------------------------------ Eigene Liste & Einladungen

    /** Erste Liste anlegen: leer oder mit den Vorgaben der Excel-Vorlage. */
    fun listeStarten(start: ListenStart) {
        val vorlage = AppDaten.mitVorgaben()
        aendern { d ->
            when (start) {
                ListenStart.LEER -> d.copy(listen = ListenTyp.entries.associateWith { emptyList() }, besatzung = emptyList(), stichworte = emptyList())
                ListenStart.VORLAGE -> d.copy(listen = vorlage.listen, stichworte = vorlage.stichworte)
            }
        }
        ersterStart = false
        listeWaehlen = false
        meldung(if (start == ListenStart.LEER) "Deine leere Liste ist bereit" else "Deine Liste mit Vorlage ist bereit")
    }

    /** Einladungscode für die eigenen Stammdaten – niemals Einsätze oder Dienste. */
    fun einladungsCode(mitBesatzung: Boolean): String =
        EinladungsCode.erstellen(konto?.name.orEmpty(), _daten.value, mitBesatzung)

    /** Nachricht zum Teilen oder Kopieren: kurze Anleitung, darunter der Einladungscode. */
    fun einladungsNachricht(mitBesatzung: Boolean): String {
        val von = konto?.vorname?.let { " von $it" }.orEmpty()
        val link = if (plattform.updateRepo.isNotBlank()) {
            " – hier gibt es sie: ${Aktualisierung.ordnerSeite(plattform.updateRepo)}"
        } else {
            ""
        }
        return "Einladung$von zur Einsatz-App (First Responder · Einsatzstatistik).\n" +
            "1. App installieren$link\n" +
            "2. Registrieren – die App zeigt dir dabei einen Bestätigungscode.\n" +
            "3. Diese Nachricht kopieren und in der App bei „Einladungscode eingeben“ einfügen. " +
            "Dann hast du dieselben Fahrzeuge, Orte, Krankenhäuser und Stichwörter.\n" +
            "Einsätze werden nicht geteilt – die bleiben bei jedem auf dem eigenen Handy.\n\n" +
            "Einladungscode:\n" + einladungsCode(mitBesatzung)
    }

    /** Dialog „Einladungscode eingeben“: null = zu, sonst der vorbelegte Text. */
    var einladungsCodeDialog by mutableStateOf<String?>(null)
        private set

    fun einladungsCodeOeffnen(text: String = "") {
        einladungsCodeDialog = text
    }

    fun einladungsCodeSchliessen() {
        einladungsCodeDialog = null
    }

    /** Sucht im Text (Code allein oder ganze Nachricht) einen Einladungscode. */
    fun einladungsCodeLesen(text: String): EinladungsCode.Ergebnis = EinladungsCode.lesen(text)

    /** Code erkannt: weiter zur Vorschau, dort wird ergänzt oder ersetzt. Liefert false ohne gültigen Code. */
    fun einladungsCodeUebernehmen(text: String): Boolean {
        val r = EinladungsCode.lesen(text) as? EinladungsCode.Ergebnis.Gelesen ?: return false
        einladungsCodeDialog = null
        einladungVorschau = r.einladung
        return true
    }

    /**
     * Text, der per „Teilen“ an die App geschickt wurde (Android): Eine Einladung öffnet die Vorschau
     * (ein kaputter Code den Dialog mit Hinweis), alles andere „Alarmtext einfügen“.
     * Der Text selbst wird nicht gespeichert.
     */
    fun textEmpfangen(text: String) {
        when (val r = EinladungsCode.lesen(text)) {
            is EinladungsCode.Ergebnis.Gelesen -> einladungVorschau = r.einladung
            is EinladungsCode.Ergebnis.Fehler ->
                if (text.contains("Einladungscode", ignoreCase = true)) {
                    einladungsCodeDialog = text
                } else {
                    alarmTextOeffnen(text.take(ALARMTEXT_HOECHSTENS_ZEICHEN))
                }
            EinladungsCode.Ergebnis.KeinCode -> alarmTextOeffnen(text.take(ALARMTEXT_HOECHSTENS_ZEICHEN))
        }
    }

    fun einladungUebernehmen(ersetzen: Boolean) {
        val e = einladungVorschau ?: return
        aendern { d -> if (ersetzen) Einladung.ersetzen(d, e.daten) else Einladung.zusammenfuehren(d, e.daten) }
        einladungVorschau = null
        ersterStart = false
        listeWaehlen = false
        meldung(if (e.von.isNotBlank()) "Liste von ${e.von} übernommen" else "Einladung übernommen")
    }

    fun einladungVerwerfen() {
        einladungVorschau = null
    }

    /** Datei, die von außen geöffnet wurde (z. B. aus WhatsApp): Einladung, Backup oder Excel. */
    fun dateiEmpfangen(eingabe: Eingabe) = dateiPruefen(eingabe)

    // ------------------------------------------------------------ Updates & Neuigkeiten

    /** Gefundene neuere Version (bleibt bis zum Update gespeichert). */
    var update by mutableStateOf(
        prefs.text(P_UPDATE, "").takeIf { it.isNotEmpty() }?.let { Aktualisierung.ausGespeichert(it) }
            ?.takeIf { Aktualisierung.istNeuer(it.version, plattform.versionName) }
    )
        private set
    var updateDialogOffen by mutableStateOf(false)
        private set
    var updateSucht by mutableStateOf(false)
        private set
    var updateStatus by mutableStateOf<String?>(null)
        private set
    var updateZuletztGeprueft by mutableStateOf(prefs.zahl(P_GEPRUEFT, 0L))
        private set

    /**
     * Android: neue Versionen selbst laden und installieren. iPhone: nur nachsehen.
     * (Dieselbe Einstellung wie früher „Automatisch nachsehen“.)
     */
    var automatischeUpdates by mutableStateOf(prefs.wahr(P_AUTOMATISCH, true))
        private set

    /** Version, deren Hinweis-Banner weggetippt wurde. */
    var updateAusgeblendet by mutableStateOf(prefs.text(P_AUSGEBLENDET, "").ifEmpty { null })
        private set
    var neuigkeitenZeigen by mutableStateOf(false)
        private set

    /** Die neue Version wird gerade geladen (Android). */
    var updateLaedt by mutableStateOf(false)
        private set

    /** Fortschritt beim Laden, 0..1; null = noch unbekannt. */
    var updateFortschritt by mutableStateOf<Float?>(null)
        private set

    /** Geschätzte Restzeit beim Laden in Sekunden; null = noch nicht abzuschätzen. */
    var updateRestSekunden by mutableStateOf<Int?>(null)
        private set

    /** Das Fenster mit dem Update-Balken ist offen (nach „Aktualisieren“). */
    var updateBalkenOffen by mutableStateOf(false)
        private set

    fun updateBalkenSchliessen() {
        updateBalkenOffen = false
    }

    /** Die neue Version ist geladen, geprüft und kann installiert werden (Android). */
    var updateBereit by mutableStateOf(false)
        private set

    /** Warum Laden oder Installieren zuletzt nicht geklappt hat. */
    var updateFehler by mutableStateOf<String?>(null)
        private set

    /** Android: Der App fehlt noch die Erlaubnis „Apps installieren“. */
    var updateErlaubnisFehlt by mutableStateOf(plattform.kannUpdateInstallieren && plattform.updateErlaubnisFehlt)
        private set

    /** Die Installation ohne Nachfrage wurde eben gestartet (kurz nach dem Verlassen der App). */
    var updateWirdInstalliert by mutableStateOf(false)
        private set

    /**
     * Die Installation ohne Nachfrage hat für diese Version nicht geklappt (die alte Version läuft
     * noch) – dann fragt die App, statt es noch einmal still zu versuchen.
     */
    var updateStillGescheitert by mutableStateOf(false)
        private set

    /**
     * Lädt „Aktualisieren“ die neue Version direkt in der App (Android mit APK)?
     * Sonst öffnet „Aktualisieren“ die Download-Seite im Browser (iPhone).
     */
    val updateDirekt: Boolean get() = plattform.kannUpdateInstallieren && update?.download != null

    /** Kommt die neue Version von selbst, sobald man die App verlässt? (Android 12+, erlaubt, eingeschaltet) */
    val updateOhneNachfrage: Boolean
        get() = updateDirekt && automatischeUpdates && plattform.updateStillMoeglich && !updateErlaubnisFehlt &&
            !updateStillGescheitert

    /** Hinweis „Einmal erlauben“ zeigen? Danach kommen Updates ohne Nachfrage (Android 12+). */
    val updateErlaubnisZeigen: Boolean
        get() = plattform.kannUpdateInstallieren && plattform.updateStillMoeglich && automatischeUpdates && updateErlaubnisFehlt

    private var appSichtbar = false

    /** Die App hat selbst eine Seite des Systems geöffnet (Installation, Einstellungen). */
    private var externOffen = false

    /** Nach dem Laden gleich installieren: „Aktualisieren“ wurde getippt. */
    private var nachLadenInstallieren = false
    private var bereitWirdGeprueft = false

    /** Version und Zeitpunkt des letzten fehlgeschlagenen Downloads (nicht ständig neu versuchen). */
    private var ladeFehler: Pair<String, Long>? = null

    /** Für diese Version wurde „Version … ist bereit“ in dieser Sitzung schon gezeigt. */
    private var bereitGezeigt: String? = null

    /** Wartet nach dem Start der stillen Installation, ob die neue Version kommt. */
    private var stillWarten: Job? = null

    /**
     * Gerade passiert etwas, das ein Neustart der App stören würde: ein Einsatz läuft oder ist
     * offen, ein Import wartet, eine Datei wird geschrieben, ein Code wird angezeigt …
     */
    private val beschaeftigt: Boolean
        get() = entwurf != null || editorSichtbar || importVorschau != null || einladungVorschau != null ||
            einladungsCodeDialog != null || arbeitet || angezeigterCode != null

    /** Die App ist zu sehen (Android: onStart, iPhone: im Vordergrund). */
    fun appSichtbar() {
        appSichtbar = true
        externOffen = false
        sperrePruefen()
        handyStandAuffrischen()
        updateErlaubnisFehlt = plattform.kannUpdateInstallieren && plattform.updateErlaubnisFehlt
        stillPruefen()
        updateAutomatischPruefen()
        bereitPruefen()
        cloud.sichtbar()
    }

    /**
     * Die App ist nicht mehr zu sehen (Android: onStop). Ein geladenes Update wird jetzt ohne
     * Nachfrage installiert – nie während eines Einsatzes. [extern]: Die App hat selbst eine andere
     * Seite geöffnet (Datei wählen, Teilen, Link); man kommt gleich zurück, also nicht installieren.
     */
    fun appVerlassen(extern: Boolean = false) {
        appSichtbar = false
        if (extern || externOffen) return
        if (sperreAn && !gesperrt) verlassenUm = jetztMillis()
        stillInstallieren()
        cloud.verlassen()
    }

    /** Beim Öffnen der App: höchstens einmal pro Stunde still nachsehen. */
    fun updateAutomatischPruefen() {
        if (!automatischeUpdates) return
        if (jetztMillis() - updateZuletztGeprueft < PRUEF_ABSTAND_MS) return
        updatePruefen(still = true)
    }

    fun updatePruefen(still: Boolean = false) {
        if (updateSucht) return
        updateSucht = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                Aktualisierung.abrufen(plattform.updateRepo, plattform.versionName, plattform.system, plattform.updateDatei) { url, kopf ->
                    plattform.httpGet(url, kopf)
                }
            }
            updateSucht = false
            val jetzt = jetztMillis()
            when (r) {
                is Pruefergebnis.Neu -> {
                    if (update?.version != r.update.version) {
                        updateBereit = false
                        updateFehler = null
                        updateWirdInstalliert = false
                        updateStillGescheitert = false
                    }
                    update = r.update
                    updateZuletztGeprueft = jetzt
                    prefs.setzen(P_UPDATE to Aktualisierung.alsJson(r.update), P_GEPRUEFT to jetzt)
                    updateStatus = "Version ${r.update.version} ist verfügbar."
                    if (!still) updateDialogOffen = true
                    bereitPruefen()
                }
                Pruefergebnis.Aktuell -> {
                    update = null
                    updateBereit = false
                    updateFehler = null
                    updateZuletztGeprueft = jetzt
                    prefs.setzen(P_UPDATE to null, P_GEPRUEFT to jetzt)
                    updateStatus = "Du hast die neueste Version."
                    if (!still) meldung("Du hast die neueste Version")
                }
                is Pruefergebnis.Fehler -> {
                    updateStatus = r.text
                    if (!still) meldung(r.text)
                }
            }
        }
    }

    fun automatischeUpdatesSetzen(an: Boolean) {
        automatischeUpdates = an
        prefs.setzen(P_AUTOMATISCH to an)
        if (an) {
            updateAutomatischPruefen()
            bereitPruefen()
        }
    }

    fun updateAnsehen() {
        when {
            update == null -> Unit
            updateLaedt -> updateBalkenOffen = true
            else -> updateDialogOffen = true
        }
    }

    /** Android: Einstellung „Apps installieren“ öffnen – danach kommen Updates ohne Nachfrage. */
    fun updateErlaubnisOeffnen() {
        externOffen = true
        plattform.updateErlaubnisOeffnen()
    }

    /**
     * „Aktualisieren“ / „Jetzt installieren“ (Android): die neue Version laden, falls nötig, und die
     * Installation von Android öffnen (dort einmal bestätigen, danach „Öffnen“).
     */
    fun aktualisieren() {
        val u = update ?: return
        if (!updateDirekt) return
        updateDialogOffen = false
        when {
            updateBereit -> mitNachfrageInstallieren(u)
            updateLaedt -> {
                nachLadenInstallieren = true
                updateBalkenOffen = true
            }
            else -> {
                nachLadenInstallieren = true
                updateBalkenOffen = true
                laden(u)
            }
        }
    }

    /** Liegt die neue Version schon geladen bereit? Sonst – wenn eingeschaltet – im Hintergrund laden. */
    private fun bereitPruefen() {
        val u = update ?: return
        if (!updateDirekt || updateLaedt || bereitWirdGeprueft) return
        if (updateBereit) {
            dialogPruefen()
            return
        }
        bereitWirdGeprueft = true
        viewModelScope.launch {
            val bereit = try {
                plattform.updateBereit(u)
            } catch (ex: CancellationException) {
                throw ex
            } catch (_: Exception) {
                false
            }
            bereitWirdGeprueft = false
            if (update?.version != u.version || updateLaedt) return@launch
            updateBereit = bereit
            val f = ladeFehler
            when {
                bereit -> if (appSichtbar) dialogPruefen() else stillInstallieren()
                !automatischeUpdates -> Unit
                // Nach einem Fehler höchstens einmal pro Stunde neu versuchen (z. B. ohne Internet).
                f != null && f.first == u.version && jetztMillis() - f.second < PRUEF_ABSTAND_MS -> Unit
                else -> laden(u)
            }
        }
    }

    /** Lädt die neue Version – der Balken zeigt, wie weit sie ist. */
    private fun laden(u: VerfuegbaresUpdate) {
        if (updateLaedt) return
        updateLaedt = true
        updateFortschritt = null
        updateRestSekunden = null
        updateFehler = null
        var beginn = 0L
        viewModelScope.launch {
            val fehler = try {
                plattform.updateLaden(u) { f ->
                    viewModelScope.launch {
                        val jetzt = jetztMillis()
                        if (beginn == 0L) beginn = jetzt
                        updateFortschritt = f
                        updateRestSekunden = f?.let { restSekunden(it, jetzt - beginn) }
                    }
                }
                null
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                ex.message?.takeIf { it.isNotBlank() } ?: "Die neue Version konnte nicht geladen werden."
            }
            updateLaedt = false
            updateFortschritt = null
            updateRestSekunden = null
            if (update?.version != u.version) {
                updateBalkenOffen = false
                return@launch
            }
            if (fehler != null) {
                updateFehler = fehler
                ladeFehler = u.version to jetztMillis()
                // Ist das Fenster mit dem Balken offen, steht der Grund dort.
                if (nachLadenInstallieren && !updateBalkenOffen) meldung(fehler)
                nachLadenInstallieren = false
                return@launch
            }
            ladeFehler = null
            updateBalkenOffen = false
            updateBereit = true
            when {
                nachLadenInstallieren -> {
                    nachLadenInstallieren = false
                    mitNachfrageInstallieren(u)
                }
                appSichtbar -> dialogPruefen()
                else -> stillInstallieren()
            }
        }
    }

    /** Öffnet die Installation von Android (mit Nachfrage). */
    private fun mitNachfrageInstallieren(u: VerfuegbaresUpdate) {
        externOffen = true
        viewModelScope.launch {
            val fehler = try {
                plattform.updateInstallieren(u, still = false)
                null
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                ex.message?.takeIf { it.isNotBlank() } ?: "Die Installation konnte nicht geöffnet werden."
            }
            if (fehler != null) {
                externOffen = false
                updateFehler = fehler
                // Datei weg oder kaputt? Dann beim nächsten Mal neu prüfen und laden.
                updateBereit = false
                meldung(fehler)
            } else {
                meldung("Jetzt bei Android auf „Aktualisieren“ tippen – deine Daten bleiben erhalten")
            }
        }
    }

    /** Beim Verlassen der App: die geladene Version ohne Nachfrage installieren – nie während eines Einsatzes. */
    private fun stillInstallieren() {
        val u = update ?: return
        if (appSichtbar || !updateBereit || updateLaedt) return
        updateErlaubnisFehlt = plattform.kannUpdateInstallieren && plattform.updateErlaubnisFehlt
        if (!updateOhneNachfrage || beschaeftigt) return
        // Pro Version nur ein Versuch; klappt er nicht, fragt die App beim nächsten Öffnen.
        if (prefs.text(UpdateSchluessel.STILL, "") == u.version) return
        prefs.setzen(
            UpdateSchluessel.STILL to u.version,
            UpdateSchluessel.STILL_ZEIT to jetztMillis(),
            UpdateSchluessel.STILL_FEHLER to null,
        )
        updateWirdInstalliert = true
        viewModelScope.launch {
            try {
                plattform.updateInstallieren(u, still = true)
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                val grund = ex.message?.takeIf { it.isNotBlank() } ?: "unbekannter Fehler"
                prefs.setzen(UpdateSchluessel.STILL_FEHLER to "${u.version}|$grund")
                stillPruefen()
            }
        }
    }

    /**
     * Lief die Installation ohne Nachfrage schon, aber die alte Version ist noch da? Kurz danach
     * („wird installiert“) abwarten, später gilt sie als gescheitert – dann fragt die App.
     */
    private fun stillPruefen() {
        val u = update
        val versucht = prefs.text(UpdateSchluessel.STILL, "")
        if (u == null || versucht != u.version) {
            updateWirdInstalliert = false
            updateStillGescheitert = false
            // Eintrag von einem Update, das inzwischen installiert ist: aufräumen.
            if (versucht.isNotEmpty() && !Aktualisierung.istNeuer(versucht, plattform.versionName)) {
                prefs.setzen(UpdateSchluessel.STILL to null, UpdateSchluessel.STILL_ZEIT to null, UpdateSchluessel.STILL_FEHLER to null)
            }
            return
        }
        val fehler = prefs.text(UpdateSchluessel.STILL_FEHLER, "").takeIf { it.substringBefore('|') == u.version }
        val seit = jetztMillis() - prefs.zahl(UpdateSchluessel.STILL_ZEIT, 0L)
        stillWarten?.cancel()
        if (fehler == null && seit in 0L until STILL_WARTEN_MS) {
            updateWirdInstalliert = true
            updateStillGescheitert = false
            stillWarten = viewModelScope.launch {
                delay(STILL_WARTEN_MS - seit)
                stillPruefen()
                dialogPruefen()
            }
            return
        }
        updateWirdInstalliert = false
        updateStillGescheitert = true
        updateFehler = "Die automatische Installation hat nicht geklappt" +
            (fehler?.substringAfter('|', "")?.trim()?.takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: "") +
            ". Tippe auf „Jetzt installieren“."
    }

    /** Kommt das Update nicht von selbst, einmal pro Sitzung fragen: „Version … ist bereit“. */
    private fun dialogPruefen() {
        val u = update ?: return
        if (!appSichtbar || !updateBereit || updateDialogOffen || !automatischeUpdates) return
        if (updateOhneNachfrage || updateWirdInstalliert || bereitGezeigt == u.version) return
        if (beschaeftigt || neuigkeitenZeigen || zustimmungNoetig || !angemeldet || listeWaehlen) return
        bereitGezeigt = u.version
        updateDialogOffen = true
    }

    fun updateDialogSchliessen() {
        updateDialogOffen = false
    }

    /** Banner für diese Version ausblenden (unter "Mehr" bleibt der Hinweis). */
    fun updateAusblenden() {
        val v = update?.version ?: return
        updateAusgeblendet = v
        prefs.setzen(P_AUSGEBLENDET to v)
    }

    /** Nach einem Update einmal zeigen, was neu ist (nicht bei der Erstinstallation). */
    fun neuigkeitenPruefen(istUpdate: Boolean = plattform.istUpdate) {
        val gesehen = prefs.ganzzahl(P_GESEHEN, 0)
        if (plattform.versionNummer <= gesehen) return
        if (gesehen > 0 || istUpdate) {
            neuigkeitenZeigen = true
        } else {
            prefs.setzen(P_GESEHEN to plattform.versionNummer)
        }
    }

    fun neuigkeitenOeffnen() {
        neuigkeitenZeigen = true
    }

    fun neuigkeitenGesehen() {
        neuigkeitenZeigen = false
        prefs.setzen(P_GESEHEN to plattform.versionNummer)
        dialogPruefen()
    }

    /** [vomServer]: Änderung kommt vom Cloud-Abgleich (dann nicht gleich wieder abgleichen). */
    private fun aendern(vomServer: Boolean = false, transform: (AppDaten) -> AppDaten) {
        val nachweise = _daten.value.nachweise
        _daten.value = transform(_daten.value)
        if (_daten.value.nachweise != nachweise) fristenPlanen()
        Schreiber.ausfuehren(fehler = { ex -> meldung("Speichern fehlgeschlagen: ${ex.message}") }) {
            speicher.speichern(_daten.value)
        }
        sicherungAnstossen()
        if (!vomServer) cloud.geaendert()
    }

    /** Neuer Einsatz – oder zurück zum laufenden, falls einer im Hintergrund wartet. */
    fun neuerEinsatz() {
        if (ablage.zustand != null) {
            editorSichtbar = true
            return
        }
        val d = _daten.value
        // Meist fährt man dasselbe Fahrzeug wie beim letzten Mal; mit „Besatzung merken“ kommt die
        // Besatzung des laufenden Dienstes bzw. des letzten Einsatzes (bis 12 Stunden) dazu.
        val v = vorbelegung(d, besatzungMerken)
        var e = Einsatz(
            nummer = naechsteEinsatznummer(d.einsaetze),
            datum = heute().alsIso(),
            eigenesFahrzeug = v.fahrzeug,
        )
        v.personen.forEachIndexed { i, p -> e = e.mitPerson(i, p) }
        entwurfStart = e
        entwurfWiederhergestellt = false
        ablage.setzen(Entwurf(e, neu = true))
        editorSichtbar = true
    }

    fun bearbeiten(id: String) {
        val offen = ablage.zustand
        if (offen != null) {
            if (offen.einsatz.id == id) editorSichtbar = true else laufendHinweis = true
            return
        }
        val e = _daten.value.einsaetze.firstOrNull { it.id == id } ?: return
        entwurfStart = e
        entwurfWiederhergestellt = false
        ablage.setzen(Entwurf(e, neu = false))
        editorSichtbar = true
    }

    fun laufendHinweisSchliessen() {
        laufendHinweis = false
    }

    fun entwurfAendern(e: Einsatz) {
        val z = ablage.zustand ?: return
        ablage.setzen(z.copy(einsatz = e))
    }

    /** Benachrichtigung für den neuen Einsatz an/aus. Ohne Alarmzeit gilt beim Einschalten "jetzt". */
    fun laufendSetzen(an: Boolean) {
        val z = ablage.zustand ?: return
        if (!z.neu) return
        var e = z.einsatz
        if (an && e.alarmzeit.isBlank()) e = e.copy(alarmzeit = jetztText(), datum = heute().alsIso())
        ablage.setzen(z.copy(einsatz = e, laufend = an))
    }

    /** "Jetzt" bei der Alarmzeit eines neuen Einsatzes von heute: der Einsatz läuft gerade. */
    fun alarmJetzt(zeit: String) {
        val z = ablage.zustand ?: return
        val e = z.einsatz.copy(alarmzeit = zeit)
        val laeuft = z.laufend || (z.neu && e.datum == heute().alsIso())
        ablage.setzen(z.copy(einsatz = e, laufend = laeuft))
    }

    /** Laufenden Einsatz im Hintergrund weiterlaufen lassen und zur App zurückkehren. */
    fun editorParken() {
        if (entwurfLaeuft) editorSichtbar = false
    }

    /** Aus der Benachrichtigung: Formular zeigen (auch wenn die App gerade erst startet). */
    fun editorOeffnen() {
        if (!geladen) {
            editorGewuenscht = true
        } else if (ablage.zustand != null) {
            editorSichtbar = true
        }
        laufendHinweis = false
    }

    /** Nach dem Erlauben von Benachrichtigungen sofort anzeigen. */
    fun benachrichtigungErneuern() {
        plattform.entwurfGeaendert(ablage.zustand, erzwingen = true)
    }

    private fun jetztText(): String = jetztZeit().alsText()

    /** Ungespeicherte Änderungen vorhanden? (für "Änderungen verwerfen?") */
    val entwurfGeaendert: Boolean
        get() {
            val e = entwurf ?: return false
            return entwurfWiederhergestellt || e != entwurfStart
        }

    /** Speichert den Entwurf. Gibt eine Fehlermeldung zurück oder null bei Erfolg. */
    fun entwurfSpeichern(): String? {
        val e = entwurf ?: return null
        if (e.nummer.isBlank()) return "Bitte eine Einsatznummer eintragen."
        val jetzt = jetztMillis()
        val fertig = e.copy(nummer = e.nummer.trim(), adresse = e.adresse.trim(), geaendert = jetzt)
        mitErfolgen {
            aendern { d ->
                val vorhanden = d.einsaetze.any { it.id == fertig.id }
                d.copy(
                    einsaetze = if (vorhanden) d.einsaetze.map { if (it.id == fertig.id) fertig else it }
                    else d.einsaetze + fertig.copy(erstellt = jetzt)
                )
            }
        }
        val warNeu = entwurfIstNeu
        entwurfSchliessen()
        val fehlt = fertig.fehlendeAngaben().size
        meldung(
            (if (warNeu) "Einsatz ${fertig.nummer} gespeichert" else "Änderungen gespeichert") +
                (if (fehlt > 0 && erinnerungAn && erinnerungNoetig(fertig, heute())) " – Erinnerung an $fehlt fehlende Angaben folgt" else ""),
        )
        nachDemSpeichern(fertig)
        return null
    }

    fun entwurfSchliessen() {
        editorSichtbar = false
        cockpitOffen = false
        entwurfStart = null
        entwurfWiederhergestellt = false
        ablage.setzen(null)
    }

    fun einsatzLoeschen(id: String) = einsaetzeLoeschen(setOf(id))

    /** Löschen heißt: in den Papierkorb (30 Tage) – mit „Rückgängig“ gleich in der Meldung. */
    fun einsaetzeLoeschen(ids: Set<String>) {
        val weg = _daten.value.einsaetze.filter { it.id in ids }
        if (weg.isEmpty()) return
        val jetzt = jetztMillis()
        aendern { d -> d.inPapierkorb(ids, jetzt).papierkorbAufraeumen(jetzt) }
        if (entwurf?.id in ids) entwurfSchliessen()
        weg.forEach {
            plattform.erinnerungEntfernen(it.id)
            kalenderEintragEntfernen(it.id)
        }
        val text = if (weg.size == 1) "Einsatz ${weg[0].nummer} gelöscht" else "${weg.size} Einsätze gelöscht"
        meldung(text, "Rückgängig") { zurueckholen(weg.map { it.id }.toSet()) }
    }

    /** Aus dem Papierkorb zurück – samt Erinnerung und Kalendereintrag. */
    fun zurueckholen(ids: Set<String>) {
        val vorher = _daten.value.einsaetze.map { it.id }.toHashSet()
        aendern { it.zurueckholen(ids) }
        val zurueck = _daten.value.einsaetze.filter { it.id in ids && it.id !in vorher }
        zurueck.forEach { nachDemSpeichern(it) }
        when (zurueck.size) {
            0 -> Unit
            1 -> meldung("Einsatz ${zurueck[0].nummer} ist wieder da")
            else -> meldung("${zurueck.size} Einsätze sind wieder da")
        }
    }

    // ------------------------------------------------------------ „Mehr“: Übersicht, Unterseiten, Suche

    /** Offene Unterseite von „Mehr“; null = Übersicht mit den Kacheln. */
    var mehrSeite by mutableStateOf<MehrSeite?>(null)
        private set

    /** Von der Suche geöffnet: Zu dieser Karte wird gescrollt, und sie leuchtet kurz auf. */
    var mehrKarte by mutableStateOf<MehrKarte?>(null)
        private set

    /** Eingabe in der Funktionssuche. */
    var mehrSuche by mutableStateOf("")

    fun mehrSeiteOeffnen(s: MehrSeite) {
        mehrKarte = null
        if (s == MehrSeite.CLOUD) cloudSeiteOeffnen() else mehrSeite = s
    }

    fun mehrKarteOeffnen(k: MehrKarte) {
        mehrKarte = k
        mehrSeite = k.seite
    }

    /** Zurück zur Übersicht; eine Suche bleibt stehen, damit man den nächsten Treffer antippen kann. */
    fun mehrSeiteSchliessen() {
        mehrSeite = null
        mehrKarte = null
    }

    /** „Mehr“ in der unteren Leiste angetippt: immer zur Übersicht, ohne Suche. */
    fun mehrUebersicht() {
        mehrSeiteSchliessen()
        mehrSuche = ""
    }

    /** Unterseite der Stammdaten, die die Suche öffnen will (z. B. „besatzung“). */
    var stammdatenSeite by mutableStateOf<String?>(null)
        private set

    fun stammdatenSeiteOeffnen(s: String) {
        stammdatenSeite = s
    }

    fun stammdatenSeiteGezeigt() {
        stammdatenSeite = null
    }

    /** Seite „Cloud & KI“ offen? */
    var cloudSeiteOffen by mutableStateOf(false)
        private set

    fun cloudSeiteOeffnen() {
        cloudSeiteOffen = true
        cloud.kiLaden()
    }

    fun cloudSeiteSchliessen() {
        cloudSeiteOffen = false
        cloud.kiCodeAusblenden()
    }

    /** Seite „Papierkorb“ offen? */
    var papierkorbOffen by mutableStateOf(false)
        private set

    fun papierkorbOeffnen() {
        aendern { it.papierkorbAufraeumen(jetztMillis()) }
        papierkorbOffen = true
    }

    fun papierkorbSchliessen() {
        papierkorbOffen = false
    }

    fun endgueltigLoeschen(id: String) {
        aendern { d -> d.copy(papierkorb = d.papierkorb.filterNot { it.einsatz.id == id }) }
    }

    fun papierkorbLeeren() {
        val n = _daten.value.papierkorb.size
        aendern { it.copy(papierkorb = emptyList()) }
        if (n > 0) meldung(if (n == 1) "1 Einsatz endgültig gelöscht" else "$n Einsätze endgültig gelöscht")
    }

    // ------------------------------------------------------------ Schnellstart (Widget, App-Symbol)

    /** Schnellaktion, die vor dem Laden der Daten kam (App wurde dafür erst gestartet). */
    private var schnellaktionWartet: String? = null

    /**
     * Schnellaktion vom App-Symbol (gedrückt halten), vom Widget oder vom iPhone-Home-Bildschirm:
     * „start“ (neuer Einsatz läuft ab jetzt), „status3“, „status4“, „ende“ oder „dienst“.
     */
    fun schnellaktion(aktion: String) {
        if (!geladen) {
            schnellaktionWartet = aktion
            return
        }
        if (aktion.startsWith(SCHNELL_BEARBEITEN)) {
            // Aus einer Erinnerung: diesen Einsatz zum Vervollständigen öffnen.
            bearbeiten(aktion.removePrefix(SCHNELL_BEARBEITEN))
            return
        }
        when (aktion) {
            SCHNELL_START -> einsatzStarten()
            SCHNELL_DIENST -> dienstSeiteOeffnen()
            SCHNELL_FRISTEN -> extraSeiteOeffnen(ExtraSeite.FRISTEN)
            else -> {
                val a = EinsatzAktion.aus(aktion) ?: return
                val z = ablage.zustand
                if (z == null || !z.laufend) {
                    meldung("Gerade läuft kein Einsatz – „Neuer Einsatz“ startet einen.")
                    return
                }
                val neu = aktionAnwenden(z, a, jetztZeit())
                if (neu == z) {
                    meldung("${a.titel} ist schon eingetragen")
                } else {
                    ablage.setzen(neu)
                    meldung("${a.titel}: ${jetztText()} Uhr")
                }
            }
        }
    }

    /** Neuer Einsatz, der gerade beginnt: Alarmzeit jetzt, Benachrichtigung läuft mit. */
    fun einsatzStarten() {
        if (ablage.zustand != null) {
            editorSichtbar = true
            return
        }
        val e = einsatzJetzt(_daten.value, besatzungMerken)
        entwurfStart = e
        entwurfWiederhergestellt = false
        ablage.setzen(Entwurf(e, neu = true, laufend = true))
        editorSichtbar = true
        cockpitOffen = true
    }

    // ------------------------------------------------------------ Einsatz-Cockpit

    /** Großer Bildschirm für den laufenden Einsatz: Status-Knöpfe, Uhr seit Alarm, GPS-Kilometer. */
    var cockpitOffen by mutableStateOf(false)
        private set

    fun cockpitOeffnen() {
        if (entwurfLaeuft) cockpitOffen = true
    }

    fun cockpitSchliessen() {
        cockpitOffen = false
    }

    /** Status 3, Status 4 oder Ende mit der aktuellen Uhrzeit. Nach „Ende“ geht es im Formular weiter. */
    fun cockpitAktion(a: EinsatzAktion) {
        val z = ablage.zustand ?: return
        val neu = aktionAnwenden(z, a, jetztZeit())
        if (neu != z) ablage.setzen(neu)
        if (a == EinsatzAktion.ENDE) {
            cockpitOffen = false
            editorSichtbar = true
            meldung("Einsatzende ${neu.einsatz.ende} – jetzt noch die übrigen Angaben eintragen")
        }
    }

    /** Vertippt: die Zeit wieder leeren (nur solange der Einsatz läuft). */
    fun cockpitZuruecknehmen(a: EinsatzAktion) {
        val z = ablage.zustand ?: return
        if (!z.laufend) return
        val e = z.einsatz
        val neu = when (a) {
            EinsatzAktion.STATUS3 -> e.copy(status3 = "")
            EinsatzAktion.STATUS4 -> e.copy(status4 = "")
            EinsatzAktion.ENDE -> e.copy(ende = "")
        }
        if (neu != e) ablage.setzen(z.copy(einsatz = neu))
    }

    // ------------------------------------------------------------ Alarmtext einfügen

    /** Dialog „Alarmtext einfügen“: null = zu, sonst der vorbelegte Text (z. B. aus „Teilen“). */
    var alarmTextDialog by mutableStateOf<String?>(null)
        private set

    fun alarmTextOeffnen(text: String = "") {
        alarmTextDialog = text
    }

    fun alarmTextSchliessen() {
        alarmTextDialog = null
    }

    /** Was im Text erkannt wird – nur Werte aus den eigenen Listen. */
    fun alarmTextErkennen(text: String): AlarmErkennung {
        val d = _daten.value
        return alarmErkennen(text, d.liste(ListenTyp.ALARMIERUNG), d.stichworte.map { it.stichwort })
    }

    /**
     * Startet aus dem Alarmtext einen laufenden Einsatz mit Nummer, Stichwort, Alarmierung und – wenn im
     * Text eine Uhrzeit der letzten drei Stunden steht – dieser Alarmzeit. Ist schon ein Einsatz offen,
     * werden nur dessen leere Felder ergänzt. Der Text selbst wird nicht gespeichert.
     */
    fun alarmTextUebernehmen(text: String) {
        alarmTextDialog = null
        val erkannt = alarmTextErkennen(text)
        val offen = ablage.zustand
        if (offen != null) {
            var e = offen.einsatz
            if (e.alarmierung.isBlank() && erkannt.alarmierung != null) e = e.copy(alarmierung = erkannt.alarmierung)
            if (e.stichwort.isBlank() && erkannt.stichwort != null) e = e.copy(stichwort = erkannt.stichwort)
            if (erkannt.nummer != null && offen.neu && _daten.value.einsaetze.none { it.nummer.trim() == erkannt.nummer }) {
                e = e.copy(nummer = erkannt.nummer)
            }
            ablage.setzen(offen.copy(einsatz = e))
            editorSichtbar = true
        } else {
            val jetzt = jetztLokal()
            var start = jetzt
            erkannt.zeit?.let { zeitAus(it) }?.let { t ->
                val vorMin = (jetzt.hour * 60 + jetzt.minute - (t.hour * 60 + t.minute)).mod(1440)
                if (vorMin <= ALARMTEXT_HOECHSTENS_MIN) {
                    val tag = if (t.hour * 60 + t.minute > jetzt.hour * 60 + jetzt.minute) jetzt.date.plusTage(-1) else jetzt.date
                    start = LocalDateTime(tag, LocalTime(t.hour, t.minute))
                }
            }
            val e = einsatzJetzt(_daten.value, besatzungMerken, start, erkannt)
            entwurfStart = e
            entwurfWiederhergestellt = false
            ablage.setzen(Entwurf(e, neu = true, laufend = true))
            editorSichtbar = true
            cockpitOffen = true
        }
        val teile = listOfNotNull(
            erkannt.stichwort?.let { "Stichwort $it" },
            erkannt.alarmierung,
            erkannt.nummer?.let { "Nr. $it" },
        )
        meldung(if (teile.isEmpty()) "Im Text wurde nichts aus deinen Listen erkannt" else "Erkannt: " + teile.joinToString(" · "))
    }

    // ------------------------------------------------------------ Einsatz per Sprache

    var spracheOffen by mutableStateOf(false)
        private set

    fun spracheOeffnen() {
        spracheOffen = true
    }

    fun spracheSchliessen() {
        spracheOffen = false
    }

    fun spracheErkennen(text: String): SprachErkennung = spracheErkennen(text, _daten.value, heute())

    /** Füllt das Formular mit dem Gesprochenen – im offenen Einsatz oder in einem neuen. */
    fun spracheUebernehmen(text: String) {
        spracheOffen = false
        val erkannt = spracheErkennen(text)
        if (erkannt.leer) {
            meldung("Es wurde nichts erkannt – versuche es noch einmal")
            return
        }
        val neu = ablage.zustand == null
        neuerEinsatz()
        val z = ablage.zustand ?: return
        var e = erkannt.anwenden(z.einsatz)
        if (neu && z.einsatz.datum == e.datum) e = e.mitAlarmVonGestern(jetztLokal())
        ablage.setzen(z.copy(einsatz = e))
        meldung("Übernommen: " + erkannt.zeilen.joinToString(", ") { it.first })
    }

    // ------------------------------------------------------------ Material

    /** Setzt das Material eines Einsatzes neu (auch im gerade offenen Formular). */
    private fun materialAendern(aktion: (AppDaten) -> AppDaten, imEntwurf: (List<Verbrauch>) -> List<Verbrauch>) {
        aendern(transform = aktion)
        ablage.zustand?.let { z ->
            val m = imEntwurf(z.einsatz.material)
            if (!z.neu && m != z.einsatz.material) ablage.setzen(z.copy(einsatz = z.einsatz.copy(material = m)))
        }
    }

    /** Material ist wieder im Fahrzeug: [name] abhaken, null = die ganze Liste. */
    fun materialAufgefuellt(name: String?) {
        val vorher = _daten.value.einsaetze
        materialAendern(
            aktion = { it.aufgefuellt(name, jetztMillis()) },
            imEntwurf = { it.aufgefuellt(name) },
        )
        val geaendert = vorher.zip(_daten.value.einsaetze).filter { (a, b) -> a !== b }.associate { (a, _) -> a.id to a.material }
        if (geaendert.isEmpty()) return
        meldung(if (name == null) "Alles aufgefüllt" else "$name aufgefüllt", "Rückgängig") {
            val offen = ablage.zustand?.einsatz?.id
            materialAendern(
                aktion = { d ->
                    d.copy(einsaetze = d.einsaetze.map { e -> geaendert[e.id]?.let { e.copy(material = it, geaendert = jetztMillis()) } ?: e })
                },
                imEntwurf = { m -> geaendert[offen] ?: m },
            )
        }
    }

    // ------------------------------------------------------------ Checklisten

    /** Speichert eine neue oder geänderte Checkliste. Rückgabe: Fehlermeldung oder null. */
    fun checklisteSpeichern(c: Checkliste): String? {
        val name = c.name.trim()
        val punkte = c.punkte.map { it.copy(text = it.text.trim()) }.filter { it.text.isNotEmpty() }
        if (name.isEmpty()) return "Bitte einen Namen eingeben"
        if (punkte.isEmpty()) return "Bitte mindestens einen Punkt eintragen"
        if (_daten.value.checklisten.any { it.id != c.id && it.name.gleichWie(name) }) return "Eine Liste mit diesem Namen gibt es schon"
        val neu = c.copy(name = name, punkte = punkte, geaendert = jetztMillis())
        aendern { d ->
            val da = d.checklisten.any { it.id == neu.id }
            d.copy(checklisten = if (da) d.checklisten.map { if (it.id == neu.id) neu else it } else d.checklisten + neu)
        }
        return null
    }

    private fun checklisteAendern(id: String, aktion: (Checkliste) -> Checkliste) =
        aendern { d -> d.copy(checklisten = d.checklisten.map { if (it.id == id) aktion(it) else it }) }

    fun checkPunktSetzen(id: String, index: Int, erledigt: Boolean) = checklisteAendern(id) { c ->
        c.copy(punkte = c.punkte.mapIndexed { i, p -> if (i == index) p.copy(erledigt = erledigt) else p }, geaendert = jetztMillis())
    }

    /** Durchgang fertig: Zeitpunkt merken, Haken für das nächste Mal entfernen. */
    fun checklisteAbschliessen(id: String) {
        val vorher = _daten.value.checklisten.firstOrNull { it.id == id } ?: return
        checklisteAendern(id) { it.abgeschlossen(jetztMillis()) }
        meldung("${vorher.name} erledigt", "Rückgängig") {
            checklisteAendern(id) { it.copy(punkte = vorher.punkte, verlauf = vorher.verlauf, geaendert = jetztMillis()) }
        }
    }

    fun checklisteLoeschen(id: String) {
        val c = _daten.value.checklisten.firstOrNull { it.id == id } ?: return
        val stelle = _daten.value.checklisten.indexOf(c)
        aendern { d -> d.copy(checklisten = d.checklisten.filterNot { it.id == id }) }
        meldung("Liste „${c.name}“ gelöscht", "Rückgängig") {
            aendern { d ->
                if (d.checklisten.any { it.id == c.id }) d
                else d.copy(checklisten = d.checklisten.toMutableList().apply { add(stelle.coerceAtMost(size), c.copy(geaendert = jetztMillis())) })
            }
        }
    }

    // ------------------------------------------------------------ Fortbildungen & Fristen

    fun nachweisSpeichern(n: Nachweis): String? {
        val titel = n.titel.trim()
        if (titel.isEmpty()) return "Bitte eintragen, worum es geht"
        val ab = datumAus(n.datum)
        val bis = datumAus(n.gueltigBis)
        if (ab != null && bis != null && bis < ab) return "Das Ablaufdatum liegt vor dem Datum"
        val stunden = n.stunden
        if (stunden != null && (stunden <= 0 || stunden > 1000)) return "Bitte bei den Stunden eine Zahl zwischen 0 und 1000 eintragen"
        val neu = n.copy(titel = titel, notiz = n.notiz.trim(), geaendert = jetztMillis())
        aendern { d ->
            val da = d.nachweise.any { it.id == neu.id }
            d.copy(nachweise = if (da) d.nachweise.map { if (it.id == neu.id) neu else it } else d.nachweise + neu)
        }
        meldung("„$titel“ gespeichert")
        return null
    }

    fun nachweisLoeschen(id: String) {
        val n = _daten.value.nachweise.firstOrNull { it.id == id } ?: return
        aendern { d -> d.copy(nachweise = d.nachweise.filterNot { it.id == id }) }
        meldung("„${n.titel}“ gelöscht", "Rückgängig") {
            aendern { d -> if (d.nachweise.any { it.id == n.id }) d else d.copy(nachweise = d.nachweise + n.copy(geaendert = jetztMillis())) }
        }
    }

    private fun fristenPlanen() = plattform.fristenPlanen(fristErinnerungen(_daten.value.nachweise, jetztLokal()))

    // ------------------------------------------------------------ Vorlagen

    /** Speichert den offenen Einsatz als Vorlage. Gleicher Name = Vorlage wird ersetzt. Gibt einen Fehler zurück. */
    fun vorlageSpeichern(name: String): String? {
        val e = entwurf ?: return null
        val n = name.trim()
        if (n.isEmpty()) return "Bitte einen Namen eingeben"
        if (vorlageLeer(e)) return "Erst etwas eintragen, das die Vorlage übernehmen kann – z. B. Fahrzeug, Ort oder Stichwort."
        val alt = _daten.value.vorlagen.firstOrNull { it.name.gleichWie(n) }
        val v = vorlageAus(e, n).let { if (alt != null) it.copy(id = alt.id) else it }
        aendern { d -> d.copy(vorlagen = if (alt != null) d.vorlagen.map { if (it.id == alt.id) v else it } else d.vorlagen + v) }
        meldung(if (alt != null) "Vorlage „$n“ aktualisiert" else "Vorlage „$n“ gespeichert")
        return null
    }

    /** Füllt den offenen Einsatz mit der Vorlage. */
    fun vorlageAnwenden(id: String) {
        val v = _daten.value.vorlagen.firstOrNull { it.id == id } ?: return
        val z = ablage.zustand ?: return
        ablage.setzen(z.copy(einsatz = v.anwenden(z.einsatz)))
        meldung("Vorlage „${v.name}“ eingesetzt")
    }

    /** Neuer Einsatz gleich mit Vorlage (aus der Einsatzliste). */
    fun neuerEinsatzMitVorlage(id: String) {
        if (ablage.zustand != null) {
            editorSichtbar = true
            return
        }
        neuerEinsatz()
        val v = _daten.value.vorlagen.firstOrNull { it.id == id } ?: return
        val z = ablage.zustand ?: return
        val e = v.anwenden(z.einsatz)
        entwurfStart = e
        ablage.setzen(z.copy(einsatz = e))
    }

    fun vorlageUmbenennen(id: String, name: String): String? {
        val n = name.trim()
        if (n.isEmpty()) return "Bitte einen Namen eingeben"
        if (_daten.value.vorlagen.any { it.id != id && it.name.gleichWie(n) }) return "Diesen Namen gibt es schon"
        aendern { d -> d.copy(vorlagen = d.vorlagen.map { if (it.id == id) it.copy(name = n) else it }) }
        return null
    }

    fun vorlageLoeschen(id: String) {
        val v = _daten.value.vorlagen.firstOrNull { it.id == id } ?: return
        val stelle = _daten.value.vorlagen.indexOf(v)
        aendern { d -> d.copy(vorlagen = d.vorlagen.filterNot { it.id == id }) }
        meldung("Vorlage „${v.name}“ gelöscht", "Rückgängig") {
            aendern { d ->
                if (d.vorlagen.any { it.id == v.id }) d
                else d.copy(vorlagen = d.vorlagen.toMutableList().apply { add(stelle.coerceAtMost(size), v) })
            }
        }
    }

    /** Neuer Einsatz mit den Angaben eines vorhandenen (Datum heute, neue Nummer, ohne Zeiten). */
    fun einsatzKopieren(id: String) {
        if (ablage.zustand != null) {
            laufendHinweis = true
            return
        }
        val vorbild = _daten.value.einsaetze.firstOrNull { it.id == id } ?: return
        val e = kopieVon(vorbild, _daten.value, heute())
        entwurfStart = e
        entwurfWiederhergestellt = false
        ablage.setzen(Entwurf(e, neu = true))
        editorSichtbar = true
    }

    // ------------------------------------------------------------ Einsätze an die Besatzung

    /** Teilen-Inhalt für die gewählten Einsätze (ohne Adresse und Notiz). */
    fun einsaetzeTeilen(ids: Collection<String>): Teilen? {
        val d = _daten.value
        val menge = ids.toHashSet()
        val liste = d.einsaetze.filter { it.id in menge }.nachZeit()
        if (liste.isEmpty()) return null
        val inhalt = EinsatzPaket.schreiben(konto?.name.orEmpty(), liste, d)
        val text = if (liste.size == 1) {
            val e = liste[0]
            "Einsatz ${e.nummer.trim()} vom ${datumDeutsch(e.datum)}" + (e.stichwort.trim().ifEmpty { null }?.let { " ($it)" } ?: "") +
                " – die Datei mit der Einsatz-App öffnen, dann ist er mit einem Tipp übernommen."
        } else {
            "${liste.size} Einsätze – die Datei mit der Einsatz-App öffnen, dann sind sie mit einem Tipp übernommen."
        }
        return Teilen(
            betreff = if (liste.size == 1) "Einsatz ${liste[0].nummer.trim()}" else "${liste.size} Einsätze",
            text = text + " Adresse und Notizen sind nicht dabei.",
            dateien = listOf(TeilDatei(EinsatzPaket.dateiname(liste), "application/json", inhalt.encodeToByteArray())),
        )
    }

    // ------------------------------------------------------------ Liste: Filter und Sortierung

    var listenFilter by mutableStateOf(EinsatzFilter())
        private set
    var sortierung by mutableStateOf(Sortierung.aus(prefs.text(P_SORTIERUNG, "")))
        private set

    fun listenFilterSetzen(f: EinsatzFilter) {
        listenFilter = f
    }

    fun sortierungSetzen(s: Sortierung) {
        sortierung = s
        prefs.setzen(P_SORTIERUNG to s.name)
    }

    /** Filter der Statistik (zusätzlich zum gewählten Jahr). */
    var statistikFilter by mutableStateOf(EinsatzFilter())
        private set

    fun statistikFilterSetzen(f: EinsatzFilter) {
        statistikFilter = f
    }

    // ------------------------------------------------------------ Daten-Check

    var datenCheckOffen by mutableStateOf(false)
        private set

    fun datenCheckOeffnen() {
        datenCheckOffen = true
    }

    fun datenCheckSchliessen() {
        datenCheckOffen = false
    }

    /** Doppelte Einsätze in den Papierkorb – der vollständigste jeder Gruppe bleibt. */
    fun doppelteEntfernen() {
        val ids = datenPruefen(_daten.value, heute()).doppelteIds()
        if (ids.isNotEmpty()) einsaetzeLoeschen(ids)
    }

    fun schreibweisenAngleichen() {
        val p = datenPruefen(_daten.value, heute())
        if (p.schreibweisen.isEmpty()) return
        val vorher = _daten.value
        aendern { it.schreibweisenAngleichen(p.schreibweisen) }
        val n = p.schreibweisen.sumOf { it.anzahl }
        meldung(if (n == 1) "1 Eintrag angeglichen" else "$n Einträge angeglichen", "Rückgängig") {
            aendern { d -> d.copy(einsaetze = vorherFuer(d.einsaetze, vorher.einsaetze)) }
        }
    }

    fun unbekannteAufnehmen() {
        val p = datenPruefen(_daten.value, heute())
        if (p.unbekannt.isEmpty()) return
        aendern { it.unbekannteAufnehmen(p.unbekannt) }
        val n = p.unbekannt.sumOf { it.werte.size }
        meldung(if (n == 1) "1 Eintrag in die Stammdaten aufgenommen" else "$n Einträge in die Stammdaten aufgenommen")
    }

    /** Für „Rückgängig“: die alten Fassungen der Einsätze, die es noch gibt. */
    private fun vorherFuer(jetzt: List<Einsatz>, vorher: List<Einsatz>): List<Einsatz> {
        val alt = vorher.associateBy { it.id }
        return jetzt.map { alt[it.id] ?: it }
    }

    // ------------------------------------------------------------ Erfolge, Ziele, Statistik als Bild

    /** Offene Zusatzseite (Erfolge, Statistik als Bild …). */
    var extraSeite by mutableStateOf<ExtraSeite?>(null)
        private set

    fun extraSeiteOeffnen(s: ExtraSeite) {
        extraSeite = s
    }

    fun extraSeiteSchliessen() {
        extraSeite = null
    }

    fun zieleSetzen(z: Ziele) {
        aendern { it.copy(ziele = z) }
        meldung(if (z.leer) "Ziele entfernt" else "Ziele gespeichert")
    }

    /** Führt [aktion] aus und meldet Abzeichen, die dadurch neu geschafft sind. */
    private fun mitErfolgen(aktion: () -> Unit) {
        val vorher = _daten.value
        aktion()
        val nachher = _daten.value
        if (vorher === nachher) return
        viewModelScope.launch(Dispatchers.Default) {
            val jetzt = jetztLokal()
            val neu = neueErfolge(erfolge(vorher, konto?.name, jetzt), erfolge(nachher, konto?.name, jetzt))
            if (neu.isNotEmpty()) {
                val text = neu.joinToString(", ") { (art, stufe) -> art.text(stufe) }
                withContext(Dispatchers.Main) {
                    meldung((if (neu.size == 1) "Neues Abzeichen: " else "Neue Abzeichen: ") + text, "Ansehen") { extraSeiteOeffnen(ExtraSeite.ERFOLGE) }
                }
            }
        }
    }

    // ------------------------------------------------------------ Darstellung: Farbe und Schrift

    var akzent by mutableStateOf(Akzent.aus(prefs.text(P_AKZENT, "")))
        private set
    var schrift by mutableStateOf(Schriftgroesse.aus(prefs.text(P_SCHRIFT, "")))
        private set

    fun akzentSetzen(a: Akzent) {
        akzent = a
        prefs.setzen(P_AKZENT to a.schluessel)
    }

    fun schriftSetzen(s: Schriftgroesse) {
        schrift = s
        prefs.setzen(P_SCHRIFT to s.schluessel)
    }

    var nachtmodus by mutableStateOf(Nachtmodus.aus(prefs.text(P_NACHT, "")))
        private set

    /** Zeitraum für „Automatisch“ (HH:mm). */
    var nachtVon by mutableStateOf(prefs.text(P_NACHT_VON, NACHT_VON))
        private set
    var nachtBis by mutableStateOf(prefs.text(P_NACHT_BIS, NACHT_BIS))
        private set

    /** Karten mit Farbe und Symbol je Einsatzart. */
    var bunteKarten by mutableStateOf(prefs.wahr(P_BUNT, true))
        private set
    var grosseKnoepfe by mutableStateOf(prefs.wahr(P_GROSS, false))
        private set

    /** Jahr, für das das Neujahrs-Design ausgeschaltet wurde (nächstes Jahr ist es wieder da). */
    private var festlichAus by mutableStateOf(prefs.text(P_FESTLICH_AUS, ""))

    fun nachtmodusSetzen(n: Nachtmodus) {
        nachtmodus = n
        prefs.setzen(P_NACHT to n.schluessel)
    }

    fun nachtZeitSetzen(von: String = nachtVon, bis: String = nachtBis) {
        nachtVon = von
        nachtBis = bis
        prefs.setzen(P_NACHT_VON to von, P_NACHT_BIS to bis)
    }

    fun bunteKartenSetzen(an: Boolean) {
        bunteKarten = an
        prefs.setzen(P_BUNT to an)
    }

    fun grosseKnoepfeSetzen(an: Boolean) {
        grosseKnoepfe = an
        prefs.setzen(P_GROSS to an)
    }

    /** Gilt gerade der Nachtdienst-Modus? */
    fun nachtAktiv(jetzt: LocalTime): Boolean = when (nachtmodus) {
        Nachtmodus.AUS -> false
        Nachtmodus.AN -> true
        Nachtmodus.AUTO -> {
            val von = zeitAus(nachtVon)
            val bis = zeitAus(nachtBis)
            von != null && bis != null && inZeitspanne(jetzt, von, bis)
        }
    }

    /** Neujahrs-Design: nur rund um Neujahr und nur, wenn es nicht ausgeschaltet wurde. */
    fun festlichAktiv(heute: LocalDate): Boolean = neujahr(heute)?.let { it.toString() != festlichAus } ?: false

    fun festlichSetzen(an: Boolean, heute: LocalDate) {
        festlichAus = if (an) "" else neujahr(heute)?.toString().orEmpty()
        prefs.setzen(P_FESTLICH_AUS to festlichAus)
    }

    // ------------------------------------------------------------ Dienste & Stunden

    /** Seite „Dienste & Stunden“ offen? */
    var dienstSeiteOffen by mutableStateOf(false)
        private set

    fun dienstSeiteOeffnen() {
        dienstSeiteOffen = true
    }

    fun dienstSeiteSchliessen() {
        dienstSeiteOffen = false
    }

    /** Vorschlag für einen neuen Dienst: jetzt, Fahrzeug und Besatzung wie zuletzt. */
    fun dienstVorschlag(): Dienst {
        val d = _daten.value
        val letzter = d.dienste.maxByOrNull { it.beginn }
        val v = vorbelegung(d, merken = true)
        return Dienst(
            beginn = jetztLokal().alsIsoMinute(),
            fahrzeug = letzter?.fahrzeug?.ifBlank { null } ?: v.fahrzeug,
            besatzung = letzter?.besatzung?.takeIf { it.isNotEmpty() } ?: v.personen,
        )
    }

    /** Speichert einen neuen oder geänderten Dienst. Rückgabe: Fehlermeldung oder null. */
    fun dienstSpeichern(dienst: Dienst): String? {
        val beginn = zeitpunktAus(dienst.beginn) ?: return "Bitte Datum und Uhrzeit für den Beginn eintragen."
        val ende = if (dienst.ende.isBlank()) null else zeitpunktAus(dienst.ende) ?: return "Das Ende ist ungültig."
        val jetzt = jetztLokal()
        if (ende != null && ende.minutenIndex() < beginn.minutenIndex()) return "Das Ende liegt vor dem Beginn."
        if (ende != null && ende.minutenIndex() - beginn.minutenIndex() > 7 * 1440) return "Ein Dienst kann höchstens 7 Tage dauern."
        if (beginn.minutenIndex() > jetzt.minutenIndex() + 24 * 60) return "Der Beginn liegt mehr als einen Tag in der Zukunft."
        val andere = _daten.value.dienste.filter { it.id != dienst.id }
        if (ende == null && andere.any { it.laeuft }) return "Es läuft schon ein Dienst – bitte zuerst beenden."
        val a = beginn.minutenIndex()
        val b = (ende ?: jetzt).minutenIndex()
        val ueberschneidung = andere.firstOrNull { o ->
            val oa = zeitpunktAus(o.beginn)?.minutenIndex() ?: return@firstOrNull false
            val ob = (if (o.laeuft) jetzt else zeitpunktAus(o.ende))?.minutenIndex() ?: return@firstOrNull false
            a < ob && oa < b
        }
        if (ueberschneidung != null) {
            return "Überschneidet sich mit dem Dienst vom ${zeitpunktText(ueberschneidung.beginn)}."
        }
        val jetztMs = jetztMillis()
        val sauber = dienst.copy(
            beginn = beginn.alsIsoMinute(),
            ende = ende?.alsIsoMinute().orEmpty(),
            fahrzeug = dienst.fahrzeug.trim(),
            besatzung = dienst.besatzung.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            notiz = dienst.notiz.trim(),
            geaendert = jetztMs,
        )
        val vorhanden = _daten.value.dienste.any { it.id == sauber.id }
        mitErfolgen {
            aendern { d ->
                val liste = if (vorhanden) d.dienste.map { if (it.id == sauber.id) sauber else it } else d.dienste + sauber.copy(erstellt = jetztMs)
                d.copy(dienste = liste.sortedBy { it.beginn })
            }
        }
        val listen = if (!vorhanden && sauber.laeuft) offeneDienstListen(_daten.value) else emptyList()
        if (listen.isNotEmpty()) {
            meldung("Dienst läuft – ${listen.first().name} steht an", "Öffnen") { extraSeiteOeffnen(ExtraSeite.CHECKLISTEN) }
            return null
        }
        meldung(
            when {
                !vorhanden && sauber.laeuft -> "Dienst läuft seit ${zeitpunktText(sauber.beginn).substringAfter(", ")} Uhr"
                !vorhanden -> "Dienst eingetragen"
                else -> "Dienst gespeichert"
            },
        )
        return null
    }

    /** Laufenden Dienst jetzt beenden. */
    fun dienstBeenden() {
        val d = _daten.value.laufenderDienst ?: return
        val jetzt = jetztLokal()
        val ende = if ((zeitpunktAus(d.beginn)?.minutenIndex() ?: 0L) > jetzt.minutenIndex()) d.beginn else jetzt.alsIsoMinute()
        val fertig = d.copy(ende = ende, geaendert = jetztMillis())
        mitErfolgen { aendern { x -> x.copy(dienste = x.dienste.map { if (it.id == d.id) fertig else it }) } }
        val dauer = fertig.dauerMin()
        meldung("Dienst beendet" + (dauer?.let { " – ${dauerText(it)}" } ?: ""))
    }

    fun dienstLoeschen(id: String) {
        aendern { d -> d.copy(dienste = d.dienste.filterNot { it.id == id }) }
        meldung("Dienst gelöscht")
    }

    // ------------------------------------------------------------ Bericht als PDF

    /** Erstellt den PDF-Bericht im Hintergrund und gibt ihn zum Teilen weiter. */
    fun berichtTeilen(zeitraum: BerichtZeitraum, fertig: (TeilDatei) -> Unit) = imHintergrund("Bericht konnte nicht erstellt werden") {
        val bytes = Bericht.erstellen(_daten.value, zeitraum, konto?.name.orEmpty(), heute())
        withContext(Dispatchers.Main) { fertig(TeilDatei(zeitraum.dateiname, "application/pdf", bytes)) }
    }

    fun berichtSpeichern(zeitraum: BerichtZeitraum, ausgabe: Ausgabe) = imHintergrund("Bericht konnte nicht gespeichert werden") {
        val bytes = Bericht.erstellen(_daten.value, zeitraum, konto?.name.orEmpty(), heute())
        if (ausgabe.schreiben(bytes)) meldung("${zeitraum.titel} gespeichert")
    }

    fun berichtZeitraeume(): List<BerichtZeitraum> = Bericht.zeitraeume(_daten.value, heute())

    // ------------------------------------------------------------ Einstellungen: Besatzung, Erinnerung

    /** „Besatzung merken“ (Standard: an). */
    var besatzungMerken by mutableStateOf(prefs.wahr(Schalter.BESATZUNG_MERKEN, true))
        private set

    fun besatzungMerkenSetzen(an: Boolean) {
        besatzungMerken = an
        prefs.setzen(Schalter.BESATZUNG_MERKEN to an)
    }

    /** „Erinnerung bei Lücken“ (Standard: an). */
    var erinnerungAn by mutableStateOf(prefs.wahr(Schalter.ERINNERUNG, true))
        private set

    fun erinnerungSetzen(an: Boolean) {
        erinnerungAn = an
        prefs.setzen(Schalter.ERINNERUNG to an)
    }

    private fun nachDemSpeichern(e: Einsatz) {
        if (erinnerungAn && erinnerungNoetig(e, heute())) {
            plattform.erinnerungPlanen(e.id, erinnerungTitel(e), erinnerungText(e), erinnerungInMinuten(jetztLokal()))
        } else {
            plattform.erinnerungEntfernen(e.id)
        }
        kalenderEintragen(e)
    }

    // ------------------------------------------------------------ App-Sperre (Fingerabdruck / Face ID)

    var sperreAn by mutableStateOf(prefs.wahr(Schalter.SPERRE, false))
        private set

    /** Nach wie vielen Minuten außerhalb der App wieder entsperrt werden muss (0 = sofort). */
    var sperreMinuten by mutableStateOf(prefs.ganzzahl(Schalter.SPERRE_MINUTEN, 1))
        private set

    /** Inhalt verdeckt, bis Fingerabdruck, Face ID oder die Geräte-PIN bestätigt ist. */
    var gesperrt by mutableStateOf(sperreAn)
        private set
    private var verlassenUm: Long? = null

    /** Einschalten erst, nachdem die Bestätigung einmal geklappt hat (das prüft die Oberfläche). */
    fun sperreSetzen(an: Boolean) {
        sperreAn = an
        prefs.setzen(Schalter.SPERRE to an)
        if (!an) gesperrt = false
        verlassenUm = null
    }

    fun sperreMinutenSetzen(minuten: Int) {
        sperreMinuten = minuten
        prefs.setzen(Schalter.SPERRE_MINUTEN to minuten)
    }

    fun entsperrt() {
        gesperrt = false
        verlassenUm = null
    }

    /** Die Bestätigung öffnet eine Seite des Systems – kein Grund, danach erneut zu sperren. */
    fun entsperrenGestartet() {
        externOffen = true
    }

    private fun sperrePruefen() {
        val weg = verlassenUm ?: return
        verlassenUm = null
        if (sperreAn && jetztMillis() - weg >= sperreMinuten * 60_000L) gesperrt = true
    }

    // ------------------------------------------------------------ GPS: Kilometer & Ort

    var gpsAn by mutableStateOf(plattform.gpsMoeglich && prefs.wahr(Schalter.GPS, false))
        private set

    fun gpsSetzen(an: Boolean) {
        gpsAn = an
        prefs.setzen(Schalter.GPS to an)
        plattform.einstellungenGeaendert()
        if (geladen) plattform.entwurfGeaendert(ablage.zustand)
    }

    /** GPS-Ergebnis in den Einsatz übernehmen – auch über Werte, die schon eingetragen sind. */
    fun gpsUebernehmen(kilometer: Boolean, ort: Boolean, adresse: Boolean) {
        val z = ablage.zustand ?: return
        val g = z.gps?.takeIf { it.fertig } ?: return
        var e = z.einsatz
        if (kilometer) gpsKilometer(g.meter)?.let { e = e.copy(kilometer = it) }
        if (ort && g.ort.isNotBlank()) {
            val vorhanden = _daten.value.liste(ListenTyp.ORTE).firstOrNull { it.gleichWie(g.ort) }
            if (vorhanden == null) listeHinzufuegen(ListenTyp.ORTE, g.ort.trim())
            e = e.copy(ort = vorhanden ?: g.ort.trim())
        }
        if (adresse && g.adresse.isNotBlank()) e = e.copy(adresse = g.adresse.trim())
        ablage.setzen(z.copy(einsatz = e))
    }

    val gpsMoeglich: Boolean get() = plattform.gpsMoeglich

    // ------------------------------------------------------------ Alarm-App koppeln (Android)

    val alarmMoeglich: Boolean get() = plattform.alarmKopplungMoeglich

    var alarmAn by mutableStateOf(plattform.alarmKopplungMoeglich && prefs.wahr(Schalter.ALARM, false))
        private set

    /** Gewählte Alarm-Apps (Paketnamen). */
    var alarmApps by mutableStateOf(alarmAppsAus(prefs.text(Schalter.ALARM_APPS, "")))
        private set

    /** Nur Benachrichtigungen mit einem dieser Wörter lösen aus (leer = jede Meldung der gewählten Apps). */
    var alarmWoerter by mutableStateOf(prefs.text(Schalter.ALARM_WOERTER, ""))
        private set

    /** Hat die App den Benachrichtigungszugriff? (beim Zurückkehren aufgefrischt) */
    var alarmZugriff by mutableStateOf(plattform.alarmZugriffErlaubt)
        private set

    /** Apps, die zuletzt Benachrichtigungen geschickt haben – zur Auswahl. */
    var alarmKandidaten by mutableStateOf<List<AlarmApp>>(emptyList())
        private set

    fun alarmSetzen(an: Boolean) {
        alarmAn = an
        prefs.setzen(Schalter.ALARM to an)
        alarmAuffrischen()
    }

    fun alarmAppUmschalten(paket: String) {
        val neu = if (paket in alarmApps) alarmApps - paket else alarmApps + paket
        alarmApps = neu
        prefs.setzen(Schalter.ALARM_APPS to neu.sorted().joinToString(","))
    }

    fun alarmWoerterSetzen(text: String) {
        alarmWoerter = text
        prefs.setzen(Schalter.ALARM_WOERTER to text.trim())
    }

    fun alarmZugriffOeffnen() {
        externOffen = true
        plattform.alarmZugriffOeffnen()
    }

    fun alarmAuffrischen() {
        alarmZugriff = plattform.alarmZugriffErlaubt
        alarmKandidaten = plattform.alarmKandidaten()
    }

    // ------------------------------------------------------------ Widget (Android)

    /** Bittet das Handy, das Widget auf den Startbildschirm zu legen. */
    fun widgetAnheften() {
        if (!plattform.widgetAnheften()) {
            meldung("Bitte das Widget selbst hinzufügen: Startbildschirm lange drücken → Widgets → Einsatz-App")
        }
    }

    val widgetMoeglich: Boolean get() = plattform.widgetMoeglich

    // ------------------------------------------------------------ Automatische Sicherung

    var sicherungAn by mutableStateOf(prefs.wahr(Schalter.SICHERUNG, false))
        private set

    /** Selbst gewählte Datei (Name zur Anzeige); leer = Standardort. */
    var sicherungZielName by mutableStateOf(prefs.text(Schalter.SICHERUNG_ZIEL_NAME, ""))
        private set
    var sicherungZuletzt by mutableStateOf(prefs.zahl(Schalter.SICHERUNG_ZULETZT, 0L))
        private set
    var sicherungFehler by mutableStateOf(prefs.text(Schalter.SICHERUNG_FEHLER, "").ifEmpty { null })
        private set

    val sicherungStandardOrt: String get() = plattform.sicherungStandardOrt

    private var sicherungJob: Job? = null

    fun sicherungSetzen(an: Boolean) {
        sicherungAn = an
        prefs.setzen(Schalter.SICHERUNG to an)
        if (an) sicherungJetzt(melden = true) else sicherungJob?.cancel()
    }

    /** Eigene Datei (z. B. in Google Drive) statt Standardort. [ziel] ist die Kennung der Datei. */
    fun sicherungZielSetzen(ziel: String, name: String) {
        sicherungZielName = name
        prefs.setzen(Schalter.SICHERUNG_ZIEL to ziel, Schalter.SICHERUNG_ZIEL_NAME to name)
        sicherungAn = true
        prefs.setzen(Schalter.SICHERUNG to true)
        sicherungJetzt(melden = true)
    }

    fun sicherungZielZuruecksetzen() {
        sicherungZielName = ""
        prefs.setzen(Schalter.SICHERUNG_ZIEL to null, Schalter.SICHERUNG_ZIEL_NAME to null)
        if (sicherungAn) sicherungJetzt(melden = true)
    }

    /** Nach jeder Änderung: kurz warten (mehrere Änderungen → eine Sicherung), dann sichern. */
    private fun sicherungAnstossen() {
        if (!sicherungAn || !geladen) return
        sicherungJob?.cancel()
        sicherungJob = viewModelScope.launch {
            delay(SICHERUNG_WARTEN_MS)
            sicherungSchreiben(melden = false)
        }
    }

    fun sicherungJetzt(melden: Boolean = true) {
        sicherungJob?.cancel()
        sicherungJob = viewModelScope.launch { sicherungSchreiben(melden) }
    }

    private suspend fun sicherungSchreiben(melden: Boolean) {
        val d = _daten.value
        val fehler = try {
            withContext(Dispatchers.IO) {
                plattform.sicherungSchreiben(backupInhalt(d), SICHERUNG_DATEI, sicherungMonatsName(heute()))
            }
            null
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: Exception) {
            ex.message?.takeIf { it.isNotBlank() } ?: "unbekannter Fehler"
        }
        if (fehler == null) {
            val jetzt = jetztMillis()
            sicherungZuletzt = jetzt
            sicherungFehler = null
            prefs.setzen(Schalter.SICHERUNG_ZULETZT to jetzt, Schalter.SICHERUNG_FEHLER to null)
            if (melden) meldung("Sicherung gespeichert (${d.einsaetze.size} Einsätze)")
        } else {
            sicherungFehler = fehler
            prefs.setzen(Schalter.SICHERUNG_FEHLER to fehler)
            if (melden) meldung("Sicherung fehlgeschlagen: $fehler")
        }
    }

    // ------------------------------------------------------------ Kalender

    val kalenderMoeglich: Boolean get() = plattform.kalenderMoeglich

    var kalenderAn by mutableStateOf(plattform.kalenderMoeglich && prefs.wahr(Schalter.KALENDER, false))
        private set
    var kalenderName by mutableStateOf(prefs.text(Schalter.KALENDER_NAME, ""))
        private set

    /** Kalender zur Auswahl (nach der Erlaubnis geladen); null = noch nicht geladen. */
    var kalenderListe by mutableStateOf<List<KalenderInfo>?>(null)
        private set

    fun kalenderLaden() {
        viewModelScope.launch {
            kalenderListe = try {
                withContext(Dispatchers.IO) { plattform.kalenderListe() }
            } catch (ex: CancellationException) {
                throw ex
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    fun kalenderWaehlen(k: KalenderInfo) {
        kalenderName = k.name
        kalenderAn = true
        prefs.setzen(Schalter.KALENDER_ID to k.id, Schalter.KALENDER_NAME to k.name, Schalter.KALENDER to true)
        meldung("Neue Einsätze kommen in den Kalender „${k.name}“")
    }

    fun kalenderSetzen(an: Boolean) {
        kalenderAn = an
        prefs.setzen(Schalter.KALENDER to an)
    }

    /** Wie viele gespeicherte Einsätze lassen sich eintragen (Datum und Alarmzeit vorhanden)? */
    fun kalenderMoeglicheEinsaetze(): Int = _daten.value.einsaetze.count { kalenderTermin(it) != null }

    /** Alle bisherigen Einsätze eintragen (schon eingetragene werden nur aktualisiert). */
    fun kalenderAlleEintragen() = imHintergrund("Eintragen in den Kalender fehlgeschlagen") {
        val kid = prefs.text(Schalter.KALENDER_ID, "")
        if (kid.isBlank()) error("Bitte zuerst einen Kalender wählen")
        var n = 0
        _daten.value.einsaetze.forEach { e -> if (kalenderSchreiben(kid, e)) n++ }
        meldung("$n Einsätze im Kalender eingetragen")
    }

    private fun kalenderEintragen(e: Einsatz) {
        if (!kalenderAn) return
        val kid = prefs.text(Schalter.KALENDER_ID, "")
        if (kid.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                kalenderSchreiben(kid, e)
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                meldung("Kalender: ${ex.message ?: "Eintrag nicht möglich"}")
            }
        }
    }

    /** Schreibt (oder ändert) den Termin eines Einsatzes. True, wenn eingetragen. */
    private suspend fun kalenderSchreiben(kalenderId: String, e: Einsatz): Boolean {
        val t = kalenderTermin(e) ?: return false
        val bisher = kalenderSperre.mit { zuordnungLesen(prefs.text(Schalter.KALENDER_EINTRAEGE, ""))[e.id] }
        val id = plattform.kalenderEintragen(kalenderId, bisher, t.titel, t.ort, t.beschreibung, t.beginnMillis(), t.endeMillis())
            ?: return false
        if (id != bisher) {
            kalenderSperre.mit {
                val z = zuordnungLesen(prefs.text(Schalter.KALENDER_EINTRAEGE, "")) + (e.id to id)
                prefs.setzen(Schalter.KALENDER_EINTRAEGE to zuordnungText(z))
            }
        }
        return true
    }

    private val kalenderSperre = Sperre()

    private fun kalenderEintragEntfernen(einsatzId: String) {
        val eintrag = kalenderSperre.mit {
            val z = zuordnungLesen(prefs.text(Schalter.KALENDER_EINTRAEGE, ""))
            val id = z[einsatzId]
            if (id != null) prefs.setzen(Schalter.KALENDER_EINTRAEGE to zuordnungText(z - einsatzId))
            id
        } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                plattform.kalenderEntfernen(eintrag)
            } catch (ex: CancellationException) {
                throw ex
            } catch (_: Exception) {
            }
        }
    }

    // ------------------------------------------------------------ Gemeinsam

    /** Beim Zurückkehren in die App: Erlaubnisse und GPS-Messung abgleichen. */
    private fun handyStandAuffrischen() {
        alarmAuffrischen()
        if (geladen) plattform.entwurfGeaendert(ablage.zustand)
    }

    private fun handyFunktionenZuruecksetzen() {
        sicherungJob?.cancel()
        besatzungMerken = true
        erinnerungAn = true
        sperreAn = false
        sperreMinuten = 1
        gesperrt = false
        verlassenUm = null
        gpsAn = false
        alarmAn = false
        alarmApps = emptySet()
        alarmWoerter = ""
        sicherungAn = false
        sicherungZielName = ""
        sicherungZuletzt = 0L
        sicherungFehler = null
        kalenderAn = false
        kalenderName = ""
        kalenderListe = null
        dienstSeiteOffen = false
        plattform.einstellungenGeaendert()
    }

    // ------------------------------------------------------------ Stammdaten

    /** Fügt einen Eintrag hinzu. Rückgabe: Fehlermeldung oder null. */
    fun listeHinzufuegen(typ: ListenTyp, wert: String): String? {
        val w = wert.trim()
        if (w.isEmpty()) return "Bitte einen Namen eingeben."
        if (_daten.value.liste(typ).enthaeltWert(w)) return "„$w“ ist bereits vorhanden."
        aendern { it.mitListe(typ, it.liste(typ) + w) }
        return null
    }

    fun listeUmbenennen(typ: ListenTyp, alt: String, neu: String): String? {
        val n = neu.trim()
        if (n.isEmpty()) return "Bitte einen Namen eingeben."
        if (n == alt) return null
        val liste = _daten.value.liste(typ)
        if (liste.any { it.gleichWie(n) && it != alt }) return "„$n“ ist bereits vorhanden."
        val betroffen = _daten.value.einsaetze.count { e -> typ.werte(e).any { it == alt } }
        aendern { d ->
            d.mitListe(typ, d.liste(typ).map { if (it == alt) n else it })
                .copy(einsaetze = d.einsaetze.map { typ.ersetze(it, alt, n) })
        }
        if (betroffen > 0) meldung("In $betroffen Einsätzen aktualisiert")
        return null
    }

    fun listeEntfernen(typ: ListenTyp, wert: String) {
        aendern { it.mitListe(typ, it.liste(typ).filterNot { w -> w == wert }) }
    }

    fun listeSortieren(typ: ListenTyp) {
        aendern { it.mitListe(typ, it.liste(typ).sortedWith(compareBy<String> { w -> w.lowercase() })) }
    }

    fun personSpeichern(alt: String?, person: Person): String? {
        val name = person.name.trim()
        if (name.isEmpty()) return "Bitte einen Namen eingeben."
        val besatzung = _daten.value.besatzung
        if (besatzung.any { it.name.gleichWie(name) && it.name != alt }) return "„$name“ ist bereits in der Besatzung."
        val p = person.copy(name = name)
        if (alt == null) {
            aendern { it.copy(besatzung = it.besatzung + p) }
        } else {
            val betroffen = if (alt != name) _daten.value.einsaetze.count { e -> e.personen.contains(alt) } else 0
            aendern { d ->
                d.copy(
                    besatzung = d.besatzung.map { if (it.name == alt) p else it },
                    einsaetze = if (alt == name) d.einsaetze else d.einsaetze.map { e ->
                        var x = e
                        e.personen.forEachIndexed { i, n -> if (n == alt) x = x.mitPerson(i, name) }
                        x
                    },
                )
            }
            if (betroffen > 0) meldung("In $betroffen Einsätzen aktualisiert")
        }
        return null
    }

    fun personEntfernen(name: String) {
        aendern { d -> d.copy(besatzung = d.besatzung.filterNot { it.name == name }) }
    }

    fun besatzungSortieren() {
        aendern { d -> d.copy(besatzung = d.besatzung.sortedBy { it.name.lowercase() }) }
    }

    fun stichwortSpeichern(alt: String?, s: Stichwort): String? {
        val wort = s.stichwort.trim()
        if (wort.isEmpty()) return "Bitte ein Stichwort eingeben."
        val katalog = _daten.value.stichworte
        if (katalog.any { it.stichwort.gleichWie(wort) && it.stichwort != alt }) return "„$wort“ ist bereits im Katalog."
        val neu = s.copy(stichwort = wort, gruppe = s.gruppe.trim(), herkunft = s.herkunft.trim(), hinweis = s.hinweis.trim())
        if (alt == null) {
            aendern { it.copy(stichworte = it.stichworte + neu) }
        } else {
            val betroffen = if (alt != wort) _daten.value.einsaetze.count { it.stichwort == alt } else 0
            aendern { d ->
                d.copy(
                    stichworte = d.stichworte.map { if (it.stichwort == alt) neu else it },
                    einsaetze = if (alt == wort) d.einsaetze
                    else d.einsaetze.map { if (it.stichwort == alt) it.copy(stichwort = wort) else it },
                )
            }
            if (betroffen > 0) meldung("In $betroffen Einsätzen aktualisiert")
        }
        return null
    }

    fun stichwortEntfernen(wort: String) {
        aendern { d -> d.copy(stichworte = d.stichworte.filterNot { it.stichwort == wort }) }
    }

    fun stichworteSortieren() {
        aendern { d -> d.copy(stichworte = d.stichworte.sortedBy { it.stichwort.lowercase() }) }
    }

    // ------------------------------------------------------------ Export / Import

    fun excelExportieren(ausgabe: Ausgabe) = imHintergrund("Export fehlgeschlagen") {
        val d = _daten.value
        if (ausgabe.schreiben(ExcelExport.schreiben(d))) meldung("Excel-Datei gespeichert (${d.einsaetze.size} Einsätze)")
    }

    fun backupSpeichern(ausgabe: Ausgabe) = imHintergrund("Backup fehlgeschlagen") {
        val d = _daten.value
        if (ausgabe.schreiben(backupInhalt(d))) {
            meldung("Backup gespeichert (${d.einsaetze.size} Einsätze${if (backupPasswortAn) ", mit Passwort" else ""})")
        }
    }

    // ------------------------------------------------------------ Backup mit Passwort

    /** Werden Backups (gespeicherte und automatische) mit Passwort verschlüsselt? */
    var backupPasswortAn by mutableStateOf(prefs.text(Schalter.BACKUP_SCHLUESSEL, "").isNotEmpty())
        private set

    private fun backupSchluessel(): Verschluesselung.Schluessel? =
        Verschluesselung.Schluessel.ausText(prefs.text(Schalter.BACKUP_SCHLUESSEL, ""))

    /** Inhalt eines Backups: JSON – mit Passwort verschlüsselt, wenn eingeschaltet. */
    private fun backupInhalt(d: AppDaten): ByteArray {
        val json = JsonFormat.schreiben(d).encodeToByteArray()
        val s = backupSchluessel() ?: return json
        return Verschluesselung.verschluesseln(json, s).encodeToByteArray()
    }

    /** Prüft das neue Passwort; null = in Ordnung. */
    fun passwortPruefen(passwort: String, wiederholung: String): String? = when {
        passwort.length < Verschluesselung.MINDESTLAENGE -> "Mindestens ${Verschluesselung.MINDESTLAENGE} Zeichen"
        passwort.isBlank() -> "Bitte ein Passwort eingeben"
        passwort != wiederholung -> "Die beiden Passwörter sind nicht gleich"
        else -> null
    }

    /** Schaltet Backups mit Passwort ein (oder ändert das Passwort). Gemerkt wird nur der abgeleitete Schlüssel. */
    fun backupPasswortSetzen(passwort: String, wiederholung: String): String? {
        passwortPruefen(passwort, wiederholung)?.let { return it }
        val warAn = backupPasswortAn
        imHintergrund("Passwort konnte nicht gesetzt werden") {
            val s = Verschluesselung.schluessel(passwort)
            withContext(Dispatchers.Main) {
                prefs.setzen(Schalter.BACKUP_SCHLUESSEL to s.alsText())
                backupPasswortAn = true
                meldung(if (warAn) "Neues Backup-Passwort gilt ab jetzt" else "Backups werden ab jetzt mit Passwort verschlüsselt")
                if (sicherungAn) sicherungJetzt(melden = false)
            }
        }
        return null
    }

    fun backupPasswortAus() {
        prefs.setzen(Schalter.BACKUP_SCHLUESSEL to null)
        backupPasswortAn = false
        meldung("Backups werden wieder ohne Passwort gespeichert")
        if (sicherungAn) sicherungJetzt(melden = false)
    }

    /** Verschlüsselte Datei, die auf ihr Passwort wartet. */
    var passwortAbfrage by mutableStateOf<PasswortAbfrage?>(null)
        private set

    fun passwortEingeben(passwort: String) {
        val a = passwortAbfrage ?: return
        imHintergrund("Datei konnte nicht geöffnet werden") {
            val klar = try {
                Verschluesselung.entschluesseln(a.text, passwort)
            } catch (_: FalschesPasswort) {
                withContext(Dispatchers.Main) { passwortAbfrage = a.copy(fehler = "Falsches Passwort oder beschädigte Datei") }
                return@imHintergrund
            }
            withContext(Dispatchers.Main) { passwortAbfrage = null }
            textPruefen(klar.decodeToString())
        }
    }

    fun passwortAbbrechen() {
        passwortAbfrage = null
    }

    /** Liest eine Datei: Excel (.xlsx), Backup (.json, auch mit Passwort), Einladung oder Einsätze von Kollegen. */
    fun dateiPruefen(eingabe: Eingabe) = imHintergrund("Datei konnte nicht gelesen werden") {
        val bytes = eingabe.lesen()
        val istZip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        if (istZip) {
            val paket = ExcelImport.lesen(bytes)
            if (paket.leer) error("In der Datei wurden keine Einsätze oder Stammdaten gefunden")
            val vorschau = excelVorschau(paket)
            withContext(Dispatchers.Main) { importVorschau = vorschau }
            return@imHintergrund
        }
        val text = bytes.decodeToString().removePrefix("\uFEFF")
        if (Verschluesselung.istVerschluesselt(text)) {
            val h = Verschluesselung.huelle(text)
            // Eigene Backups dieses Handys gehen ohne Passwort auf (der Schlüssel ist gemerkt).
            val s = backupSchluessel()
            val klar = if (s != null && h.passt(s)) {
                try {
                    Verschluesselung.entschluesseln(h, s)
                } catch (_: FalschesPasswort) {
                    null
                }
            } else {
                null
            }
            if (klar != null) {
                textPruefen(klar.decodeToString())
            } else {
                withContext(Dispatchers.Main) { passwortAbfrage = PasswortAbfrage(text) }
            }
            return@imHintergrund
        }
        textPruefen(text)
    }

    private suspend fun textPruefen(text: String) {
        val einladung = Einladung.lesen(text)
        when {
            einladung != null -> withContext(Dispatchers.Main) { einladungVorschau = einladung }
            Einladung.istEinladung(text) -> error("Die Einladung ist beschädigt")
            EinsatzPaket.istPaket(text) -> {
                val paket = EinsatzPaket.lesen(text)
                if (paket.einsaetze.isEmpty()) error("In der Datei sind keine Einsätze")
                val von = paket.von.ifBlank { "Kollegen" }
                val vorschau = excelVorschau(
                    ImportPaket(paket.einsaetze, emptyMap(), paket.besatzung, emptyList(), ohneNummer = 0),
                    herkunft = "Von $von",
                ).copy(von = von)
                withContext(Dispatchers.Main) { importVorschau = vorschau }
            }
            JsonFormat.istBackup(text) -> {
                val vorschau = ImportVorschau.Backup(JsonFormat.lesen(text), JsonFormat.exportZeitpunkt(text))
                withContext(Dispatchers.Main) { importVorschau = vorschau }
            }
            else -> error("Unbekanntes Dateiformat (erwartet .xlsx, Backup, Einladung oder Einsätze)")
        }
    }

    private fun excelVorschau(p: ImportPaket, herkunft: String = "Aus Excel-Import"): ImportVorschau.Excel {
        val d = _daten.value
        // Doppelt ist ein Einsatz mit gleicher Nummer am gleichen Tag – oder mit gleichem Tag und
        // gleicher Alarmzeit (falls die Nummer in einer der Dateien anders geschrieben ist).
        val schluessel = d.einsaetze.flatMap { einsatzSchluessel(it) }.toHashSet()
        val neu = mutableListOf<Einsatz>()
        var doppelt = 0
        for (e in p.einsaetze) {
            val k = einsatzSchluessel(e)
            if (k.any { it in schluessel }) {
                doppelt++
            } else {
                neu += e
                schluessel.addAll(k)
            }
        }
        val dienstBeginne = d.dienste.map { it.beginn }.toHashSet()
        val neueDienste = p.dienste.filter { dienstBeginne.add(it.beginn) }
        // Wie die Auswahllisten der Vorlage: verwendete Werte gehören in die Stammdaten.
        val listen = ListenTyp.entries.associateWith { typ ->
            val werte = p.listen[typ].orEmpty().toMutableList()
            neu.forEach { e ->
                typ.werte(e).map { it.trim() }.filter { it.isNotEmpty() }.forEach { w -> if (!werte.enthaeltWert(w)) werte += w }
            }
            werte.toList()
        }
        val stichworte = p.stichworte.toMutableList()
        neu.map { it.stichwort.trim() }.filter { it.isNotEmpty() }.forEach { w ->
            if (stichworte.none { it.stichwort.gleichWie(w) }) stichworte += Stichwort(w, herkunft = herkunft)
        }
        val neueListen = ListenTyp.entries.sumOf { typ ->
            listen.getValue(typ).count { !d.liste(typ).enthaeltWert(it) }
        }
        val neuePersonen = p.besatzung.count { neuP -> d.besatzung.none { it.name.gleichWie(neuP.name) } }
        val neueStichworte = stichworte.count { s -> d.stichworte.none { it.stichwort.gleichWie(s.stichwort) } }
        return ImportVorschau.Excel(p, neu, doppelt, listen, stichworte, neueListen, neuePersonen, neueStichworte, neueDienste)
    }

    fun importUebernehmen() {
        val v = importVorschau
        when (v) {
            is ImportVorschau.Excel -> {
                aendern { d ->
                    var neu = d.copy(einsaetze = d.einsaetze + v.neueEinsaetze)
                    ListenTyp.entries.forEach { typ ->
                        val liste = neu.liste(typ).toMutableList()
                        v.listen[typ].orEmpty().forEach { if (!liste.enthaeltWert(it)) liste += it }
                        neu = neu.mitListe(typ, liste)
                    }
                    val besatzung = neu.besatzung.toMutableList()
                    v.paket.besatzung.forEach { p ->
                        val i = besatzung.indexOfFirst { it.name.gleichWie(p.name) }
                        if (i < 0) besatzung += p
                        else if (besatzung[i].qualifikation.isBlank() && p.qualifikation.isNotBlank()) {
                            besatzung[i] = besatzung[i].copy(qualifikation = p.qualifikation)
                        }
                    }
                    val stichworte = neu.stichworte.toMutableList()
                    v.stichworte.forEach { s ->
                        if (stichworte.none { it.stichwort.gleichWie(s.stichwort) }) stichworte += s
                    }
                    neu.copy(besatzung = besatzung, stichworte = stichworte, dienste = neu.dienste + v.neueDienste)
                }
                meldung(
                    if (v.von != null) {
                        (if (v.neueEinsaetze.size == 1) "1 Einsatz" else "${v.neueEinsaetze.size} Einsätze") + " von ${v.von} übernommen"
                    } else {
                        "${v.neueEinsaetze.size} Einsätze importiert" +
                            (if (v.neueDienste.isNotEmpty()) ", ${v.neueDienste.size} Dienste" else "")
                    },
                )
            }
            is ImportVorschau.Backup -> {
                // Der Papierkorb gehört zu diesem Handy und bleibt.
                aendern { d -> v.daten.copy(papierkorb = d.papierkorb) }
                meldung("Backup wiederhergestellt (${v.daten.einsaetze.size} Einsätze)")
            }
            null -> Unit
        }
        if (v != null) {
            ersterStart = false
            listeWaehlen = false
        }
        importVorschau = null
    }

    fun importVerwerfen() {
        importVorschau = null
    }

    private fun imHintergrund(fehlerText: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            arbeitet = true
            try {
                withContext(Dispatchers.IO) { block() }
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                meldung("$fehlerText: ${ex.message ?: ex::class.simpleName}")
            } finally {
                arbeitet = false
            }
        }
    }

    // Steht am Ende der Klasse: Beim Laden sind so alle Eigenschaften schon angelegt.
    init {
        viewModelScope.launch {
            val (d, e) = withContext(Dispatchers.IO) {
                ersterStart = !speicher.vorhanden()
                speicher.laden() to ablage.laden()
            }
            _daten.value = d
            // Was länger als 30 Tage im Papierkorb liegt, verschwindet jetzt endgültig.
            val aufgeraeumt = d.papierkorbAufraeumen(jetztMillis())
            if (aufgeraeumt !== d) aendern { aufgeraeumt }
            if (ersterStart && angemeldet) listeWaehlen = true
            if (e != null) {
                entwurfStart = if (e.neu) null else d.einsaetze.firstOrNull { it.id == e.einsatz.id }
                // Ein laufender Einsatz ist kein vergessener Entwurf: er wartet im Hintergrund.
                entwurfWiederhergestellt = !e.laufend
                editorSichtbar = !e.laufend || editorGewuenscht
            }
            editorGewuenscht = false
            geladen = true
            fristenPlanen()
            cloud.laden()
            schnellaktionWartet?.let {
                schnellaktionWartet = null
                schnellaktion(it)
            }
            if (sicherungAn) sicherungAnstossen()
        }
    }
}

/** Längster Alarmtext, der aus „Teilen“ übernommen wird. */
private const val ALARMTEXT_HOECHSTENS_ZEICHEN = 4000
private const val P_UPDATE = "update_gefunden"
private const val P_GEPRUEFT = "update_geprueft"
private const val P_AUTOMATISCH = "update_automatisch"
private const val P_AUSGEBLENDET = "update_ausgeblendet"
private const val P_GESEHEN = "neuigkeiten_gesehen"
private const val P_KONTO = "konto"
private const val P_ANGEMELDET = "angemeldet"
private const val P_DARSTELLUNG = "darstellung"
private const val P_AKZENT = "akzent"
private const val P_SCHRIFT = "schrift"
private const val P_SORTIERUNG = "sortierung"
private const val P_NACHT = "nachtmodus"
private const val P_NACHT_VON = "nacht_von"
private const val P_NACHT_BIS = "nacht_bis"
private const val P_BUNT = "bunte_karten"
private const val P_GROSS = "grosse_knoepfe"
private const val P_FESTLICH_AUS = "neujahr_aus"

/** Wann „Automatisch“ in den Nachtdienst-Modus wechselt, wenn nichts anderes gewählt ist. */
private const val NACHT_VON = "21:00"
private const val NACHT_BIS = "06:00"

/** Eine Uhrzeit im Alarmtext gilt als Alarmzeit, wenn sie höchstens so lange zurückliegt. */
private const val ALARMTEXT_HOECHSTENS_MIN = 3 * 60

/** Was „Konto und alle Daten löschen“ zurücksetzt ("Was ist neu" gesehen bleibt – das ist kein Inhalt). */
private val GELOESCHTE_EINSTELLUNGEN = listOf(
    P_KONTO, P_ANGEMELDET, P_DARSTELLUNG, P_AKZENT, P_SCHRIFT, P_SORTIERUNG,
    P_NACHT, P_NACHT_VON, P_NACHT_BIS, P_BUNT, P_GROSS, P_FESTLICH_AUS, P_UPDATE, P_GEPRUEFT, P_AUTOMATISCH, P_AUSGEBLENDET,
    UpdateSchluessel.STILL, UpdateSchluessel.STILL_ZEIT, UpdateSchluessel.STILL_FEHLER,
) + Schalter.ALLE

/** Schnellaktionen (App-Symbol gedrückt halten, Widget, iPhone-Home-Bildschirm). */
const val SCHNELL_START = "start"
const val SCHNELL_DIENST = "dienst"
const val SCHNELL_BEARBEITEN = "bearbeiten:"

/** Aus einer Erinnerung: „Fortbildungen & Fristen“ öffnen. */
const val SCHNELL_FRISTEN = "fristen"

/** So lange nach einer Änderung wird mit der automatischen Sicherung gewartet. */
private const val SICHERUNG_WARTEN_MS = 3_000L

private fun alarmAppsAus(text: String): Set<String> = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

/** Automatische Update-Suche höchstens so oft (und nach einem Ladefehler erst so spät wieder). */
private const val PRUEF_ABSTAND_MS = 60 * 60 * 1000L

/** So lange gilt eine eben gestartete Installation ohne Nachfrage als „läuft noch“. */
private const val STILL_WARTEN_MS = 60 * 1000L

const val ZUSTIMMUNG_FEHLT = "Bitte stimme der Datenschutzerklärung und den Nutzungsbedingungen zu."
