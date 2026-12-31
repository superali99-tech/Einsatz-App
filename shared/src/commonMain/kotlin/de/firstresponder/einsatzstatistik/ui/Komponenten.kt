package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.jetztZeit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** Karte mit Überschrift, wie ein Abschnitt der Excel-Vorlage. */
@Composable
fun AbschnittKarte(
    titel: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    untertitel: String? = null,
    aktion: (@Composable () -> Unit)? = null,
    inhalt: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (untertitel != null) {
                        Text(
                            untertitel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (aktion != null) aktion()
            }
            inhalt()
        }
    }
}

/**
 * Nur-Lese-Feld, das beim Antippen eine Auswahl öffnet. Zusätzliche Schaltflächen
 * (z. B. "Löschen") können als [trailing] übergeben werden.
 */
@Composable
fun KlickFeld(
    label: String,
    wert: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    platzhalter: String = "Antippen zum Auswählen",
    leadingIcon: ImageVector? = null,
    supporting: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val quelle = remember { MutableInteractionSource() }
    val aktuellerKlick by rememberUpdatedState(onClick)
    LaunchedEffect(quelle) {
        quelle.interactions.collect { if (it is PressInteraction.Release) aktuellerKlick() }
    }
    OutlinedTextField(
        value = wert,
        onValueChange = {},
        readOnly = true,
        singleLine = true,
        label = { Text(label) },
        placeholder = { Text(platzhalter) },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = trailing,
        supportingText = supporting?.let { { Text(it) } },
        interactionSource = quelle,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Knopf über die ganze Breite für „Große Knöpfe“ (unten, mit dem Daumen erreichbar). */
@Composable
internal fun GrosserKnopf(icon: ImageVector, text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** Einfachauswahl als Chips; erneutes Antippen hebt die Auswahl auf. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuswahlChips(
    label: String,
    optionen: List<String>,
    gewaehlt: String,
    onWahl: (String) -> Unit,
) {
    val gross = LocalGrosseKnoepfe.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            optionen.forEach { o ->
                val aktiv = o == gewaehlt
                FilterChip(
                    modifier = if (gross) Modifier.heightIn(min = 52.dp) else Modifier,
                    selected = aktiv,
                    onClick = { onWahl(if (aktiv) "" else o) },
                    label = { Text(o, style = if (gross) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge) },
                    leadingIcon = if (aktiv) {
                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/** Durchsuchbare Auswahlliste (für Stammdaten mit vielen Einträgen), optional mit "neu anlegen". */
@Composable
fun ListenAuswahlDialog(
    titel: String,
    optionen: List<String>,
    gewaehlt: String,
    onWahl: (String) -> Unit,
    onAbbrechen: () -> Unit,
    zusatz: (String) -> String? = { null },
    neuAnlegenText: ((String) -> String)? = null,
    onNeu: ((String) -> Unit)? = null,
    sucheFokussieren: Boolean = false,
    leerText: String = "Noch keine Einträge vorhanden.",
    /** Die meistbenutzten Einträge – stehen oben unter „Häufig“, solange nicht gesucht wird. */
    haeufig: List<String> = emptyList(),
) {
    var suche by rememberSaveable { mutableStateOf("") }
    val fokus = remember { FocusRequester() }
    val gefiltert = remember(optionen, suche) {
        val s = suche.trim()
        // distinct(): eindeutige Schlüssel für die Liste, auch falls ein Wert doppelt vorkommt
        val alle = optionen.filter { it.isNotBlank() && it != "__neu" && it != "__leer" }.distinct()
        if (s.isEmpty()) alle
        else alle.filter { it.contains(s, ignoreCase = true) || zusatz(it)?.contains(s, ignoreCase = true) == true }
    }
    val exakt = optionen.any { it.equals(suche.trim(), ignoreCase = true) }
    // „Häufig“ lohnt sich erst bei längeren Listen.
    val oben = remember(optionen, haeufig, suche) {
        if (suche.isNotBlank() || optionen.size < 7) emptyList() else haeufig.filter { h -> optionen.any { it == h } }.distinct()
    }
    Dialog(onDismissRequest = onAbbrechen, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.86f),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.padding(start = 24.dp, end = 8.dp, top = 16.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(titel, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = onAbbrechen) { Icon(Icons.Filled.Close, contentDescription = "Schließen") }
                }
                OutlinedTextField(
                    value = suche,
                    onValueChange = { suche = it },
                    singleLine = true,
                    placeholder = { Text(if (onNeu != null) "Suchen oder neu eingeben" else "Suchen") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = if (suche.isNotEmpty()) {
                        { IconButton(onClick = { suche = "" }) { Icon(Icons.Filled.Close, contentDescription = "Suche leeren") } }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .focusRequester(fokus),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.weight(1f)) {
                    if (onNeu != null && suche.isNotBlank() && !exakt) {
                        item(key = "__neu") {
                            ListItem(
                                headlineContent = {
                                    Text(neuAnlegenText?.invoke(suche.trim()) ?: "„${suche.trim()}“ neu anlegen")
                                },
                                leadingContent = { Icon(Icons.Filled.Add, contentDescription = null) },
                                colors = ListItemDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    headlineColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    leadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                ),
                                modifier = Modifier.clickable { onNeu(suche.trim()) },
                            )
                        }
                    }
                    if (gefiltert.isEmpty() && (onNeu == null || suche.isBlank())) {
                        item(key = "__leer") {
                            Text(
                                if (optionen.isEmpty()) leerText else "Keine Treffer.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(24.dp),
                            )
                        }
                    }
                    if (oben.isNotEmpty()) {
                        item(key = "__haeufig") { AuswahlUeberschrift("Häufig") }
                        items(oben, key = { "h|$it" }) { o -> AuswahlEintrag(o, o == gewaehlt, zusatz(o)) { onWahl(o) } }
                        item(key = "__alle") { AuswahlUeberschrift("Alle") }
                    }
                    items(gefiltert, key = { it }) { o -> AuswahlEintrag(o, o == gewaehlt, zusatz(o)) { onWahl(o) } }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    if (gewaehlt.isNotBlank()) {
                        TextButton(onClick = { onWahl("") }) { Text("Auswahl leeren") }
                    }
                    TextButton(onClick = onAbbrechen) { Text("Abbrechen") }
                }
            }
        }
    }
    if (sucheFokussieren) {
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(150)
            runCatching { fokus.requestFocus() }
        }
    }
}

@Composable
private fun AuswahlUeberschrift(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 24.dp, top = 12.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

@Composable
private fun AuswahlEintrag(o: String, aktiv: Boolean, zusatz: String?, onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(o, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = if (aktiv) FontWeight.SemiBold else null)
        },
        supportingContent = zusatz?.takeIf { it.isNotBlank() }?.let { z -> { Text(z) } },
        trailingContent = if (aktiv) {
            { Icon(Icons.Filled.Check, contentDescription = "Ausgewählt", tint = MaterialTheme.colorScheme.primary) }
        } else {
            null
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatumDialog(initial: LocalDate?, onOk: (LocalDate) -> Unit, onAbbrechen: () -> Unit) {
    val start = (initial ?: heute()).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
    val state = rememberDatePickerState(initialSelectedDateMillis = start)
    DatePickerDialog(
        onDismissRequest = onAbbrechen,
        confirmButton = {
            TextButton(onClick = {
                val ms = state.selectedDateMillis
                if (ms != null) onOk(Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.UTC).date) else onAbbrechen()
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    ) {
        DatePicker(state = state, showModeToggle = true)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeitDialog(titel: String, initial: LocalTime?, onOk: (LocalTime) -> Unit, onAbbrechen: () -> Unit) {
    val start = initial ?: jetztZeit()
    val state = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)
    var tastatur by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(titel, modifier = Modifier.weight(1f))
                IconButton(onClick = { tastatur = !tastatur }) {
                    Icon(
                        if (tastatur) Icons.Filled.Schedule else Icons.Filled.Keyboard,
                        contentDescription = if (tastatur) "Uhr anzeigen" else "Tastatureingabe",
                    )
                }
            }
        },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (tastatur) TimeInput(state = state) else TimePicker(state = state)
            }
        },
        confirmButton = { TextButton(onClick = { onOk(LocalTime(state.hour, state.minute)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

@Composable
fun BestaetigenDialog(
    titel: String,
    text: String,
    bestaetigen: String,
    onOk: () -> Unit,
    onAbbrechen: () -> Unit,
    gefaehrlich: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(titel) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onOk) {
                Text(
                    bestaetigen,
                    color = if (gefaehrlich) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

/** Dialog mit einem Textfeld; [onOk] liefert eine Fehlermeldung oder null (= schließen). */
@Composable
fun TextEingabeDialog(
    titel: String,
    label: String,
    initial: String,
    onOk: (String) -> String?,
    onAbbrechen: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var fehler by remember { mutableStateOf<String?>(null) }
    val fokus = remember { FocusRequester() }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(titel) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; fehler = null },
                label = { Text(label) },
                singleLine = true,
                isError = fehler != null,
                supportingText = fehler?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fokus),
            )
        },
        confirmButton = { TextButton(onClick = { fehler = onOk(text) }) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(150)
        runCatching { fokus.requestFocus() }
    }
}

/** Hinweis, wenn eine Liste noch leer ist. */
@Composable
fun LeerZustand(icon: ImageVector, titel: String, text: String, modifier: Modifier = Modifier, aktion: (@Composable () -> Unit)? = null) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Text(titel, style = MaterialTheme.typography.titleMedium)
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (aktion != null) aktion()
    }
}
