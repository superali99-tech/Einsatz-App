package de.firstresponder.einsatzstatistik.ui

import de.firstresponder.einsatzstatistik.logik.monatNummer
import de.firstresponder.einsatzstatistik.logik.wochentagNummer
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.logik.MONATE
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE_KURZ
import de.firstresponder.einsatzstatistik.logik.datumDeutsch
import de.firstresponder.einsatzstatistik.logik.datumWert
import de.firstresponder.einsatzstatistik.logik.gesamtMin
import de.firstresponder.einsatzstatistik.logik.sortierSchluessel
import de.firstresponder.einsatzstatistik.logik.fehlendeAngaben
import de.firstresponder.einsatzstatistik.logik.heute
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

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
) {
    val heute = heute()
    var sucheAktiv by rememberSaveable { mutableStateOf(false) }
    var suche by rememberSaveable { mutableStateOf("") }
    val sortiert = remember(daten.einsaetze) { daten.einsaetze.sortedByDescending { it.sortierSchluessel() } }
    val gefiltert = remember(sortiert, suche) {
        val s = suche.trim()
        if (s.isEmpty()) sortiert else sortiert.filter { it.passtZu(s) }
    }
    val gruppen = remember(gefiltert) {
        gefiltert.groupBy { e -> e.datumWert()?.let { "${MONATE[it.monatNummer - 1]} ${it.year}" } ?: "Ohne Datum" }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Einsätze", fontWeight = FontWeight.SemiBold)
                        Text(
                            "First Responder · ${daten.einsaetze.size} erfasst",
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
                        Icon(if (sucheAktiv) Icons.Filled.Close else Icons.Filled.Search, contentDescription = "Suchen")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNeu,
                icon = {
                    Icon(
                        when {
                            !laeuftEinsatz -> Icons.Filled.Add
                            einsatzBeendet -> Icons.Filled.Check
                            else -> Icons.Filled.PlayArrow
                        },
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        when {
                            !laeuftEinsatz -> "Neuer Einsatz"
                            einsatzBeendet -> "Einsatz abschließen"
                            else -> "Einsatz fortsetzen"
                        },
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            kopf()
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
            when {
                daten.einsaetze.isEmpty() -> LeerZustand(
                    icon = Icons.Filled.MedicalServices,
                    titel = "Noch keine Einsätze erfasst",
                    text = "Tippe auf „Neuer Einsatz“, um den ersten Einsatz zu dokumentieren. " +
                        "Bestehende Einsätze aus der Excel-Tabelle lassen sich unter „Mehr“ importieren.",
                )
                gefiltert.isEmpty() -> LeerZustand(
                    icon = Icons.Filled.Search,
                    titel = "Keine Treffer",
                    text = "Kein Einsatz passt zu „$suche“.",
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    gruppen.forEach { (monat, liste) ->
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
                        items(liste, key = { it.id }) { e ->
                            EinsatzKarte(e, heute, Modifier.animateItem()) { onOeffnen(e.id) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EinsatzKarte(e: Einsatz, heute: LocalDate, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (hatOrt) Merkmal(Icons.Filled.Place, e.ort, Modifier.weight(1f, fill = false))
                    if (hatTransport) Merkmal(Icons.Filled.LocalHospital, e.krankenhaus.ifBlank { "Transport" }, Modifier.weight(1f, fill = false))
                    if (hatRth) Merkmal(Icons.Filled.Flight, e.rth.substringBefore("|").trim(), Modifier.weight(1f, fill = false))
                    if (hatNotiz) Merkmal(Icons.Filled.EditNote, "", beschreibung = "Mit Notiz")
                    if (unvollstaendig) Merkmal(Icons.Filled.PendingActions, "Unvollständig", hervorheben = true)
                }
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
