package de.firstresponder.einsatzstatistik.ui

import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.material.icons.filled.Check
import de.firstresponder.einsatzstatistik.logik.monatNummer
import de.firstresponder.einsatzstatistik.logik.wochentagNummer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.layout.Box
import de.firstresponder.einsatzstatistik.logik.haeufigste
import de.firstresponder.einsatzstatistik.plattform.rememberTeilen
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import de.firstresponder.einsatzstatistik.plattform.rememberBenachrichtigungsErlaubnis
import de.firstresponder.einsatzstatistik.plattform.rememberStandortErlaubnis
import de.firstresponder.einsatzstatistik.logik.fehlendeAngaben
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Auswahl
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort
import de.firstresponder.einsatzstatistik.logik.MONATE
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE
import de.firstresponder.einsatzstatistik.logik.alarmstunde
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.alsText
import de.firstresponder.einsatzstatistik.logik.anfahrtMin
import de.firstresponder.einsatzstatistik.logik.ausrueckenMin
import de.firstresponder.einsatzstatistik.logik.datumDeutsch
import de.firstresponder.einsatzstatistik.logik.datumWert
import de.firstresponder.einsatzstatistik.logik.gesamtMin
import de.firstresponder.einsatzstatistik.logik.isoJahr
import de.firstresponder.einsatzstatistik.logik.kw
import de.firstresponder.einsatzstatistik.logik.qualifikation
import de.firstresponder.einsatzstatistik.logik.wochenart
import de.firstresponder.einsatzstatistik.logik.wochentag
import de.firstresponder.einsatzstatistik.logik.zahlAusText
import de.firstresponder.einsatzstatistik.logik.zahlEingabe
import de.firstresponder.einsatzstatistik.logik.zeitAus
import kotlinx.coroutines.launch
import de.firstresponder.einsatzstatistik.logik.jetztZeit

/** Offene Listenauswahl im Formular. */
private class Auswahlziel(
    val titel: String,
    val optionen: List<String>,
    val wert: String,
    val setzen: (String) -> Unit,
    val zusatz: (String) -> String? = { null },
    val neuText: ((String) -> String)? = null,
    val onNeu: ((String) -> Unit)? = null,
    val sucheFokus: Boolean = false,
    /** Meistbenutzte Einträge (oben unter „Häufig“). */
    val haeufig: List<String> = emptyList(),
)

