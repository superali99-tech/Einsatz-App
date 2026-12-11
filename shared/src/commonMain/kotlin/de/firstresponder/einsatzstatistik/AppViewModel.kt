package de.firstresponder.einsatzstatistik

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
import de.firstresponder.einsatzstatistik.data.Einsatz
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
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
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
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.kalenderTermin
import de.firstresponder.einsatzstatistik.logik.minutenIndex
import de.firstresponder.einsatzstatistik.logik.sicherungMonatsName
import de.firstresponder.einsatzstatistik.logik.vorbelegung
import de.firstresponder.einsatzstatistik.logik.zeitpunktAus
import de.firstresponder.einsatzstatistik.logik.zeitpunktText
import de.firstresponder.einsatzstatistik.logik.zuordnungLesen
import de.firstresponder.einsatzstatistik.logik.zuordnungText
import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.logik.jetztZeit
import de.firstresponder.einsatzstatistik.logik.naechsteEinsatznummer
import de.firstresponder.einsatzstatistik.logik.sortierSchluessel
import de.firstresponder.einsatzstatistik.plattform.AlarmApp
import de.firstresponder.einsatzstatistik.plattform.Ausgabe
import de.firstresponder.einsatzstatistik.plattform.Eingabe
import de.firstresponder.einsatzstatistik.plattform.KalenderInfo
import de.firstresponder.einsatzstatistik.plattform.Plattform
import de.firstresponder.einsatzstatistik.plattform.Schalter
import de.firstresponder.einsatzstatistik.plattform.Sperre
import de.firstresponder.einsatzstatistik.plattform.TeilDatei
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
    ) : ImportVorschau

    data class Backup(val daten: AppDaten, val zeitpunkt: Long?) : ImportVorschau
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
        ablage.setzen(null)
        editorSichtbar = false
        laufendHinweis = false
        importVorschau = null
        einladungVorschau = null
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

    /** Einladung zum Teilen: eigene Stammdaten, niemals Einsätze. */
    fun einladungErstellen(mitBesatzung: Boolean): String =
        Einladung.schreiben(konto?.name.orEmpty(), _daten.value, mitBesatzung)

    fun einladungsText(): String {
        val von = konto?.vorname?.let { " von $it" }.orEmpty()
        val link = if (plattform.updateRepo.isNotBlank()) {
            "\nDie App gibt es hier: ${Aktualisierung.ordnerSeite(plattform.updateRepo)}"
        } else {
            ""
        }
        return "Einladung$von zur Einsatz-App (First Responder · Einsatzstatistik).\n" +
            "1. App installieren$link\n" +
            "2. Registrieren (Telefonnummer, der Code erscheint in der App)\n" +
            "3. Die angehängte Datei „${Einladung.DATEINAME}“ mit der Einsatz-App öffnen – " +
            "dann hast du dieselben Fahrzeuge, Orte, Krankenhäuser und Stichwörter.\n" +
            "Einsätze werden nicht geteilt, die bleiben bei jedem auf dem eigenen Handy."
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
            arbeitet || angezeigterCode != null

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
        if (update != null) updateDialogOffen = true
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
                meldung("Version ${u.version} wird geladen …")
            }
            else -> {
                nachLadenInstallieren = true
                laden(u, still = false)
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
                else -> laden(u, still = true)
            }
        }
    }

    /** Lädt die neue Version. [still]: automatisch im Hintergrund (ohne Meldung). */
    private fun laden(u: VerfuegbaresUpdate, still: Boolean) {
        if (updateLaedt) return
        updateLaedt = true
        updateFortschritt = null
        updateFehler = null
        if (!still) meldung("Version ${u.version} wird geladen …")
        viewModelScope.launch {
            val fehler = try {
                plattform.updateLaden(u) { f -> viewModelScope.launch { updateFortschritt = f } }
                null
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                ex.message?.takeIf { it.isNotBlank() } ?: "Die neue Version konnte nicht geladen werden."
            }
            updateLaedt = false
            updateFortschritt = null
            if (update?.version != u.version) return@launch
            if (fehler != null) {
                updateFehler = fehler
                ladeFehler = u.version to jetztMillis()
                if (nachLadenInstallieren) meldung(fehler)
                nachLadenInstallieren = false
                return@launch
            }
            ladeFehler = null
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

    private fun aendern(transform: (AppDaten) -> AppDaten) {
        _daten.value = transform(_daten.value)
        Schreiber.ausfuehren(fehler = { ex -> meldung("Speichern fehlgeschlagen: ${ex.message}") }) {
            speicher.speichern(_daten.value)
        }
        sicherungAnstossen()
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
        aendern { d ->
            val vorhanden = d.einsaetze.any { it.id == fertig.id }
            d.copy(
                einsaetze = if (vorhanden) d.einsaetze.map { if (it.id == fertig.id) fertig else it }
                else d.einsaetze + fertig.copy(erstellt = jetzt)
            )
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
        entwurfStart = null
        entwurfWiederhergestellt = false
        ablage.setzen(null)
    }

    fun einsatzLoeschen(id: String) {
        val e = _daten.value.einsaetze.firstOrNull { it.id == id }
        aendern { d -> d.copy(einsaetze = d.einsaetze.filterNot { it.id == id }) }
        if (entwurf?.id == id) entwurfSchliessen()
        plattform.erinnerungEntfernen(id)
        kalenderEintragEntfernen(id)
        if (e != null) meldung("Einsatz ${e.nummer} gelöscht")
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
        aendern { d ->
            val liste = if (vorhanden) d.dienste.map { if (it.id == sauber.id) sauber else it } else d.dienste + sauber.copy(erstellt = jetztMs)
            d.copy(dienste = liste.sortedBy { it.beginn })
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
        aendern { x -> x.copy(dienste = x.dienste.map { if (it.id == d.id) fertig else it }) }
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
                plattform.sicherungSchreiben(JsonFormat.schreiben(d).encodeToByteArray(), SICHERUNG_DATEI, sicherungMonatsName(heute()))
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
        if (ausgabe.schreiben(JsonFormat.schreiben(d).encodeToByteArray())) {
            meldung("Backup gespeichert (${d.einsaetze.size} Einsätze)")
        }
    }

    /** Liest eine Datei: Excel (.xlsx), Backup (.json) oder Einladung von Kollegen (.json). */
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
        val einladung = Einladung.lesen(text)
        when {
            einladung != null -> withContext(Dispatchers.Main) { einladungVorschau = einladung }
            Einladung.istEinladung(text) -> error("Die Einladung ist beschädigt")
            JsonFormat.istBackup(text) -> {
                val vorschau = ImportVorschau.Backup(JsonFormat.lesen(text), JsonFormat.exportZeitpunkt(text))
                withContext(Dispatchers.Main) { importVorschau = vorschau }
            }
            else -> error("Unbekanntes Dateiformat (erwartet .xlsx, Backup oder Einladung)")
        }
    }

    private fun excelVorschau(p: ImportPaket): ImportVorschau.Excel {
        val d = _daten.value
        // Doppelt ist ein Einsatz mit gleicher Nummer am gleichen Tag – oder mit gleichem Tag und
        // gleicher Alarmzeit (falls die Nummer in einer der Dateien anders geschrieben ist).
        val schluessel = d.einsaetze.flatMap { importSchluessel(it) }.toHashSet()
        val neu = mutableListOf<Einsatz>()
        var doppelt = 0
        for (e in p.einsaetze) {
            val k = importSchluessel(e)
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
            if (stichworte.none { it.stichwort.gleichWie(w) }) stichworte += Stichwort(w, herkunft = "Aus Excel-Import")
        }
        val neueListen = ListenTyp.entries.sumOf { typ ->
            listen.getValue(typ).count { !d.liste(typ).enthaeltWert(it) }
        }
        val neuePersonen = p.besatzung.count { neuP -> d.besatzung.none { it.name.gleichWie(neuP.name) } }
        val neueStichworte = stichworte.count { s -> d.stichworte.none { it.stichwort.gleichWie(s.stichwort) } }
        return ImportVorschau.Excel(p, neu, doppelt, listen, stichworte, neueListen, neuePersonen, neueStichworte, neueDienste)
    }

    private fun importSchluessel(e: Einsatz): List<String> = buildList {
        val nummer = e.nummer.trim()
        if (nummer.isNotEmpty()) add("n|$nummer|${e.datum}")
        val zeit = e.alarmzeit.trim()
        if (e.datum.isNotBlank() && zeit.isNotEmpty()) add("z|${e.datum}|$zeit")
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
                    "${v.neueEinsaetze.size} Einsätze importiert" +
                        (if (v.neueDienste.isNotEmpty()) ", ${v.neueDienste.size} Dienste" else ""),
                )
            }
            is ImportVorschau.Backup -> {
                aendern { v.daten }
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
            if (ersterStart && angemeldet) listeWaehlen = true
            if (e != null) {
                entwurfStart = if (e.neu) null else d.einsaetze.firstOrNull { it.id == e.einsatz.id }
                // Ein laufender Einsatz ist kein vergessener Entwurf: er wartet im Hintergrund.
                entwurfWiederhergestellt = !e.laufend
                editorSichtbar = !e.laufend || editorGewuenscht
            }
            editorGewuenscht = false
            geladen = true
            schnellaktionWartet?.let {
                schnellaktionWartet = null
                schnellaktion(it)
            }
            if (sicherungAn) sicherungAnstossen()
        }
    }
}

