package de.firstresponder.einsatzstatistik.ui

import androidx.compose.runtime.LaunchedEffect
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Auswahl
import de.firstresponder.einsatzstatistik.data.ListenTyp
import de.firstresponder.einsatzstatistik.data.Person
import de.firstresponder.einsatzstatistik.data.Stichwort

internal fun ListenTyp.icon(): ImageVector = when (this) {
    ListenTyp.DRK -> Icons.Filled.DirectionsCar
    ListenTyp.HLR -> Icons.Filled.LocalShipping
    ListenTyp.KLINIKEN -> Icons.Filled.LocalHospital
    ListenTyp.ORTE -> Icons.Filled.Place
    ListenTyp.ALARMIERUNG -> Icons.Filled.NotificationsActive
    ListenTyp.RTH -> Icons.Filled.Flight
}

/** Reiter "Stammdaten", "Besatzung" und "Stichwortkatalog" der Excel-Vorlage. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StammdatenScreen(
    vm: AppViewModel,
    daten: AppDaten,
    snackbar: SnackbarHostState,
    /** Direkt geöffnete Unterseite ("besatzung", "stichworte" oder ein ListenTyp-Schlüssel). */
    startSeite: String? = null,
) {
    var offen by rememberSaveable { mutableStateOf(startSeite) }
    // Von der Funktionssuche: gleich die richtige Liste öffnen.
    LaunchedEffect(vm.stammdatenSeite) {
        vm.stammdatenSeite?.let {
            offen = it
            vm.stammdatenSeiteGezeigt()
        }
    }
    val schluessel = offen
    val typ = schluessel?.let { ListenTyp.ausSchluessel(it) }
    if (schluessel == "vorlagen") {
        VorlagenSeite(vm, daten, snackbar) { offen = null }
        return
    }
    if (schluessel == "besatzung" || schluessel == "stichworte" || typ != null) {
        ZurueckTaste { offen = null }
        when {
            schluessel == "besatzung" -> BesatzungEditor(vm, daten, snackbar) { offen = null }
            schluessel == "stichworte" -> StichwortEditor(vm, daten, snackbar) { offen = null }
            typ != null -> ListenEditor(vm, daten, typ, snackbar) { offen = null }
        }
        return
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Stammdaten", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Einmal pflegen, im Einsatz nur auswählen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = RoundedCornerShape(20.dp),
            ) {
                Eintrag(Icons.Filled.Groups, "Besatzung", "${daten.besatzung.size} Personen mit Qualifikation") { offen = "besatzung" }
                ListenTyp.entries.forEach { typ ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Eintrag(typ.icon(), typ.titel, "${daten.liste(typ).size} Einträge") { offen = typ.schluessel }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Eintrag(Icons.Filled.LocalOffer, "Stichwortkatalog", "${daten.stichworte.size} Einsatzstichwörter") { offen = "stichworte" }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Eintrag(
                    Icons.Filled.Bookmarks,
                    "Vorlagen",
                    if (daten.vorlagen.isEmpty()) "Häufige Einsätze mit einem Tipp ausfüllen" else "${daten.vorlagen.size} Vorlagen für häufige Einsätze",
                ) { offen = "vorlagen" }
            }
            Text(
                "Neue Orte, Krankenhäuser, Personen und Stichwörter lassen sich auch direkt bei der Auswahl im Einsatz anlegen. " +
                    "Beim Umbenennen werden bereits erfasste Einsätze automatisch angepasst.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun Eintrag(icon: ImageVector, titel: String, untertitel: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(titel) },
        supportingContent = { Text(untertitel) },
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnterSeite(
    titel: String,
    untertitel: String,
    snackbar: SnackbarHostState,
    onZurueck: () -> Unit,
    onNeu: () -> Unit,
    onSortieren: (() -> Unit)?,
    inhalt: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                title = {
                    Column {
                        Text(titel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(untertitel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    if (onSortieren != null) {
                        IconButton(onClick = onSortieren) { Icon(Icons.Filled.SortByAlpha, contentDescription = "Alphabetisch sortieren") }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onNeu) { Icon(Icons.Filled.Add, contentDescription = "Hinzufügen") }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        content = inhalt,
    )
}

// ============================================================================ einfache Listen

@Composable
private fun ListenEditor(vm: AppViewModel, daten: AppDaten, typ: ListenTyp, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    val liste = daten.liste(typ).distinct()
    val nutzung = remember(daten.einsaetze, typ) {
        val m = HashMap<String, Int>()
        daten.einsaetze.forEach { e -> typ.werte(e).filter { it.isNotBlank() }.toSet().forEach { m[it] = (m[it] ?: 0) + 1 } }
        m
    }
    var neu by remember { mutableStateOf(false) }
    var bearbeiten by remember { mutableStateOf<String?>(null) }
    var loeschen by remember { mutableStateOf<String?>(null) }
    var sortierenFragen by remember { mutableStateOf(false) }

    UnterSeite(
        titel = typ.titel,
        untertitel = "${liste.size} Einträge",
        snackbar = snackbar,
        onZurueck = onZurueck,
        onNeu = { neu = true },
        onSortieren = { sortierenFragen = true },
    ) { padding ->
        if (liste.isEmpty()) {
            LeerZustand(
                icon = typ.icon(),
                titel = "Noch keine Einträge",
                text = "Mit + einen Eintrag hinzufügen. Einträge erscheinen danach im Einsatzformular zur Auswahl.",
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp)) {
                items(liste, key = { it }) { wert ->
                    val n = nutzung[wert] ?: 0
                    ListItem(
                        headlineContent = { Text(wert) },
                        supportingContent = { Text(if (n == 0) "noch in keinem Einsatz" else "in $n ${if (n == 1) "Einsatz" else "Einsätzen"}") },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { bearbeiten = wert }) { Icon(Icons.Filled.Edit, contentDescription = "Umbenennen") }
                                IconButton(onClick = { loeschen = wert }) { Icon(Icons.Filled.Delete, contentDescription = "Entfernen") }
                            }
                        },
                        modifier = Modifier.clickable { bearbeiten = wert },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
    if (neu) {
        TextEingabeDialog(
            titel = "${typ.einzahl} hinzufügen",
            label = typ.spalte,
            initial = "",
            onOk = { text -> vm.listeHinzufuegen(typ, text).also { if (it == null) neu = false } },
            onAbbrechen = { neu = false },
        )
    }
    bearbeiten?.let { alt ->
        TextEingabeDialog(
            titel = "Eintrag umbenennen",
            label = typ.spalte,
            initial = alt,
            onOk = { text -> vm.listeUmbenennen(typ, alt, text).also { if (it == null) bearbeiten = null } },
            onAbbrechen = { bearbeiten = null },
        )
    }
    loeschen?.let { wert ->
        val n = nutzung[wert] ?: 0
        BestaetigenDialog(
            titel = "Eintrag entfernen?",
            text = "„$wert“ wird aus der Liste entfernt." +
                if (n > 0) " $n erfasste ${if (n == 1) "Einsatz behält" else "Einsätze behalten"} den Eintrag." else "",
            bestaetigen = "Entfernen",
            gefaehrlich = true,
            onOk = { vm.listeEntfernen(typ, wert); loeschen = null },
            onAbbrechen = { loeschen = null },
        )
    }
    if (sortierenFragen) {
        BestaetigenDialog(
            titel = "Alphabetisch sortieren?",
            text = "Die Reihenfolge der Liste wird A–Z sortiert. Sie bestimmt auch die Reihenfolge in der Auswahl.",
            bestaetigen = "Sortieren",
            onOk = { vm.listeSortieren(typ); sortierenFragen = false },
            onAbbrechen = { sortierenFragen = false },
        )
    }
}

// ============================================================================ Besatzung

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BesatzungEditor(vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    val gemeinsam = remember(daten.einsaetze) {
        val m = HashMap<String, Int>()
        daten.einsaetze.forEach { e -> e.personen.filter { it.isNotBlank() }.toSet().forEach { m[it] = (m[it] ?: 0) + 1 } }
        m
    }
    var dialogFuer by remember { mutableStateOf<Person?>(null) }
    var neu by remember { mutableStateOf(false) }
    var loeschen by remember { mutableStateOf<Person?>(null) }
    var sortierenFragen by remember { mutableStateOf(false) }

    UnterSeite(
        titel = "Besatzung",
        untertitel = "Name und Qualifikation einmal eintragen",
        snackbar = snackbar,
        onZurueck = onZurueck,
        onNeu = { neu = true },
        onSortieren = { sortierenFragen = true },
    ) { padding ->
        if (daten.besatzung.isEmpty()) {
            LeerZustand(
                icon = Icons.Filled.Groups,
                titel = "Noch keine Personen",
                text = "Mit + Personen mit Qualifikation anlegen. Im Einsatz werden sie als Person 1–4 ausgewählt.",
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp)) {
                items(daten.besatzung.distinctBy { it.name }, key = { it.name }) { p ->
                    val n = gemeinsam[p.name] ?: 0
                    ListItem(
                        headlineContent = { Text(p.name) },
                        supportingContent = {
                            Text(p.qualifikation.ifBlank { "Qualifikation offen" } + " · $n gemeinsame ${if (n == 1) "Einsatz" else "Einsätze"}")
                        },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { dialogFuer = p }) { Icon(Icons.Filled.Edit, contentDescription = "Bearbeiten") }
                                IconButton(onClick = { loeschen = p }) { Icon(Icons.Filled.Delete, contentDescription = "Entfernen") }
                            }
                        },
                        modifier = Modifier.clickable { dialogFuer = p },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
    if (neu || dialogFuer != null) {
        val alt = dialogFuer
        var name by rememberSaveable(alt?.name) { mutableStateOf(alt?.name ?: "") }
        var quali by rememberSaveable(alt?.name) { mutableStateOf(alt?.qualifikation ?: "") }
        var fehler by remember { mutableStateOf<String?>(null) }
        val schliessen = { neu = false; dialogFuer = null }
        AlertDialog(
            onDismissRequest = schliessen,
            title = { Text(if (alt == null) "Person hinzufügen" else "Person bearbeiten") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; fehler = null },
                        label = { Text("Name") },
                        singleLine = true,
                        isError = fehler != null,
                        supportingText = { Text(fehler ?: "Namen eindeutig halten.") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("Qualifikation", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Auswahl.QUALIFIKATION.forEach { q ->
                            FilterChip(selected = quali == q, onClick = { quali = if (quali == q) "" else q }, label = { Text(q) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    fehler = vm.personSpeichern(alt?.name, Person(name, quali))
                    if (fehler == null) schliessen()
                }) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = schliessen) { Text("Abbrechen") } },
        )
    }
    loeschen?.let { p ->
        val n = gemeinsam[p.name] ?: 0
        BestaetigenDialog(
            titel = "Person entfernen?",
            text = "${p.name} wird aus der Besatzung entfernt." +
                if (n > 0) " In $n erfassten Einsätzen bleibt der Name erhalten, die Qualifikation wird dort aber nicht mehr zugeordnet." else "",
            bestaetigen = "Entfernen",
            gefaehrlich = true,
            onOk = { vm.personEntfernen(p.name); loeschen = null },
            onAbbrechen = { loeschen = null },
        )
    }
    if (sortierenFragen) {
        BestaetigenDialog(
            titel = "Alphabetisch sortieren?",
            text = "Die Besatzung wird nach Namen A–Z sortiert.",
            bestaetigen = "Sortieren",
            onOk = { vm.besatzungSortieren(); sortierenFragen = false },
            onAbbrechen = { sortierenFragen = false },
        )
    }
}

// ============================================================================ Stichwortkatalog

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StichwortEditor(vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    var suche by rememberSaveable { mutableStateOf("") }
    var dialogFuer by remember { mutableStateOf<Stichwort?>(null) }
    var neu by remember { mutableStateOf(false) }
    var loeschen by remember { mutableStateOf<Stichwort?>(null) }
    var sortierenFragen by remember { mutableStateOf(false) }
    val nutzung = remember(daten.einsaetze) { daten.einsaetze.groupingBy { it.stichwort }.eachCount() }
    val gruppen = remember(daten.stichworte) { daten.stichworte.map { it.gruppe }.filter { it.isNotBlank() }.distinct().sorted() }
    val gefiltert = remember(daten.stichworte, suche) {
        val s = suche.trim()
        val alle = daten.stichworte.distinctBy { it.stichwort }
        if (s.isEmpty()) alle
        else alle.filter { it.stichwort.contains(s, true) || it.gruppe.contains(s, true) }
    }

    UnterSeite(
        titel = "Stichwortkatalog",
        untertitel = "${daten.stichworte.size} Stichwörter · keine Duplikate",
        snackbar = snackbar,
        onZurueck = onZurueck,
        onNeu = { neu = true },
        onSortieren = { sortierenFragen = true },
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            OutlinedTextField(
                value = suche,
                onValueChange = { suche = it },
                singleLine = true,
                placeholder = { Text("Stichwort oder Themengruppe suchen") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (suche.isNotEmpty()) {
                    { IconButton(onClick = { suche = "" }) { Icon(Icons.Filled.Close, contentDescription = "Suche leeren") } }
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 96.dp)) {
                items(gefiltert, key = { it.stichwort }) { s ->
                    val n = nutzung[s.stichwort] ?: 0
                    ListItem(
                        headlineContent = { Text(s.stichwort) },
                        supportingContent = {
                            Text(
                                listOf(s.gruppe.ifBlank { "ohne Themengruppe" }, if (n > 0) "$n× verwendet" else "")
                                    .filter { it.isNotBlank() }.joinToString(" · "),
                            )
                        },
                        trailingContent = {
                            IconButton(onClick = { loeschen = s }) { Icon(Icons.Filled.Delete, contentDescription = "Entfernen") }
                        },
                        modifier = Modifier.clickable { dialogFuer = s },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
    if (neu || dialogFuer != null) {
        val alt = dialogFuer
        var wort by rememberSaveable(alt?.stichwort) { mutableStateOf(alt?.stichwort ?: suche.trim()) }
        var gruppe by rememberSaveable(alt?.stichwort) { mutableStateOf(alt?.gruppe ?: "") }
        var herkunft by rememberSaveable(alt?.stichwort) { mutableStateOf(alt?.herkunft ?: "Eigene Ergänzung") }
        var hinweis by rememberSaveable(alt?.stichwort) { mutableStateOf(alt?.hinweis ?: "") }
        var fehler by remember { mutableStateOf<String?>(null) }
        val schliessen = { neu = false; dialogFuer = null }
        AlertDialog(
            onDismissRequest = schliessen,
            title = { Text(if (alt == null) "Stichwort hinzufügen" else "Stichwort bearbeiten") },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = wort,
                        onValueChange = { wort = it; fehler = null },
                        label = { Text("Einsatzstichwort") },
                        singleLine = true,
                        isError = fehler != null,
                        supportingText = fehler?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = gruppe,
                        onValueChange = { gruppe = it },
                        label = { Text("Themengruppe") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        gruppen.forEach { g ->
                            FilterChip(selected = gruppe == g, onClick = { gruppe = g }, label = { Text(g) })
                        }
                    }
                    OutlinedTextField(
                        value = herkunft,
                        onValueChange = { herkunft = it },
                        label = { Text("Herkunft") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = hinweis,
                        onValueChange = { hinweis = it },
                        label = { Text("Hinweis / Quelle (optional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    fehler = vm.stichwortSpeichern(alt?.stichwort, Stichwort(wort, gruppe, herkunft, hinweis))
                    if (fehler == null) schliessen()
                }) { Text("Speichern") }
            },
            dismissButton = { TextButton(onClick = schliessen) { Text("Abbrechen") } },
        )
    }
    loeschen?.let { s ->
        val n = nutzung[s.stichwort] ?: 0
        BestaetigenDialog(
            titel = "Stichwort entfernen?",
            text = "„${s.stichwort}“ wird aus dem Katalog entfernt." +
                if (n > 0) " $n erfasste ${if (n == 1) "Einsatz behält" else "Einsätze behalten"} das Stichwort." else "",
            bestaetigen = "Entfernen",
            gefaehrlich = true,
            onOk = { vm.stichwortEntfernen(s.stichwort); loeschen = null },
            onAbbrechen = { loeschen = null },
        )
    }
    if (sortierenFragen) {
        BestaetigenDialog(
            titel = "Alphabetisch sortieren?",
            text = "Der Stichwortkatalog wird A–Z sortiert.",
            bestaetigen = "Sortieren",
            onOk = { vm.stichworteSortieren(); sortierenFragen = false },
            onAbbrechen = { sortierenFragen = false },
        )
    }
}
