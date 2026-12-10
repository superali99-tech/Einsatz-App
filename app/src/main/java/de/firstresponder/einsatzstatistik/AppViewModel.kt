package de.firstresponder.einsatzstatistik

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.firstresponder.einsatzstatistik.benachrichtigung.EinsatzBenachrichtigung
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Entwurf
import de.firstresponder.einsatzstatistik.data.JsonFormat
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Schreiber
import de.firstresponder.einsatzstatistik.data.Speicher
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.data.enthaeltWert
import de.firstresponder.einsatzstatistik.data.gleichWie
import de.firstresponder.einsatzstatistik.excel.ExcelExport
import de.firstresponder.einsatzstatistik.excel.ExcelImport
import de.firstresponder.einsatzstatistik.excel.ImportPaket
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.alsText
import de.firstresponder.einsatzstatistik.logik.naechsteEinsatznummer
import de.firstresponder.einsatzstatistik.logik.sortierSchluessel
import de.firstresponder.einsatzstatistik.update.Aktualisierung
import de.firstresponder.einsatzstatistik.update.Pruefergebnis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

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
    ) : ImportVorschau

    data class Backup(val daten: AppDaten, val zeitpunkt: Long?) : ImportVorschau
}

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val speicher = Speicher(app.filesDir)
    private val prefs = app.getSharedPreferences("einstellungen", Context.MODE_PRIVATE)

    /** Der Entwurf gehört dem ganzen Prozess, damit auch die Benachrichtigungs-Knöpfe ihn ändern können. */
    private val ablage = Entwuerfe.ablage(app)

    private val _daten = MutableStateFlow(AppDaten())
    val daten: StateFlow<AppDaten> = _daten.asStateFlow()

    var geladen by mutableStateOf(false)
        private set

    private val _meldungen = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val meldungen: SharedFlow<String> = _meldungen

    var darstellung by mutableStateOf(
        Darstellung.entries.firstOrNull { it.schluessel == prefs.getString("darstellung", null) }
            ?: Darstellung.DUNKEL
    )
        private set

    // ------------------------------------------------------------ Einsatz-Editor

    val entwurf: Einsatz? get() = ablage.zustand?.einsatz
    val entwurfIstNeu: Boolean get() = ablage.zustand?.neu == true

    /** Einsatz findet gerade statt (Benachrichtigung aktiv, darf im Hintergrund warten). */
    val entwurfLaeuft: Boolean get() = ablage.zustand?.laufend == true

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

    init {
        viewModelScope.launch {
            val (d, e) = withContext(Dispatchers.IO) { speicher.laden() to ablage.laden() }
            _daten.value = d
            if (e != null) {
                entwurfStart = if (e.neu) null else d.einsaetze.firstOrNull { it.id == e.einsatz.id }
                // Ein laufender Einsatz ist kein vergessener Entwurf: er wartet im Hintergrund.
                entwurfWiederhergestellt = !e.laufend
                editorSichtbar = !e.laufend || editorGewuenscht
            }
            editorGewuenscht = false
            geladen = true
        }
    }

    fun meldung(text: String) {
        _meldungen.tryEmit(text)
    }

    fun darstellungSetzen(d: Darstellung) {
        darstellung = d
        prefs.edit().putString("darstellung", d.schluessel).apply()
    }

    // ------------------------------------------------------------ Updates & Neuigkeiten

    /** Gefundene neuere Version (bleibt bis zum Update gespeichert). */
    var update by mutableStateOf(
        prefs.getString(P_UPDATE, null)?.let { Aktualisierung.ausGespeichert(it) }
            ?.takeIf { Aktualisierung.istNeuer(it.version, BuildConfig.VERSION_NAME) }
    )
        private set
    var updateDialogOffen by mutableStateOf(false)
        private set
    var updateSucht by mutableStateOf(false)
        private set
    var updateStatus by mutableStateOf<String?>(null)
        private set
    var updateZuletztGeprueft by mutableStateOf(prefs.getLong(P_GEPRUEFT, 0L))
        private set
    var automatischeUpdates by mutableStateOf(prefs.getBoolean(P_AUTOMATISCH, true))
        private set

    /** Version, deren Hinweis-Banner weggetippt wurde. */
    var updateAusgeblendet by mutableStateOf(prefs.getString(P_AUSGEBLENDET, null))
        private set
    var neuigkeitenZeigen by mutableStateOf(false)
        private set

    /** Beim Öffnen der App: höchstens zweimal am Tag still nachsehen. */
    fun updateAutomatischPruefen() {
        if (!automatischeUpdates) return
        if (System.currentTimeMillis() - updateZuletztGeprueft < 12 * 60 * 60 * 1000L) return
        updatePruefen(still = true)
    }

    fun updatePruefen(still: Boolean = false) {
        if (updateSucht) return
        updateSucht = true
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) {
                Aktualisierung.abrufen(BuildConfig.UPDATE_REPO, BuildConfig.VERSION_NAME)
            }
            updateSucht = false
            val jetzt = System.currentTimeMillis()
            when (r) {
                is Pruefergebnis.Neu -> {
                    update = r.update
                    updateZuletztGeprueft = jetzt
                    prefs.edit().putString(P_UPDATE, Aktualisierung.alsJson(r.update)).putLong(P_GEPRUEFT, jetzt).apply()
                    updateStatus = "Version ${r.update.version} ist verfügbar."
                    if (!still) updateDialogOffen = true
                }
                Pruefergebnis.Aktuell -> {
                    update = null
                    updateZuletztGeprueft = jetzt
                    prefs.edit().remove(P_UPDATE).putLong(P_GEPRUEFT, jetzt).apply()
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
        prefs.edit().putBoolean(P_AUTOMATISCH, an).apply()
        if (an) updateAutomatischPruefen()
    }

    fun updateAnsehen() {
        if (update != null) updateDialogOffen = true
    }

    fun updateDialogSchliessen() {
        updateDialogOffen = false
    }

    /** Banner für diese Version ausblenden (unter "Mehr" bleibt der Hinweis). */
    fun updateAusblenden() {
        val v = update?.version ?: return
        updateAusgeblendet = v
        prefs.edit().putString(P_AUSGEBLENDET, v).apply()
    }

    /** Nach einem Update einmal zeigen, was neu ist (nicht bei der Erstinstallation). */
    fun neuigkeitenPruefen(istUpdate: Boolean) {
        val gesehen = prefs.getInt(P_GESEHEN, 0)
        if (BuildConfig.VERSION_CODE <= gesehen) return
        if (gesehen > 0 || istUpdate) {
            neuigkeitenZeigen = true
        } else {
            prefs.edit().putInt(P_GESEHEN, BuildConfig.VERSION_CODE).apply()
        }
    }

    fun neuigkeitenOeffnen() {
        neuigkeitenZeigen = true
    }

    fun neuigkeitenGesehen() {
        neuigkeitenZeigen = false
        prefs.edit().putInt(P_GESEHEN, BuildConfig.VERSION_CODE).apply()
    }

    private fun aendern(transform: (AppDaten) -> AppDaten) {
        _daten.value = transform(_daten.value)
        Schreiber.ausfuehren(fehler = { ex -> meldung("Speichern fehlgeschlagen: ${ex.message}") }) {
            speicher.speichern(_daten.value)
        }
    }

    /** Neuer Einsatz – oder zurück zum laufenden, falls einer im Hintergrund wartet. */
    fun neuerEinsatz() {
        if (ablage.zustand != null) {
            editorSichtbar = true
            return
        }
        val d = _daten.value
        val zuletzt = d.einsaetze.maxByOrNull { it.sortierSchluessel() }
        val e = Einsatz(
            nummer = naechsteEinsatznummer(d.einsaetze),
            datum = LocalDate.now().alsIso(),
            // Meist fährt man dasselbe Fahrzeug wie beim letzten Mal.
            eigenesFahrzeug = zuletzt?.eigenesFahrzeug.orEmpty(),
        )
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
        if (an && e.alarmzeit.isBlank()) e = e.copy(alarmzeit = jetztText(), datum = LocalDate.now().alsIso())
        ablage.setzen(z.copy(einsatz = e, laufend = an))
    }

    /** "Jetzt" bei der Alarmzeit eines neuen Einsatzes von heute: der Einsatz läuft gerade. */
    fun alarmJetzt(zeit: String) {
        val z = ablage.zustand ?: return
        val e = z.einsatz.copy(alarmzeit = zeit)
        val laeuft = z.laufend || (z.neu && e.datum == LocalDate.now().alsIso())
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
        EinsatzBenachrichtigung.aktualisieren(getApplication(), ablage.zustand, erzwingen = true)
    }

    private fun jetztText(): String = LocalTime.now().withSecond(0).withNano(0).alsText()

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
        val jetzt = System.currentTimeMillis()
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
        meldung(if (warNeu) "Einsatz ${fertig.nummer} gespeichert" else "Änderungen gespeichert")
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
        if (e != null) meldung("Einsatz ${e.nummer} gelöscht")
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
        aendern { it.mitListe(typ, it.liste(typ).sortedWith(String.CASE_INSENSITIVE_ORDER)) }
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

    fun excelExportieren(uri: Uri) = imHintergrund("Export fehlgeschlagen") { ctx ->
        val d = _daten.value
        ausgabe(ctx, uri).use { ExcelExport.schreiben(d, it) }
        meldung("Excel-Datei gespeichert (${d.einsaetze.size} Einsätze)")
    }

    fun backupSpeichern(uri: Uri) = imHintergrund("Backup fehlgeschlagen") { ctx ->
        val d = _daten.value
        ausgabe(ctx, uri).use { it.write(JsonFormat.schreiben(d).toByteArray(Charsets.UTF_8)) }
        meldung("Backup gespeichert (${d.einsaetze.size} Einsätze)")
    }

    /** "wt" leert eine vorhandene Datei; nicht jeder Speicheranbieter kennt den Modus, dann "w". */
    private fun ausgabe(ctx: Context, uri: Uri): java.io.OutputStream {
        val strom = try {
            ctx.contentResolver.openOutputStream(uri, "wt")
        } catch (_: Exception) {
            null
        } ?: ctx.contentResolver.openOutputStream(uri, "w")
        return strom ?: error("Datei kann nicht geschrieben werden")
    }

    fun dateiPruefen(uri: Uri) = imHintergrund("Datei konnte nicht gelesen werden") { ctx ->
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Datei kann nicht geöffnet werden")
        val istZip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        val vorschau = if (istZip) {
            val paket = ExcelImport.lesen(bytes.inputStream())
            if (paket.leer) error("In der Datei wurden keine Einsätze oder Stammdaten gefunden")
            excelVorschau(paket)
        } else {
            val text = bytes.toString(Charsets.UTF_8)
            if (!JsonFormat.istBackup(text)) error("Unbekanntes Dateiformat (erwartet .xlsx oder Backup .json)")
            ImportVorschau.Backup(JsonFormat.lesen(text), JsonFormat.exportZeitpunkt(text))
        }
        withContext(Dispatchers.Main) { importVorschau = vorschau }
    }

    private fun excelVorschau(p: ImportPaket): ImportVorschau.Excel {
        val d = _daten.value
        val schluessel = d.einsaetze.map { it.nummer.trim() + "|" + it.datum }.toHashSet()
        val neu = mutableListOf<Einsatz>()
        var doppelt = 0
        for (e in p.einsaetze) {
            if (schluessel.add(e.nummer.trim() + "|" + e.datum)) neu += e else doppelt++
        }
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
        return ImportVorschau.Excel(p, neu, doppelt, listen, stichworte, neueListen, neuePersonen, neueStichworte)
    }

    fun importUebernehmen() {
        when (val v = importVorschau) {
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
                    neu.copy(besatzung = besatzung, stichworte = stichworte)
                }
                meldung("${v.neueEinsaetze.size} Einsätze importiert")
            }
            is ImportVorschau.Backup -> {
                aendern { v.daten }
                meldung("Backup wiederhergestellt (${v.daten.einsaetze.size} Einsätze)")
            }
            null -> Unit
        }
        importVorschau = null
    }

    fun importVerwerfen() {
        importVorschau = null
    }

    private fun imHintergrund(fehlerText: String, block: suspend (Context) -> Unit) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            arbeitet = true
            try {
                withContext(Dispatchers.IO) { block(ctx) }
            } catch (ex: Exception) {
                meldung("$fehlerText: ${ex.message ?: ex.javaClass.simpleName}")
            } finally {
                arbeitet = false
            }
        }
    }
}

private const val P_UPDATE = "update_gefunden"
private const val P_GEPRUEFT = "update_geprueft"
private const val P_AUTOMATISCH = "update_automatisch"
private const val P_AUSGEBLENDET = "update_ausgeblendet"
private const val P_GESEHEN = "neuigkeiten_gesehen"