private class Zeitziel(val titel: String, val wert: String, val setzen: (String) -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EinsatzEditor(vm: AppViewModel, daten: AppDaten, e: Einsatz, snackbar: SnackbarHostState) {
    val scope = rememberCoroutineScope()
    var verwerfenFragen by remember { mutableStateOf(false) }
    var loeschenFragen by remember { mutableStateOf(false) }
    var auswahl by remember { mutableStateOf<Auswahlziel?>(null) }
    var zeitZiel by remember { mutableStateOf<Zeitziel?>(null) }
    var datumOffen by remember { mutableStateOf(false) }
    var qualiFuer by remember { mutableStateOf<String?>(null) }
    var kmText by remember(e.id) { mutableStateOf(e.kilometer?.let { zahlEingabe(it) } ?: "") }
    // Kilometer können auch von außen kommen (GPS-Messung) – dann das Feld nachziehen.
    LaunchedEffect(e.kilometer) {
        if (zahlAusText(kmText) != e.kilometer) kmText = e.kilometer?.let { zahlEingabe(it) } ?: ""
    }
    val standort = rememberStandortErlaubnis()
    var verwerfenNeuFragen by remember { mutableStateOf(false) }
    var menueOffen by remember { mutableStateOf(false) }
    var vorlageSpeichernOffen by remember { mutableStateOf(false) }
    var vorlageWaehlenOffen by remember { mutableStateOf(false) }
    val teilen = rememberTeilen { vm.meldung(it) }

    // ------------------------------------------------------------ Benachrichtigung erlauben
    val erlaubnis = rememberBenachrichtigungsErlaubnis()
    val darfBenachrichtigen = erlaubnis.erlaubt
    // Beim Zurückkehren die Benachrichtigung auffrischen (sie lässt sich wegwischen).
    LifecycleResumeEffect(Unit) {
        vm.benachrichtigungErneuern()
        onPauseOrDispose { }
    }

    /** Fragt nach der Erlaubnis, sobald ein Einsatz läuft. */
    fun erlaubnisSicherstellen() {
        if (erlaubnis.erlaubt) return
        erlaubnis.anfragen { ok ->
            if (ok) {
                vm.benachrichtigungErneuern()
            } else {
                scope.launch {
                    val r = snackbar.showSnackbar(
                        "Ohne Erlaubnis gibt es keine Benachrichtigung – der Einsatz läuft trotzdem.",
                        actionLabel = "Einstellungen",
                        duration = SnackbarDuration.Long,
                    )
                    if (r == SnackbarResult.ActionPerformed) erlaubnis.einstellungenOeffnen()
                }
            }
        }
    }

    /** Änderung immer auf den aktuellen Entwurf anwenden. */
    fun mit(f: (Einsatz) -> Einsatz) {
        vm.entwurf?.let { vm.entwurfAendern(f(it)) }
    }

    fun schliessen() {
        when {
            // Ein laufender Einsatz wartet im Hintergrund weiter.
            vm.entwurfLaeuft -> vm.editorParken()
            vm.entwurfGeaendert -> verwerfenFragen = true
            else -> vm.entwurfSchliessen()
        }
    }

    fun speichern() {
        vm.entwurfSpeichern()?.let { fehler -> scope.launch { snackbar.showSnackbar(fehler) } }
    }

    ZurueckTaste { schliessen() }

    val gross = LocalGrosseKnoepfe.current
    val quali = remember(daten.besatzung) { daten.qualifikationen() }
    val gruppeVon = remember(daten.stichworte) { daten.stichworte.associate { it.stichwort to it.gruppe } }
    val doppelt = remember(daten.einsaetze, e.nummer, e.id) {
        val n = e.nummer.trim()
        if (n.isEmpty()) null else daten.einsaetze.firstOrNull { it.id != e.id && it.nummer.trim() == n }
    }

    fun listenAuswahl(typ: ListenTyp, titel: String, wert: String, setzen: (Einsatz, String) -> Einsatz) {
        auswahl = Auswahlziel(
            titel = titel,
            optionen = daten.liste(typ),
            wert = wert,
            setzen = { w -> mit { setzen(it, w) } },
            neuText = { "„$it“ als ${typ.einzahl} anlegen" },
            onNeu = { neu ->
                vm.listeHinzufuegen(typ, neu)
                val vorhanden = vm.daten.value.liste(typ).firstOrNull { it.equals(neu, ignoreCase = true) } ?: neu
                mit { setzen(it, vorhanden) }
                auswahl = null
            },
            sucheFokus = daten.liste(typ).size > 15,
            haeufig = haeufigste(daten.einsaetze) { typ.werte(it) },
        )
    }

    fun personAuswahl(index: Int) {
        auswahl = Auswahlziel(
            titel = "Person ${index + 1}",
            optionen = daten.besatzung.map { it.name },
            wert = e.personen[index],
            setzen = { w -> mit { it.mitPerson(index, w) } },
            zusatz = { name -> quali[name]?.ifBlank { "Qualifikation offen" } },
            neuText = { "„$it“ zur Besatzung hinzufügen" },
            onNeu = { name ->
                val fehler = vm.personSpeichern(null, Person(name))
                val vorhanden = vm.daten.value.besatzung.firstOrNull { it.name.equals(name, ignoreCase = true) }?.name ?: name
                mit { it.mitPerson(index, vorhanden) }
                auswahl = null
                if (fehler == null) qualiFuer = vorhanden
            },
            haeufig = haeufigste(daten.einsaetze, n = 6) { it.personen },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (vm.entwurfLaeuft) {
                        IconButton(onClick = { schliessen() }) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Im Hintergrund weiterlaufen lassen")
                        }
                    } else {
                        IconButton(onClick = { schliessen() }) { Icon(Icons.Filled.Close, contentDescription = "Schließen") }
                    }
                },
                title = {
                    Text(
                        when {
                            vm.entwurfLaeuft -> "Laufender Einsatz"
                            vm.entwurfIstNeu -> "Neuer Einsatz"
                            else -> "Einsatz bearbeiten"
                        },
                    )
                },
                actions = {
                    if (!vm.entwurfIstNeu) {
                        IconButton(onClick = { loeschenFragen = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Einsatz löschen")
                        }
                    } else if (vm.entwurfLaeuft) {
                        IconButton(onClick = { verwerfenNeuFragen = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Einsatz verwerfen")
                        }
                    }
                    if (!gross) {
                        TextButton(onClick = { speichern() }) {
                            Text("Speichern", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box {
                        IconButton(onClick = { menueOffen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Weitere Aktionen") }
                        DropdownMenu(expanded = menueOffen, onDismissRequest = { menueOffen = false }) {
                            if (vm.entwurfLaeuft && e.ende.isBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Cockpit (große Knöpfe)") },
                                    leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null) },
                                    onClick = { menueOffen = false; vm.cockpitOeffnen() },
                                )
                            }
                            if (daten.vorlagen.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Vorlage einsetzen …") },
                                    leadingIcon = { Icon(Icons.Filled.ContentPaste, contentDescription = null) },
                                    onClick = { menueOffen = false; vorlageWaehlenOffen = true },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Als Vorlage speichern …") },
                                leadingIcon = { Icon(Icons.Filled.BookmarkAdd, contentDescription = null) },
                                onClick = { menueOffen = false; vorlageSpeichernOffen = true },
                            )
                            if (!vm.entwurfIstNeu) {
                                DropdownMenuItem(
                                    text = { Text("An Besatzung senden") },
                                    leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                    onClick = {
                                        menueOffen = false
                                        vm.einsaetzeTeilen(listOf(e.id))?.let(teilen)
                                    },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
        bottomBar = {
            if (gross) {
                Surface(color = MaterialTheme.colorScheme.surface) {
                    GrosserKnopf(
                        Icons.Filled.Check,
                        "Speichern",
                        Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) { speichern() }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp)),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (vm.entwurfWiederhergestellt) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Restore, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text("Nicht gespeicherter Einsatz wurde wiederhergestellt.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            if (vm.entwurfLaeuft && e.ende.isBlank()) {
                CockpitKnopf(onClick = vm::cockpitOeffnen)
            }
            if (vm.entwurfIstNeu && daten.vorlagen.isNotEmpty()) {
                VorlagenLeiste(daten.vorlagen, onWahl = vm::vorlageAnwenden)
            }
            // Was noch fehlt – bei gespeicherten Einsätzen (z. B. nach einer Erinnerung) und nach dem Einsatzende.
            val fehlt = remember(e) { e.fehlendeAngaben() }
            if (fehlt.isNotEmpty() && (!vm.entwurfIstNeu || e.ende.isNotBlank())) FehltHinweis(fehlt)

            // ------------------------------------------------------------ Einsatz
            AbschnittKarte("Einsatz", icon = Icons.Filled.Badge) {
                OutlinedTextField(
                    value = e.nummer,
                    onValueChange = { v -> mit { it.copy(nummer = v) } },
                    label = { Text("Einsatznummer *") },
                    singleLine = true,
                    isError = e.nummer.isBlank() || doppelt != null,
                    supportingText = {
                        when {
                            e.nummer.isBlank() -> Text("Pflichtfeld – nur Einsätze mit Nummer zählen in der Statistik.")
                            doppelt != null -> Text("Nummer bereits vergeben (Einsatz vom ${datumDeutsch(doppelt.datum)}).")
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth(),
                )
                val datumWert = e.datumWert()
                KlickFeld(
                    label = "Datum",
                    wert = datumWert?.let { "${WOCHENTAGE[it.wochentagNummer - 1]}, ${datumDeutsch(e.datum)}" } ?: "",
                    platzhalter = "Datum wählen",
                    leadingIcon = Icons.Filled.Event,
                    onClick = { datumOffen = true },
                )
                KlickFeld(
                    label = "Einsatzstichwort",
                    wert = e.stichwort,
                    leadingIcon = Icons.Filled.LocalOffer,
                    supporting = gruppeVon[e.stichwort]?.takeIf { it.isNotBlank() },
                    trailing = leerenKnopf(e.stichwort) { mit { it.copy(stichwort = "") } },
                    onClick = {
                        auswahl = Auswahlziel(
                            titel = "Einsatzstichwort",
                            optionen = daten.stichworte.map { it.stichwort },
                            wert = e.stichwort,
                            setzen = { w -> mit { it.copy(stichwort = w) } },
                            zusatz = { gruppeVon[it] },
                            neuText = { "„$it“ zum Stichwortkatalog hinzufügen" },
                            onNeu = { neu ->
                                vm.stichwortSpeichern(null, Stichwort(neu, herkunft = "Eigene Ergänzung"))
                                val vorhanden = vm.daten.value.stichworte
                                    .firstOrNull { it.stichwort.equals(neu, ignoreCase = true) }?.stichwort ?: neu
                                mit { it.copy(stichwort = vorhanden) }
                                auswahl = null
                            },
                            sucheFokus = true,
                            haeufig = haeufigste(daten.einsaetze) { listOf(it.stichwort) },
                        )
                    },
                )
                KlickFeld(
                    label = "Alarmierung",
                    wert = e.alarmierung,
                    leadingIcon = Icons.Filled.NotificationsActive,
                    trailing = leerenKnopf(e.alarmierung) { mit { it.copy(alarmierung = "") } },
                    onClick = { listenAuswahl(ListenTyp.ALARMIERUNG, "Alarmierung", e.alarmierung) { x, w -> x.copy(alarmierung = w) } },
                )
                AuswahlChips("Einsatzart", Auswahl.EINSATZART, e.einsatzart) { w -> mit { it.copy(einsatzart = w) } }
                AuswahlChips("Sonderrechte", Auswahl.SONDERRECHTE, e.sonderrechte) { w -> mit { it.copy(sonderrechte = w) } }
            }

            // ------------------------------------------------------------ Zeiten
            AbschnittKarte("Zeiten", icon = Icons.Filled.Schedule, untertitel = "„Jetzt“ setzt die aktuelle Uhrzeit") {
                if (vm.entwurfIstNeu) {
                    LaufendZeile(
                        laufend = vm.entwurfLaeuft,
                        darfBenachrichtigen = darfBenachrichtigen,
                        onUmschalten = { an ->
                            vm.laufendSetzen(an)
                            if (an) erlaubnisSicherstellen()
                        },
                        onErlauben = { erlaubnisSicherstellen() },
                    )
                }
                ZeitZeile("Alarmzeit", e.alarmzeit, onOeffnen = {
                    zeitZiel = Zeitziel("Alarmzeit", e.alarmzeit) { w -> mit { it.copy(alarmzeit = w) } }
                }, onSetzen = { w -> mit { it.copy(alarmzeit = w) } }, onJetzt = { w ->
                    vm.alarmJetzt(w)
                    if (vm.entwurfLaeuft) erlaubnisSicherstellen()
                })
                ZeitZeile("Status 3 (Ausrücken)", e.status3, onOeffnen = {
                    zeitZiel = Zeitziel("Status 3", e.status3) { w -> mit { it.copy(status3 = w) } }
                }, onSetzen = { w -> mit { it.copy(status3 = w) } })
                ZeitZeile("Status 4 (Ankunft)", e.status4, onOeffnen = {
                    zeitZiel = Zeitziel("Status 4", e.status4) { w -> mit { it.copy(status4 = w) } }
                }, onSetzen = { w -> mit { it.copy(status4 = w) } })
                ZeitZeile("Ende", e.ende, onOeffnen = {
                    zeitZiel = Zeitziel("Ende", e.ende) { w -> mit { it.copy(ende = w) } }
                }, onSetzen = { w -> mit { it.copy(ende = w) } })
                BerechnetZeile(
                    listOf(
                        "Ausrücken" to (e.ausrueckenMin()?.let { "$it min" } ?: "–"),
                        "Anfahrt" to (e.anfahrtMin()?.let { "$it min" } ?: "–"),
                        "Gesamt" to (e.gesamtMin()?.let { "$it min" } ?: "–"),
                    ),
                )
            }

            // ------------------------------------------------------------ Patient
            AbschnittKarte("Patient", icon = Icons.Filled.Person, untertitel = "Keine Namen oder identifizierenden Angaben speichern") {
                AuswahlChips("Geschlecht", Auswahl.GESCHLECHT, e.geschlecht) { w -> mit { it.copy(geschlecht = w) } }
                AuswahlChips("Altersgruppe", Auswahl.ALTERSGRUPPE, e.altersgruppe) { w -> mit { it.copy(altersgruppe = w) } }
            }

            // ------------------------------------------------------------ Fahrzeuge
            AbschnittKarte("Fahrzeuge", icon = Icons.Filled.DirectionsCar) {
                KlickFeld(
                    label = "Eigenes Fahrzeug",
                    wert = e.eigenesFahrzeug,
                    trailing = leerenKnopf(e.eigenesFahrzeug) { mit { it.copy(eigenesFahrzeug = "") } },
                    onClick = { listenAuswahl(ListenTyp.DRK, "Eigenes Fahrzeug", e.eigenesFahrzeug) { x, w -> x.copy(eigenesFahrzeug = w) } },
                )
                KlickFeld(
                    label = "Übergabe Fahrzeug",
                    wert = e.uebergabeFahrzeug,
                    trailing = leerenKnopf(e.uebergabeFahrzeug) { mit { it.copy(uebergabeFahrzeug = "") } },
                    onClick = { listenAuswahl(ListenTyp.HLR, "Übergabe Fahrzeug", e.uebergabeFahrzeug) { x, w -> x.copy(uebergabeFahrzeug = w) } },
                )
                KlickFeld(
                    label = "Weiteres Fahrzeug",
                    wert = e.weiteresFahrzeug,
                    trailing = leerenKnopf(e.weiteresFahrzeug) { mit { it.copy(weiteresFahrzeug = "") } },
                    onClick = { listenAuswahl(ListenTyp.HLR, "Weiteres Fahrzeug", e.weiteresFahrzeug) { x, w -> x.copy(weiteresFahrzeug = w) } },
                )
                KlickFeld(
                    label = "RTH / ITH",
                    wert = e.rth,
                    trailing = leerenKnopf(e.rth) { mit { it.copy(rth = "") } },
                    onClick = { listenAuswahl(ListenTyp.RTH, "RTH / ITH", e.rth) { x, w -> x.copy(rth = w) } },
                )
            }

            // ------------------------------------------------------------ Einsatzort
            AbschnittKarte("Einsatzort", icon = Icons.Filled.Place) {
                KlickFeld(
                    label = "Ort",
                    wert = e.ort,
                    trailing = leerenKnopf(e.ort) { mit { it.copy(ort = "") } },
                    onClick = { listenAuswahl(ListenTyp.ORTE, "Ort / Dorf", e.ort) { x, w -> x.copy(ort = w) } },
                )
                OutlinedTextField(
                    value = e.adresse,
                    onValueChange = { v -> mit { it.copy(adresse = v) } },
                    label = { Text("Adresse (optional)") },
                    supportingText = { Text("Keine identifizierenden Adressen speichern.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = kmText,
                    onValueChange = { v ->
                        val sauber = v.filter { it.isDigit() || it == ',' || it == '.' }.take(9)
                        kmText = sauber
                        mit { it.copy(kilometer = zahlAusText(sauber)) }
                    },
                    label = { Text("Kilometer") },
                    suffix = { Text("km") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                GpsHinweis(
                    e = e,
                    gps = vm.entwurfGps,
                    misstGerade = vm.gpsAn && vm.entwurfIstNeu && vm.entwurfLaeuft,
                    erlaubnisFehlt = !standort.erteilt,
                    onErlauben = { standort.anfragen { } },
                    onUebernehmen = vm::gpsUebernehmen,
                )
            }

            // ------------------------------------------------------------ Besatzung
            AbschnittKarte("Besatzung", icon = Icons.Filled.Groups, untertitel = "Namen werden in den Stammdaten gepflegt") {
                for (i in 0..3) {
                    val name = e.personen[i]
                    KlickFeld(
                        label = "Person ${i + 1}",
                        wert = name,
                        supporting = if (name.isBlank()) null else (quali[name]?.ifBlank { "Qualifikation offen" } ?: "nicht in der Besatzungsliste"),
                        trailing = leerenKnopf(name) { mit { it.mitPerson(i, "") } },
                        onClick = { personAuswahl(i) },
                    )
                }
            }

            // ------------------------------------------------------------ Transport
            AbschnittKarte("Transport", icon = Icons.Filled.LocalHospital) {
                AuswahlChips("Transport", Auswahl.TRANSPORT, e.transport) { w -> mit { it.copy(transport = w) } }
                KlickFeld(
                    label = "Krankenhaus",
                    wert = e.krankenhaus,
                    trailing = leerenKnopf(e.krankenhaus) { mit { it.copy(krankenhaus = "") } },
                    onClick = { listenAuswahl(ListenTyp.KLINIKEN, "Krankenhaus", e.krankenhaus) { x, w -> x.copy(krankenhaus = w) } },
                )
            }

            // ------------------------------------------------------------ Material
            AbschnittKarte("Material", icon = Icons.Filled.Inventory2, untertitel = "Verbrauchtes – daraus wird die Liste zum Auffüllen") {
                MaterialFelder(e.material, daten.einsaetze) { m -> mit { it.copy(material = m) } }
            }

            // ------------------------------------------------------------ Notiz
            AbschnittKarte("Notiz", icon = Icons.Filled.EditNote, untertitel = "Erscheint auch in der Suche und im Excel-Export") {
                NotizFeld(e.notiz) { v -> mit { it.copy(notiz = v) } }
            }

            // ------------------------------------------------------------ Berechnete Felder
            AbschnittKarte(
                "Automatisch berechnet",
                icon = Icons.Filled.Functions,
                untertitel = "Wie die gelben Spalten der Excel-Tabelle",
            ) {
                val d = e.datumWert()
                BerechnetRaster(
                    listOf(
                        "Jahr" to (d?.year?.toString() ?: "–"),
                        "Monat" to (d?.let { MONATE[it.monatNummer - 1] } ?: "–"),
                        "ISO-Jahr / KW" to (if (d != null) "${e.isoJahr()} / KW ${e.kw()}" else "–"),
                        "Wochentag" to (e.wochentag()?.let { WOCHENTAGE[it - 1] } ?: "–"),
                        "Wochenart" to (e.wochenart() ?: "–"),
                        "Alarmstunde" to (e.alarmstunde()?.let { "$it Uhr" } ?: "–"),
                    ) + (0..3).mapNotNull { i ->
                        if (e.personen[i].isBlank()) null
                        else "Qualifikation ${i + 1}" to e.qualifikation(i, quali).ifBlank { "–" }
                    },
                )
            }
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = { speichern() }, modifier = Modifier.fillMaxWidth()) {
                Text("Einsatz speichern")
            }
        }
    }

    // ------------------------------------------------------------ Dialoge
    auswahl?.let { a ->
        ListenAuswahlDialog(
            titel = a.titel,
            optionen = a.optionen,
            gewaehlt = a.wert,
            onWahl = { w -> a.setzen(w); auswahl = null },
            onAbbrechen = { auswahl = null },
            zusatz = a.zusatz,
            neuAnlegenText = a.neuText,
            onNeu = a.onNeu,
            sucheFokussieren = a.sucheFokus,
            haeufig = a.haeufig,
        )
    }
    if (vorlageSpeichernOffen) {
        TextEingabeDialog(
            titel = "Als Vorlage speichern",
            label = "Name der Vorlage, z. B. „Sanitätsdienst Sportplatz“",
            initial = listOf(e.stichwort, e.ort).filter { it.isNotBlank() }.joinToString(" · "),
            onOk = { name ->
                val fehler = vm.vorlageSpeichern(name)
                if (fehler == null) vorlageSpeichernOffen = false
                fehler
            },
            onAbbrechen = { vorlageSpeichernOffen = false },
        )
    }
    if (vorlageWaehlenOffen) {
        VorlageWaehlenDialog(
            vorlagen = daten.vorlagen,
            onWahl = { id -> vorlageWaehlenOffen = false; vm.vorlageAnwenden(id) },
            onAbbrechen = { vorlageWaehlenOffen = false },
        )
    }
    zeitZiel?.let { z ->
        ZeitDialog(
            titel = z.titel,
            initial = zeitAus(z.wert),
            onOk = { t -> z.setzen(t.alsText()); zeitZiel = null },
            onAbbrechen = { zeitZiel = null },
        )
    }
    if (datumOffen) {
        DatumDialog(
            initial = e.datumWert(),
            onOk = { d -> mit { it.copy(datum = d.alsIso()) }; datumOffen = false },
            onAbbrechen = { datumOffen = false },
        )
    }
    qualiFuer?.let { name ->
        QualifikationDialog(
            name = name,
            onWahl = { q ->
                vm.personSpeichern(name, Person(name, q))
                qualiFuer = null
            },
            onAbbrechen = { qualiFuer = null },
        )
    }
    if (verwerfenFragen) {
        BestaetigenDialog(
            titel = "Änderungen verwerfen?",
            text = "Die Eingaben zu diesem Einsatz wurden noch nicht gespeichert.",
            bestaetigen = "Verwerfen",
            gefaehrlich = true,
            onOk = { verwerfenFragen = false; vm.entwurfSchliessen() },
            onAbbrechen = { verwerfenFragen = false },
        )
    }
    if (verwerfenNeuFragen) {
        BestaetigenDialog(
            titel = "Einsatz verwerfen?",
            text = "Der laufende Einsatz wird nicht gespeichert und die Benachrichtigung verschwindet.",
            bestaetigen = "Verwerfen",
            gefaehrlich = true,
            onOk = { verwerfenNeuFragen = false; vm.entwurfSchliessen() },
            onAbbrechen = { verwerfenNeuFragen = false },
        )
    }
    if (loeschenFragen) {
        BestaetigenDialog(
            titel = "Einsatz löschen?",
            text = "Einsatz ${e.nummer} vom ${datumDeutsch(e.datum)} kommt in den Papierkorb und lässt sich dort 30 Tage lang zurückholen.",
            bestaetigen = "Löschen",
            gefaehrlich = true,
            onOk = { loeschenFragen = false; vm.einsatzLoeschen(e.id) },
            onAbbrechen = { loeschenFragen = false },
        )
    }
}

private fun leerenKnopf(wert: String, onLeeren: () -> Unit): (@Composable () -> Unit)? =
    if (wert.isBlank()) {
        null
    } else {
        { IconButton(onClick = onLeeren) { Icon(Icons.Filled.Close, contentDescription = "Leeren") } }
    }

@Composable
private fun ZeitZeile(
    label: String,
    wert: String,
    onOeffnen: () -> Unit,
    onSetzen: (String) -> Unit,
    onJetzt: (String) -> Unit = onSetzen,
) {
    val gross = LocalGrosseKnoepfe.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        KlickFeld(
            label = label,
            wert = wert,
            platzhalter = "--:--",
            leadingIcon = Icons.Filled.Schedule,
            trailing = leerenKnopf(wert) { onSetzen("") },
            onClick = onOeffnen,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        FilledTonalButton(
            onClick = { onJetzt(jetztZeit().alsText()) },
            modifier = if (gross) Modifier.widthIn(min = 104.dp).heightIn(min = 64.dp) else Modifier.widthIn(min = 84.dp),
        ) { Text("Jetzt", style = if (gross) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge) }
    }
}

/** Schalter "Laufender Einsatz": Benachrichtigung mit Datum, Uhrzeit und Fahrzeug. */
@Composable
private fun LaufendZeile(
    laufend: Boolean,
    darfBenachrichtigen: Boolean,
    onUmschalten: (Boolean) -> Unit,
    onErlauben: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (laufend) {
                PulsPunkt(MaterialTheme.colorScheme.error)
            } else {
                Icon(
                    Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Laufender Einsatz", style = MaterialTheme.typography.bodyLarge)
                Text(
                    if (laufend) {
                        "Benachrichtigung zeigt Datum, Uhrzeit und Fahrzeug – Status und Ende dort antippen"
                    } else {
                        "Einschalten, wenn der Einsatz gerade läuft"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = laufend, onCheckedChange = onUmschalten)
        }
        if (laufend && !darfBenachrichtigen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.NotificationsOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 1.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "Benachrichtigungen sind für die App ausgeschaltet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onErlauben) { Text("Erlauben") }
            }
        }
    }
}

@Composable
private fun BerechnetZeile(werte: List<Pair<String, String>>) {
    val farbe = LocalBerechnetFarbe.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        werte.forEach { (k, v) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(v, style = MaterialTheme.typography.titleMedium, color = farbe, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BerechnetRaster(werte: List<Pair<String, String>>) {
    val farbe = LocalBerechnetFarbe.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        maxItemsInEachRow = 2,
    ) {
        werte.forEach { (k, v) ->
            Column(Modifier.weight(1f)) {
                Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(v, style = MaterialTheme.typography.bodyLarge, color = farbe)
            }
        }
    }
}

@Composable
fun QualifikationDialog(name: String, onWahl: (String) -> Unit, onAbbrechen: () -> Unit) {
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text("Qualifikation von $name") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Auswahl.QUALIFIKATION.forEach { q ->
                    TextButton(onClick = { onWahl(q) }, modifier = Modifier.fillMaxWidth()) {
                        Text(q, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onAbbrechen) { Text("Später") } },
    )
}
