package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Vorlage
import de.firstresponder.einsatzstatistik.logik.EinsatzFilter
import de.firstresponder.einsatzstatistik.logik.MONATE
import de.firstresponder.einsatzstatistik.logik.Sortierung
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE_KURZ
import de.firstresponder.einsatzstatistik.logik.datumDeutsch
import de.firstresponder.einsatzstatistik.logik.datumWert
import de.firstresponder.einsatzstatistik.logik.fehlendeAngaben
import de.firstresponder.einsatzstatistik.logik.gesamtMin
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.monatNummer
import de.firstresponder.einsatzstatistik.logik.wochentagNummer
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * Einsatzliste mit Suche, Filter und Sortierung. Nach rechts wischen legt eine Kopie an, nach links
 * wischen löscht (Papierkorb, mit „Rückgängig“). Gedrückt halten wählt mehrere Einsätze zum Teilen
 * oder Löschen. Funktionen ohne Rückruf (null) sind ausgeblendet – z. B. in Vorschauen.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EinsaetzeScreen(
    daten: AppDaten,
    onNeu: () -> Unit,
    onOeffnen: (String) -> Unit,
    snackbar: SnackbarHostState,
    /** Ein Einsatz läuft im Hintergrund – der große Knopf führt dann zu ihm zurück. */
    laeuftEinsatz: Boolean = false,
    /** Der Einsatz im Hintergrund ist schon beendet und muss nur noch gespeichert werden. */
    einsatzBeendet: Boolean = false,
    /** Hinweise über der Liste (laufender Einsatz, Update). */
    kopf: @Composable () -> Unit = {},
    /** Öffnet „Dienste & Stunden“ (Knopf oben rechts). */
    onDienste: (() -> Unit)? = null,
    filter: EinsatzFilter = EinsatzFilter(),
    onFilter: ((EinsatzFilter) -> Unit)? = null,
    sortierung: Sortierung = Sortierung.NEUESTE,
    onSortierung: ((Sortierung) -> Unit)? = null,
    /** Nach rechts wischen: neuer Einsatz mit den Angaben dieses Einsatzes. */
    onKopieren: ((String) -> Unit)? = null,
    /** Nach links wischen oder Mehrfachauswahl: in den Papierkorb. */
    onLoeschen: ((Set<String>) -> Unit)? = null,
    /** Mehrfachauswahl: als Datei an Kollegen schicken. */
    onTeilen: ((Set<String>) -> Unit)? = null,
    onAlarmText: (() -> Unit)? = null,
    vorlagen: List<Vorlage> = emptyList(),
    onVorlage: ((String) -> Unit)? = null,
    onPapierkorb: (() -> Unit)? = null,
) {
    val heute = heute()
    var sucheAktiv by rememberSaveable { mutableStateOf(false) }
    var suche by rememberSaveable { mutableStateOf("") }
    var filterOffen by rememberSaveable { mutableStateOf(false) }
    var menueOffen by remember { mutableStateOf(false) }
    var vorlageWaehlen by remember { mutableStateOf(false) }
    var auswahlModus by rememberSaveable { mutableStateOf(false) }
    var auswahl by remember { mutableStateOf(emptySet<String>()) }
    var loeschenFragen by remember { mutableStateOf(false) }
    val haptik = LocalHapticFeedback.current

    val sortiert = remember(daten.einsaetze, sortierung) { sortierung.sortieren(daten.einsaetze) }
    val gefiltert = remember(sortiert, suche, filter) {
        val s = suche.trim()
        if (s.isEmpty() && !filter.aktiv) sortiert else sortiert.filter { (s.isEmpty() || it.passtZu(s)) && filter.passt(it) }
    }
    val gruppen = remember(gefiltert, sortierung) {
        if (sortierung.nachMonat) {
            gefiltert.groupBy { e -> e.datumWert()?.let { "${MONATE[it.monatNummer - 1]} ${it.year}" } ?: "Ohne Datum" }
        } else {
            mapOf("" to gefiltert)
        }
    }
    val sichtbar = remember(gefiltert) { gefiltert.mapTo(LinkedHashSet()) { it.id } }
    // Gelöschte oder weggefilterte Einsätze fallen aus der Auswahl.
    LaunchedEffect(sichtbar) { auswahl = auswahl.filterTo(HashSet()) { it in sichtbar } }
    val mehrfach = onLoeschen != null || onTeilen != null

    fun auswahlBeenden() {
        auswahlModus = false
        auswahl = emptySet()
    }
    ZurueckTaste(aktiv = auswahlModus) { auswahlBeenden() }

    val gross = LocalGrosseKnoepfe.current
    val neuIcon = when {
        !laeuftEinsatz -> Icons.Filled.Add
        einsatzBeendet -> Icons.Filled.Check
        else -> Icons.Filled.PlayArrow
    }
    val neuText = when {
        !laeuftEinsatz -> "Neuer Einsatz"
        einsatzBeendet -> "Einsatz abschließen"
        else -> "Einsatz fortsetzen"
    }

    Scaffold(
        topBar = {
            if (auswahlModus) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { auswahlBeenden() }) { Icon(Icons.Filled.Close, contentDescription = "Auswahl beenden") }
                    },
                    title = { Text(if (auswahl.isEmpty()) "Einsätze wählen" else "${zahlDeutsch(auswahl.size)} ausgewählt") },
                    actions = {
                        val alle = auswahl.size == sichtbar.size && sichtbar.isNotEmpty()
                        IconButton(onClick = { auswahl = if (alle) emptySet() else sichtbar.toSet() }) {
                            Icon(Icons.Filled.SelectAll, contentDescription = if (alle) "Keinen auswählen" else "Alle auswählen")
                        }
                        if (onTeilen != null) {
                            IconButton(
                                onClick = {
                                    onTeilen(auswahl)
                                    auswahlBeenden()
                                },
                                enabled = auswahl.isNotEmpty(),
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = "An Besatzung senden")
                            }
                        }
                        if (onLoeschen != null) {
                            IconButton(onClick = { loeschenFragen = true }, enabled = auswahl.isNotEmpty()) {
                                Icon(Icons.Filled.Delete, contentDescription = "Löschen")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text("Einsätze", fontWeight = FontWeight.SemiBold)
                            Text(
                                if (gefiltert.size != daten.einsaetze.size) {
                                    "${zahlDeutsch(gefiltert.size)} von ${zahlDeutsch(daten.einsaetze.size)} Einsätzen"
                                } else {
                                    "First Responder · ${daten.einsaetze.size} erfasst"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        if (onDienste != null) {
                            IconButton(onClick = onDienste) {
                                Icon(Icons.Filled.WorkHistory, contentDescription = "Dienste & Stunden")
                            }
                        }
                        IconButton(onClick = {
                            sucheAktiv = !sucheAktiv
                            if (!sucheAktiv) suche = ""
                        }) {
                            Icon(if (sucheAktiv) Icons.Filled.Close else Icons.Filled.Search, contentDescription = if (sucheAktiv) "Suche schließen" else "Suchen")
                        }
                        if (onFilter != null && daten.einsaetze.isNotEmpty()) {
                            IconButton(onClick = { filterOffen = true }) {
                                BadgedBox(badge = { if (filter.anzahl > 0) Badge { Text(filter.anzahl.toString()) } }) {
                                    Icon(
                                        Icons.Filled.FilterList,
                                        contentDescription = if (filter.anzahl > 0) "Filter, ${filter.anzahl} gesetzt" else "Filter",
                                    )
                                }
                            }
                        }
                        val menue = onAlarmText != null || (onVorlage != null && vorlagen.isNotEmpty()) ||
                            (mehrfach && daten.einsaetze.isNotEmpty()) || (onPapierkorb != null && daten.papierkorb.isNotEmpty())
                        if (menue) {
                            Box {
                                IconButton(onClick = { menueOffen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Weitere Aktionen") }
                                DropdownMenu(expanded = menueOffen, onDismissRequest = { menueOffen = false }) {
                                    if (onAlarmText != null) {
                                        DropdownMenuItem(
                                            text = { Text("Alarmtext einfügen") },
                                            leadingIcon = { Icon(Icons.Filled.ContentPaste, contentDescription = null) },
                                            onClick = {
                                                menueOffen = false
                                                onAlarmText()
                                            },
                                        )
                                    }
                                    if (onVorlage != null && vorlagen.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("Neuer Einsatz aus Vorlage") },
                                            leadingIcon = { Icon(Icons.Filled.Bookmarks, contentDescription = null) },
                                            onClick = {
                                                menueOffen = false
                                                vorlageWaehlen = true
                                            },
                                        )
                                    }
                                    if (mehrfach && daten.einsaetze.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("Mehrere auswählen") },
                                            leadingIcon = { Icon(Icons.Filled.Checklist, contentDescription = null) },
                                            onClick = {
                                                menueOffen = false
                                                auswahlModus = true
                                            },
                                        )
                                    }
                                    if (onPapierkorb != null && daten.papierkorb.isNotEmpty()) {
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = { Text("Papierkorb (${daten.papierkorb.size})") },
                                            leadingIcon = { Icon(Icons.Filled.RestoreFromTrash, contentDescription = null) },
                                            onClick = {
                                                menueOffen = false
                                                onPapierkorb()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!auswahlModus && !gross) {
                ExtendedFloatingActionButton(
                    onClick = onNeu,
                    icon = { Icon(neuIcon, contentDescription = null) },
                    text = { Text(neuText) },
                )
            }
        },
        bottomBar = {
            // Große Knöpfe: über die ganze Breite, gut mit dem Daumen erreichbar.
            if (!auswahlModus && gross) GrosserKnopf(neuIcon, neuText, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), onClick = onNeu)
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (!auswahlModus) kopf()
            if (sucheAktiv) {
                OutlinedTextField(
                    value = suche,
                    onValueChange = { suche = it },
                    singleLine = true,
                    placeholder = { Text("Nummer, Stichwort, Ort, Notiz …") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (daten.einsaetze.isNotEmpty() && onFilter != null) {
                FilterChipsLeiste(
                    filter = filter,
                    heute = heute,
                    onFilter = onFilter,
                    sortierung = sortierung,
                    onSortierung = onSortierung,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
            when {
                daten.einsaetze.isEmpty() -> LeerZustand(
                    icon = Icons.Filled.MedicalServices,
                    titel = "Noch keine Einsätze erfasst",
                    text = "Tippe auf „Neuer Einsatz“, um den ersten Einsatz zu dokumentieren. " +
                        "Bestehende Einsätze aus der Excel-Tabelle lassen sich unter „Mehr → Daten & Backup“ importieren.",
                )
                gefiltert.isEmpty() -> LeerZustand(
                    icon = Icons.Filled.Search,
                    titel = "Keine Treffer",
                    text = when {
                        suche.isNotBlank() && filter.aktiv -> "Kein Einsatz passt zu „${suche.trim()}“ und dem Filter."
                        suche.isNotBlank() -> "Kein Einsatz passt zu „${suche.trim()}“."
                        else -> "Kein Einsatz passt zum Filter."
                    },
                    aktion = if (filter.aktiv && onFilter != null) {
                        { OutlinedButton(onClick = { onFilter(EinsatzFilter()) }) { Text("Filter zurücksetzen") } }
                    } else {
                        null
                    },
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    gruppen.forEach { (monat, liste) ->
                        if (monat.isNotEmpty()) {
                            stickyHeader(key = "kopf-$monat") {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(top = 12.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        monat,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        if (liste.size == 1) "1 Einsatz" else "${liste.size} Einsätze",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        items(liste, key = { it.id }) { e ->
                            val gewaehlt = e.id in auswahl
                            EinsatzZeile(
                                e = e,
                                heute = heute,
                                auswahlModus = auswahlModus,
                                gewaehlt = gewaehlt,
                                onClick = {
                                    if (auswahlModus) {
                                        auswahl = if (gewaehlt) auswahl - e.id else auswahl + e.id
                                    } else {
                                        onOeffnen(e.id)
                                    }
                                },
                                onLongClick = if (mehrfach && !auswahlModus) {
                                    {
                                        haptik.performHapticFeedback(HapticFeedbackType.LongPress)
                                        auswahlModus = true
                                        auswahl = setOf(e.id)
                                    }
                                } else {
                                    null
                                },
                                onKopieren = onKopieren?.takeIf { !auswahlModus }?.let { k -> { k(e.id) } },
                                onLoeschen = onLoeschen?.takeIf { !auswahlModus }?.let { l -> { l(setOf(e.id)) } },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (filterOffen && onFilter != null) {
        FilterBlatt(
            einsaetze = daten.einsaetze,
            filter = filter,
            heute = heute,
            onFilter = onFilter,
            onSchliessen = { filterOffen = false },
        )
    }
    if (vorlageWaehlen && onVorlage != null) {
        VorlageWaehlenDialog(
            vorlagen = vorlagen,
            titel = "Neuer Einsatz aus Vorlage",
            onWahl = {
                vorlageWaehlen = false
                onVorlage(it)
            },
            onAbbrechen = { vorlageWaehlen = false },
        )
    }
    if (loeschenFragen && onLoeschen != null) {
        val n = auswahl.size
        BestaetigenDialog(
            titel = if (n == 1) "Einsatz löschen?" else "${zahlDeutsch(n)} Einsätze löschen?",
            text = "Gelöschte Einsätze kommen in den Papierkorb und lassen sich dort 30 Tage lang zurückholen.",
            bestaetigen = "Löschen",
            gefaehrlich = true,
            onOk = {
                loeschenFragen = false
                onLoeschen(auswahl)
                auswahlBeenden()
            },
            onAbbrechen = { loeschenFragen = false },
        )
    }
}

/**
 * Ein Einsatz in der Liste – mit Wischen (rechts: kopieren, links: löschen), wenn erlaubt.
 * Für Bildschirmleser stehen dieselben Aktionen im Aktionsmenü der Karte.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EinsatzZeile(
    e: Einsatz,
    heute: LocalDate,
    auswahlModus: Boolean,
    gewaehlt: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onKopieren: (() -> Unit)?,
    onLoeschen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val aktionen = buildList {
        if (onKopieren != null) add(CustomAccessibilityAction("Als neuen Einsatz kopieren") { onKopieren(); true })
        if (onLoeschen != null) add(CustomAccessibilityAction("Löschen") { onLoeschen(); true })
    }
    if (onKopieren == null && onLoeschen == null) {
        EinsatzKarte(e, heute, modifier, auswahlModus, gewaehlt, onLongClick, aktionen, onClick)
        return
    }
    val zustand = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = zustand,
        modifier = modifier,
        enableDismissFromStartToEnd = onKopieren != null,
        enableDismissFromEndToStart = onLoeschen != null,
        onDismiss = { richtung ->
            when (richtung) {
                SwipeToDismissBoxValue.StartToEnd -> onKopieren?.invoke()
                SwipeToDismissBoxValue.EndToStart -> onLoeschen?.invoke()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            // Die Karte kommt zurück (beim Löschen verschwindet sie ohnehin aus der Liste).
            scope.launch { zustand.reset() }
        },
        backgroundContent = { WischHintergrund(zustand.dismissDirection) },
    ) {
        EinsatzKarte(e, heute, Modifier, auswahlModus, gewaehlt, onLongClick, aktionen, onClick)
    }
}

/** Was beim Wischen hinter der Karte erscheint. */
@Composable
private fun WischHintergrund(richtung: SwipeToDismissBoxValue) {
    if (richtung == SwipeToDismissBoxValue.Settled) return
    val loeschen = richtung == SwipeToDismissBoxValue.EndToStart
    val farbe = if (loeschen) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val vorne = if (loeschen) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(farbe)
            .padding(horizontal = 24.dp),
        contentAlignment = if (loeschen) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (loeschen) Icons.Filled.Delete else Icons.Filled.ContentCopy, contentDescription = null, tint = vorne)
            Text(if (loeschen) "Löschen" else "Kopieren", color = vorne, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Ein Einsatz als Karte; mit „Bunte Einsatz-Karten“ tragen Rand und Symbol die Farbe der Einsatzart. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun EinsatzKarte(
    e: Einsatz,
    heute: LocalDate,
    modifier: Modifier = Modifier,
    auswahlModus: Boolean = false,
    gewaehlt: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    aktionen: List<CustomAccessibilityAction> = emptyList(),
    onClick: () -> Unit,
) {
    val form = RoundedCornerShape(16.dp)
    val stil = if (LocalBunteKarten.current) einsatzartStil(e.einsatzart) else null
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (gewaehlt) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        ),
        shape = form,
        modifier = modifier
            .fillMaxWidth()
            .clip(form)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = if (onLongClick != null) "Mehrere auswählen" else null)
            .semantics {
                if (auswahlModus) selected = gewaehlt
                if (aktionen.isNotEmpty()) customActions = aktionen
            },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = if (stil == null) {
                Modifier
            } else {
                Modifier.drawBehind { drawRect(stil.farbe, size = Size(5.dp.toPx(), size.height)) }
            },
        ) {
            if (stil != null && !auswahlModus) EinsatzartSymbol(stil, Modifier.padding(start = 16.dp), groesse = 36.dp)
            if (auswahlModus) {
                Icon(
                    if (gewaehlt) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (gewaehlt) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
            KartenInhalt(e, heute, Modifier.weight(1f))
        }
    }
}

@Composable
private fun KartenInhalt(e: Einsatz, heute: LocalDate, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "#${e.nummer}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.width(8.dp))
            val tag = e.datumWert()?.let { WOCHENTAGE_KURZ[it.wochentagNummer - 1] + " " }.orEmpty()
            Text(
                tag + datumDeutsch(e.datum) + if (e.alarmzeit.isNotBlank()) " · ${e.alarmzeit}" else "",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            e.gesamtMin()?.let {
                Text(
                    "$it min",
                    style = MaterialTheme.typography.labelLarge,
                    color = LocalBerechnetFarbe.current,
                )
            }
        }
        Text(
            e.stichwort.ifBlank { "Kein Stichwort" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (e.stichwort.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val info = listOf(e.alarmierung, e.einsatzart, if (e.sonderrechte == "Ja") "Sonderrechte" else "")
            .filter { it.isNotBlank() }
        if (info.isNotEmpty()) {
            Text(
                info.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val hatOrt = e.ort.isNotBlank()
        val hatTransport = e.transport == "Ja"
        val hatRth = e.rth.isNotBlank()
        val hatNotiz = e.notiz.isNotBlank()
        // Unvollständig nur bei Einsätzen der letzten 30 Tage markieren (ältere Importe nicht).
        val unvollstaendig = remember(e, heute) {
            val tage = e.datumWert()?.daysUntil(heute)
            tage != null && tage in 0..30 && e.fehlendeAngaben().isNotEmpty()
        }
        if (hatOrt || hatTransport || hatRth || hatNotiz || unvollstaendig) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (hatOrt) Merkmal(Icons.Filled.Place, e.ort, Modifier.weight(1f, fill = false))
                if (hatTransport) Merkmal(Icons.Filled.LocalHospital, e.krankenhaus.ifBlank { "Transport" }, Modifier.weight(1f, fill = false))
                if (hatRth) Merkmal(Icons.Filled.Flight, e.rth.substringBefore("|").trim(), Modifier.weight(1f, fill = false))
                if (hatNotiz) Merkmal(Icons.Filled.EditNote, "", beschreibung = "Mit Notiz")
                if (unvollstaendig) Merkmal(Icons.Filled.PendingActions, "Unvollständig", hervorheben = true)
            }
        }
    }
}

/** Kleines Kennzeichen auf der Karte; ohne [text] nur das Symbol (dann mit [beschreibung] für Vorlesen). */
@Composable
private fun Merkmal(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    hervorheben: Boolean = false,
    beschreibung: String? = null,
) {
    val farbe = if (hervorheben) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    val vorne = if (hervorheben) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.primary
    Surface(color = farbe, shape = RoundedCornerShape(8.dp), modifier = modifier) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = beschreibung, modifier = Modifier.size(14.dp), tint = vorne)
            if (text.isNotEmpty()) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hervorheben) vorne else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun Einsatz.passtZu(s: String): Boolean {
    val felder = listOf(
        nummer, datumDeutsch(datum), stichwort, alarmierung, einsatzart, ort, adresse, krankenhaus, rth,
        eigenesFahrzeug, uebergabeFahrzeug, weiteresFahrzeug, person1, person2, person3, person4, notiz,
    )
    return felder.any { it.contains(s, ignoreCase = true) }
}
