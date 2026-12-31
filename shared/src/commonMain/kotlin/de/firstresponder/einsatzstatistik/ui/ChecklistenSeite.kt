package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.CheckPunkt
import de.firstresponder.einsatzstatistik.data.Checkliste
import de.firstresponder.einsatzstatistik.data.gleichWie
import de.firstresponder.einsatzstatistik.logik.CHECKLISTEN_VORSCHLAEGE
import de.firstresponder.einsatzstatistik.logik.alsListe
import de.firstresponder.einsatzstatistik.logik.allesErledigt
import de.firstresponder.einsatzstatistik.logik.erledigte
import de.firstresponder.einsatzstatistik.logik.offeneDienstListen
import de.firstresponder.einsatzstatistik.logik.zeitpunktDeutsch

/** Seite „Checklisten“: abhaken, abschließen, eigene Listen anlegen. */
@Composable
fun ChecklistenSeite(vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    var bearbeiten by remember { mutableStateOf<Checkliste?>(null) }
    var trotzdem by remember { mutableStateOf<Checkliste?>(null) }
    val offen = remember(daten.checklisten, daten.dienste) { offeneDienstListen(daten).map { it.id } }
    // Offene Liste: was gerade ansteht, sonst die erste.
    var aufgeklappt by rememberSaveable { mutableStateOf(offen.firstOrNull() ?: daten.checklisten.firstOrNull()?.id) }
    val vorschlaege = CHECKLISTEN_VORSCHLAEGE.filter { v -> daten.checklisten.none { it.name.gleichWie(v.name) } }

    SeitenRahmen(
        titel = "Checklisten",
        untertitel = "Abhaken, abschließen, beim nächsten Mal von vorn",
        snackbar = snackbar,
        onZurueck = onZurueck,
        zurueckAktiv = bearbeiten == null && trotzdem == null,
        knopf = {
            ExtendedFloatingActionButton(
                onClick = { bearbeiten = Checkliste(name = "") },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Eigene Liste") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (daten.checklisten.isEmpty()) {
                item(key = "leer") {
                    LeerZustand(
                        icon = Icons.Filled.Checklist,
                        titel = "Noch keine Checkliste",
                        text = "Übernimm einen Vorschlag und passe ihn an – oder lege eine eigene Liste an.",
                    )
                }
            }
            items(daten.checklisten, key = { it.id }) { c ->
                ChecklisteKarte(
                    c = c,
                    offen = c.id == aufgeklappt,
                    stehtAn = c.id in offen,
                    onKlappen = { aufgeklappt = if (aufgeklappt == c.id) null else c.id },
                    onPunkt = { i, an -> vm.checkPunktSetzen(c.id, i, an) },
                    onAbschliessen = { if (c.allesErledigt) vm.checklisteAbschliessen(c.id) else trotzdem = c },
                    onBearbeiten = { bearbeiten = c },
                )
            }
            if (vorschlaege.isNotEmpty()) {
                item(key = "vorschlaege") {
                    AbschnittKarte("Vorschläge", icon = Icons.Filled.Checklist, untertitel = "Antippen zum Übernehmen – danach frei änderbar") {
                        vorschlaege.forEach { v ->
                            Aktion(
                                icon = Icons.Filled.Add,
                                titel = v.name,
                                text = v.punkte.take(3).joinToString(", ") + " … (${v.punkte.size} Punkte)",
                                aktiv = true,
                            ) {
                                val neu = v.alsListe()
                                if (vm.checklisteSpeichern(neu) == null) aufgeklappt = neu.id
                            }
                        }
                    }
                }
            }
        }
    }

    bearbeiten?.let { c ->
        ChecklisteDialog(
            liste = c,
            neu = daten.checklisten.none { it.id == c.id },
            onSpeichern = { x ->
                vm.checklisteSpeichern(x).also {
                    if (it == null) {
                        bearbeiten = null
                        aufgeklappt = x.id
                    }
                }
            },
            onLoeschen = { vm.checklisteLoeschen(c.id); bearbeiten = null },
            onAbbrechen = { bearbeiten = null },
        )
    }
    trotzdem?.let { c ->
        val fehlt = c.punkte.size - c.erledigte
        BestaetigenDialog(
            titel = "Trotzdem abschließen?",
            text = if (fehlt == 1) "Ein Punkt ist noch nicht abgehakt." else "$fehlt Punkte sind noch nicht abgehakt.",
            bestaetigen = "Abschließen",
            onOk = { trotzdem = null; vm.checklisteAbschliessen(c.id) },
            onAbbrechen = { trotzdem = null },
        )
    }
}