private const val P_UPDATE = "update_gefunden"
private const val P_GEPRUEFT = "update_geprueft"
private const val P_AUTOMATISCH = "update_automatisch"
private const val P_AUSGEBLENDET = "update_ausgeblendet"
private const val P_GESEHEN = "neuigkeiten_gesehen"
private const val P_KONTO = "konto"
private const val P_ANGEMELDET = "angemeldet"
private const val P_DARSTELLUNG = "darstellung"

/** Was „Konto und alle Daten löschen“ zurücksetzt ("Was ist neu" gesehen bleibt – das ist kein Inhalt). */
private val GELOESCHTE_EINSTELLUNGEN = listOf(
    P_KONTO, P_ANGEMELDET, P_DARSTELLUNG, P_UPDATE, P_GEPRUEFT, P_AUTOMATISCH, P_AUSGEBLENDET,
    UpdateSchluessel.STILL, UpdateSchluessel.STILL_ZEIT, UpdateSchluessel.STILL_FEHLER,
) + Schalter.ALLE

/** Schnellaktionen (App-Symbol gedrückt halten, Widget, iPhone-Home-Bildschirm). */
const val SCHNELL_START = "start"
const val SCHNELL_DIENST = "dienst"
const val SCHNELL_BEARBEITEN = "bearbeiten:"

/** So lange nach einer Änderung wird mit der automatischen Sicherung gewartet. */
private const val SICHERUNG_WARTEN_MS = 3_000L

private fun alarmAppsAus(text: String): Set<String> = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

/** Automatische Update-Suche höchstens so oft (und nach einem Ladefehler erst so spät wieder). */
private const val PRUEF_ABSTAND_MS = 60 * 60 * 1000L

/** So lange gilt eine eben gestartete Installation ohne Nachfrage als „läuft noch“. */
private const val STILL_WARTEN_MS = 60 * 1000L

const val ZUSTIMMUNG_FEHLT = "Bitte stimme der Datenschutzerklärung und den Nutzungsbedingungen zu."
