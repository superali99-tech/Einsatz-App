package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.Verbrauch
import de.firstresponder.einsatzstatistik.logik.Auffuellen
import de.firstresponder.einsatzstatistik.logik.auffuellListe
import de.firstresponder.einsatzstatistik.logik.auffuellText
import de.firstresponder.einsatzstatistik.logik.datumDeutsch
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.materialImJahr
import de.firstresponder.einsatzstatistik.logik.materialVorschlaege
import de.firstresponder.einsatzstatistik.logik.plusMaterial
import de.firstresponder.einsatzstatistik.plattform.Teilen
import de.firstresponder.einsatzstatistik.plattform.rememberTeilen

/** Seite „Auffüllen“: alles, was bei Einsätzen verbraucht und noch nicht ersetzt wurde. */
@Composable
fun MaterialSeite(vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    val liste = remember(daten.einsaetze) { auffuellListe(daten.einsaetze) }
    val jahr = heute().year
    val verbrauch = remember(daten.einsaetze, jahr) { materialImJahr(daten.einsaetze, jahr) }
    val teilen = rememberTeilen { vm.meldung(it) }
    var alleFragen by remember { mutableStateOf(false) }

    SeitenRahmen(
        titel = "Auffüllen",
        untertitel = when (liste.size) {
            0 -> "Alles vollständig"
            1 -> "1 Artikel fehlt"
            else -> "${liste.size} Artikel fehlen"
        },
        snackbar = snackbar,
        onZurueck = onZurueck,
        zurueckAktiv = !alleFragen,
        aktionen = {
            if (liste.isNotEmpty()) {
                IconButton(onClick = { teilen(Teilen("Material auffüllen", auffuellText(liste), emptyList())) }) {
                    Icon(Icons.Filled.Share, contentDescription = "Liste teilen")
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (liste.isEmpty()) {
                item(key = "leer") {
                    LeerZustand(
                        icon = Icons.Filled.Inventory2,
                        titel = "Nichts aufzufüllen",
                        text = "Trage beim Einsatz unter „Material“ ein, was du verbraucht hast – hier entsteht daraus die Liste.",
                    )
                }
            }
            items(liste, key = { it.name.lowercase() }) { a -> AuffuellZeile(a, Modifier.animateItem()) { vm.materialAufgefuellt(a.name) } }
            if (liste.size > 1) {
                item(key = "alles") {
                    FilledTonalButton(onClick = { alleFragen = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Alles aufgefüllt")
                    }
                }
            }
            if (verbrauch.isNotEmpty()) {
                item(key = "jahr") {
                    AbschnittKarte("Verbrauch $jahr", icon = Icons.Filled.BarChart, modifier = Modifier.padding(top = 8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            verbrauch.take(15).forEach { (name, menge) ->
                                Row {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                    Text("$menge ×", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (verbrauch.size > 15) {
                                Text(
                                    "und ${verbrauch.size - 15} weitere",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    if (alleFragen) {
        BestaetigenDialog(
            titel = "Alles aufgefüllt?",
            text = "Die ganze Liste wird abgehakt. Das Material bleibt bei den Einsätzen eingetragen.",
            bestaetigen = "Alles abhaken",
            onOk = { alleFragen = false; vm.materialAufgefuellt(null) },
            onAbbrechen = { alleFragen = false },
        )
    }
}

@Composable
private fun AuffuellZeile(a: Auffuellen, modifier: Modifier, onAufgefuellt: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${a.menge} × ${a.name}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val herkunft = a.einsaetze.take(2).joinToString(", ") { e ->
                    listOfNotNull(e.nummer.trim().ifEmpty { null }?.let { "Nr. $it" }, datumDeutsch(e.datum).take(6)).joinToString(" · ")
                }
                Text(
                    "Einsatz $herkunft" + if (a.einsaetze.size > 2) " und ${a.einsaetze.size - 2} weitere" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onAufgefuellt, modifier = Modifier.semantics { contentDescription = "${a.name} aufgefüllt" }) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Erledigt")
            }
        }
    }
}

/** Material im Einsatz-Formular: antippen zum Hinzufügen, + und − für die Menge. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MaterialFelder(material: List<Verbrauch>, einsaetze: List<Einsatz>, onAendern: (List<Verbrauch>) -> Unit) {
    var anderes by rememberSaveable { mutableStateOf(false) }
    val vorschlaege = remember(einsaetze, material) { materialVorschlaege(einsaetze, material, n = 6) }
    if (material.isNotEmpty()) {
        Column {
            material.forEachIndexed { i, v ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(v.name, style = MaterialTheme.typography.bodyLarge)
                        if (v.aufgefuellt) {
                            Text("Schon aufgefüllt", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = {
                        onAendern(if (v.menge <= 1) material.filterIndexed { j, _ -> j != i } else material.ersetzt(i, v.copy(menge = v.menge - 1)))
                    }) { Icon(Icons.Filled.Remove, contentDescription = if (v.menge <= 1) "${v.name} entfernen" else "${v.name}: eins weniger") }
                    Text(
                        "${v.menge}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    IconButton(
                        onClick = { onAendern(material.ersetzt(i, v.copy(menge = v.menge + 1))) },
                        enabled = v.menge < Verbrauch.HOECHSTENS,
                    ) { Icon(Icons.Filled.Add, contentDescription = "${v.name}: eins mehr") }
                }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        vorschlaege.forEach { name ->
            AssistChip(
                onClick = { onAendern(material.plusMaterial(name)) },
                label = { Text(name) },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }
        AssistChip(onClick = { anderes = true }, label = { Text("Anderes …") })
    }
    if (anderes) {
        TextEingabeDialog(
            titel = "Material",
            label = "Was wurde verbraucht?",
            initial = "",
            onOk = { t ->
                if (t.isBlank()) {
                    "Bitte einen Namen eingeben"
                } else {
                    onAendern(material.plusMaterial(t))
                    anderes = false
                    null
                }
            },
            onAbbrechen = { anderes = false },
        )
    }
}

private fun List<Verbrauch>.ersetzt(i: Int, v: Verbrauch): List<Verbrauch> = mapIndexed { j, x -> if (j == i) v else x }