@Composable
private fun ChecklisteKarte(
    c: Checkliste,
    offen: Boolean,
    stehtAn: Boolean,
    onKlappen: () -> Unit,
    onPunkt: (Int, Boolean) -> Unit,
    onAbschliessen: () -> Unit,
    onBearbeiten: () -> Unit,
) {
    val farben = MaterialTheme.colorScheme
    Card(
        onClick = onKlappen,
        colors = CardDefaults.cardColors(containerColor = farben.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (stehtAn) {
                        Text("Steht an – dein Dienst läuft", style = MaterialTheme.typography.bodySmall, color = farben.tertiary)
                    }
                    Text(
                        "${c.erledigte} von ${c.punkte.size} erledigt" +
                            (c.verlauf.firstOrNull()?.let { " · zuletzt ${zeitpunktDeutsch(it)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = farben.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onBearbeiten) { Icon(Icons.Filled.Edit, contentDescription = "${c.name} bearbeiten") }
                Icon(
                    if (offen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (offen) "Zuklappen" else "Aufklappen",
                    tint = farben.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            LinearProgressIndicator(
                progress = { if (c.punkte.isEmpty()) 0f else c.erledigte.toFloat() / c.punkte.size },
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .clearAndSetSemantics { },
            )
            if (offen) {
                Column {
                    c.punkte.forEachIndexed { i, p -> PunktZeile(p) { onPunkt(i, it) } }
                }
                Button(
                    onClick = onAbschliessen,
                    enabled = c.erledigte > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp)
                        .heightIn(min = 48.dp),
                ) { Text("Abschließen") }
            }
        }
    }
}

@Composable
private fun PunktZeile(p: CheckPunkt, onAendern: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (LocalGrosseKnoepfe.current) 60.dp else 48.dp)
            .toggleable(value = p.erledigt, role = Role.Checkbox, onValueChange = onAendern),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(checked = p.erledigt, onCheckedChange = null, modifier = Modifier.size(24.dp))
        Text(
            p.text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (p.erledigt) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (p.erledigt) TextDecoration.LineThrough else null,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Name und Punkte einer Liste – ein Punkt je Zeile. Schon gesetzte Haken bleiben bei gleichem Text. */
@Composable
fun ChecklisteDialog(
    liste: Checkliste,
    neu: Boolean,
    onSpeichern: (Checkliste) -> String?,
    onLoeschen: () -> Unit,
    onAbbrechen: () -> Unit,
) {
    var name by rememberSaveable(liste.id) { mutableStateOf(liste.name) }
    var punkte by rememberSaveable(liste.id) { mutableStateOf(liste.punkte.joinToString("\n") { it.text }) }
    var dienst by rememberSaveable(liste.id) { mutableStateOf(liste.beiDienstbeginn) }
    var fehler by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(if (neu) "Eigene Liste" else "Liste bearbeiten") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60); fehler = null },
                    label = { Text("Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = punkte,
                    onValueChange = { punkte = it.take(MAX_ZEICHEN); fehler = null },
                    label = { Text("Punkte") },
                    supportingText = { Text("Ein Punkt je Zeile") },
                    minLines = 5,
                    maxLines = 12,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = dienst, role = Role.Switch, onValueChange = { dienst = it }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Bei Dienstbeginn", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Die Startseite erinnert während eines Dienstes daran",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = dienst, onCheckedChange = null)
                }
                fehler?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
                if (!neu) {
                    TextButton(onClick = onLoeschen) { Text("Liste löschen", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val alt = liste.punkte.groupBy({ it.text }, { it.erledigt })
                fehler = onSpeichern(
                    liste.copy(
                        name = name,
                        beiDienstbeginn = dienst,
                        punkte = punkte.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_PUNKTE)
                            .map { t -> CheckPunkt(t, alt[t]?.any { it } == true) },
                    ),
                )
            }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

private const val MAX_PUNKTE = 200
private const val MAX_ZEICHEN = 10_000
