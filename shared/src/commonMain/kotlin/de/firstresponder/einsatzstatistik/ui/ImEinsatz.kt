package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.GpsStand
import de.firstresponder.einsatzstatistik.data.Vorlage
import de.firstresponder.einsatzstatistik.logik.AlarmErkennung
import de.firstresponder.einsatzstatistik.logik.EinsatzAktion
import de.firstresponder.einsatzstatistik.logik.anfahrtMin
import de.firstresponder.einsatzstatistik.logik.ausrueckenMin
import de.firstresponder.einsatzstatistik.logik.beschreibung
import de.firstresponder.einsatzstatistik.logik.datumWert
import de.firstresponder.einsatzstatistik.logik.jetztMillis
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.logik.zeitAus
import de.firstresponder.einsatzstatistik.plattform.BildschirmWachHalten
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

// ------------------------------------------------------------------ Vorlagen

/** Vorlagen als Chips oben im Formular eines neuen Einsatzes: ein Tipp füllt aus. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VorlagenLeiste(vorlagen: List<Vorlage>, onWahl: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Vorlage einsetzen", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            vorlagen.forEach { v ->
                AssistChip(
                    onClick = { onWahl(v.id) },
                    label = { Text(v.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
        }
    }
}

@Composable
fun VorlageWaehlenDialog(
    vorlagen: List<Vorlage>,
    onWahl: (String) -> Unit,
    onAbbrechen: () -> Unit,
    titel: String = "Vorlage einsetzen",
) {
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text(titel) },
        text = {
            LazyColumn {
                items(vorlagen, key = { it.id }) { v ->
                    ListItem(
                        headlineContent = { Text(v.name) },
                        supportingContent = { Text(v.beschreibung(), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.clickable { onWahl(v.id) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

// ------------------------------------------------------------------ Alarmtext

/**
 * Alarmtext einfügen (aus der Zwischenablage oder über „Teilen“): zeigt sofort, was erkannt wird.
 * Der Text selbst wird nicht gespeichert.
 */
@Composable
fun AlarmTextDialog(
    vorbelegt: String,
    einsatzOffen: Boolean,
    erkennen: (String) -> AlarmErkennung,
    onUebernehmen: (String) -> Unit,
    onAbbrechen: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(vorbelegt) }
    @Suppress("DEPRECATION")
    val zwischenablage = LocalClipboardManager.current
    val erkannt = remember(text) { if (text.isBlank()) null else erkennen(text) }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text("Alarmtext einfügen") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Alarm-SMS oder -Nachricht hier einfügen. Erkannt werden Stichwort, Alarmierung und Einsatznummer " +
                        "aus deinen Listen – und die Uhrzeit. Der Text selbst wird nicht gespeichert.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Alarmtext") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { zwischenablage.getText()?.text?.let { text = it } },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Aus der Zwischenablage einfügen")
                }
                val teile = erkannt?.let { k ->
                    listOfNotNull(
                        k.stichwort?.let { "Stichwort: $it" },
                        k.alarmierung?.let { "Alarmierung: $it" },
                        k.nummer?.let { "Einsatznummer: $it" },
                        k.zeit?.let { "Uhrzeit: $it" },
                    )
                }.orEmpty()
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            if (teile.isEmpty()) "Noch nichts erkannt" else "Erkannt",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        teile.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onUebernehmen(text) }, enabled = text.isNotBlank()) {
                Text(if (einsatzOffen) "Einsatz ergänzen" else "Einsatz starten")
            }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

// ------------------------------------------------------------------ Cockpit

/** Großer Knopf im Formular eines laufenden Einsatzes. */
@Composable
fun CockpitKnopf(onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    ) {
        Icon(Icons.Filled.Speed, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Cockpit öffnen – große Knöpfe für Status und Ende")
    }
}

/** Uhr seit dem Alarm: „12:34“ oder „1:02:03“. */
private fun seitAlarmText(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sek = s % 60
    fun zwei(n: Long) = n.toString().padStart(2, '0')
    return if (h > 0) "$h:${zwei(m)}:${zwei(sek)}" else "${zwei(m)}:${zwei(sek)}"
}

/** „23 Minuten 44 Sekunden“ – für den Screenreader. */
private fun seitAlarmGesprochen(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sek = s % 60
    return listOfNotNull(
        if (h > 0) "$h ${if (h == 1L) "Stunde" else "Stunden"}" else null,
        "$m ${if (m == 1L) "Minute" else "Minuten"}",
        if (h == 0L) "$sek ${if (sek == 1L) "Sekunde" else "Sekunden"}" else null,
    ).joinToString(" ")
}

private fun alarmMillis(e: Einsatz): Long? {
    val d = e.datumWert() ?: return null
    val t = zeitAus(e.alarmzeit) ?: return null
    return LocalDateTime(d, t).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
}

/**
 * Einsatz-Cockpit: ganzer Bildschirm für den laufenden Einsatz – große Knöpfe für Status 3, Status 4
 * und Ende, die Uhr seit dem Alarm und die GPS-Kilometer. Der Bildschirm bleibt an.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EinsatzCockpit(
    e: Einsatz,
    gps: GpsStand?,
    onAktion: (EinsatzAktion) -> Unit,
    onZuruecknehmen: (EinsatzAktion) -> Unit,
    onSchliessen: () -> Unit,
) {
    BildschirmWachHalten()
    val vorschau = LocalInspectionMode.current
    val jetzt by produceState(jetztMillis(), vorschau) {
        if (vorschau) return@produceState
        while (true) {
            value = jetztMillis()
            delay(1000 - value % 1000)
        }
    }
    val alarm = alarmMillis(e)
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onSchliessen) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zum Formular")
                    }
                },
                title = {
                    Column {
                        Text("Einsatz läuft", fontWeight = FontWeight.SemiBold)
                        val zeile = listOf(e.stichwort, e.eigenesFahrzeug).filter { it.isNotBlank() }.joinToString(" · ")
                        if (zeile.isNotEmpty()) {
                            Text(zeile, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---------------- Uhr seit Alarm
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (e.alarmzeit.isBlank()) "Keine Alarmzeit" else "Seit Alarm um ${e.alarmzeit}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    val dauer = alarm?.let { jetzt - it }
                    val uhr = dauer?.let { seitAlarmText(it) } ?: "–"
                    Text(
                        uhr,
                        fontSize = 56.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.semantics {
                            contentDescription = "Seit dem Alarm: " + (dauer?.let { seitAlarmGesprochen(it) } ?: "unbekannt")
                        },
                    )
                    if (dauer != null) {
                        // Damit die Uhr nicht wie eine Uhrzeit gelesen wird
                        Text(
                            if (dauer >= 3_600_000L) "Std : Min : Sek" else "Min : Sek",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.clearAndSetSemantics { },
                        )
                    }
                    if (gps != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Route, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "GPS: ${zahlDeutsch(gps.meter / 1000.0, 1)} km" + if (gps.fertig) " (fertig)" else "",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }

            StatusKnopf(
                titel = "Status 3",
                untertitel = "Ausrücken",
                icon = Icons.Filled.LocalShipping,
                zeit = e.status3,
                info = e.ausrueckenMin()?.let { "$it min nach Alarm" },
                onSetzen = { onAktion(EinsatzAktion.STATUS3) },
                onZuruecknehmen = { onZuruecknehmen(EinsatzAktion.STATUS3) },
            )
            StatusKnopf(
                titel = "Status 4",
                untertitel = "Ankunft am Einsatzort",
                icon = Icons.Filled.Place,
                zeit = e.status4,
                info = e.anfahrtMin()?.let { "Anfahrt $it min" },
                onSetzen = { onAktion(EinsatzAktion.STATUS4) },
                onZuruecknehmen = { onZuruecknehmen(EinsatzAktion.STATUS4) },
            )
            StatusKnopf(
                titel = "Einsatzende",
                untertitel = "Danach geht es im Formular weiter",
                icon = Icons.Filled.Flag,
                zeit = e.ende,
                info = null,
                onSetzen = { onAktion(EinsatzAktion.ENDE) },
                onZuruecknehmen = { onZuruecknehmen(EinsatzAktion.ENDE) },
                gefaehrlich = true,
            )
            Text(
                "Der Bildschirm bleibt an, solange das Cockpit offen ist. Vertippt? Mit „Zurücknehmen“ die Zeit wieder leeren.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusKnopf(
    titel: String,
    untertitel: String,
    icon: ImageVector,
    zeit: String,
    info: String?,
    onSetzen: () -> Unit,
    onZuruecknehmen: () -> Unit,
    gefaehrlich: Boolean = false,
) {
    if (zeit.isBlank()) {
        Button(
            onClick = onSetzen,
            shape = RoundedCornerShape(20.dp),
            colors = if (gefaehrlich) {
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary)
            } else {
                ButtonDefaults.buttonColors()
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("$titel jetzt", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(untertitel, style = MaterialTheme.typography.bodyMedium)
            }
        }
    } else {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 88.dp),
        ) {
            Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    // Oben Status und Uhrzeit, darunter Abstand zum Alarm und „Zurücknehmen“
                    Row(Modifier.padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            titel,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(zeit, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            info.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onZuruecknehmen) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Zurücknehmen")
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ Vorlagen verwalten (Stammdaten)

/** Vorlagen umbenennen, löschen oder direkt einen Einsatz damit beginnen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VorlagenSeite(vm: AppViewModel, daten: AppDaten, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    var umbenennen by remember { mutableStateOf<Vorlage?>(null) }
    ZurueckTaste(aktiv = umbenennen == null) { onZurueck() }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                title = {
                    Column {
                        Text("Vorlagen", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (daten.vorlagen.size == 1) "1 Vorlage" else "${daten.vorlagen.size} Vorlagen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "hinweis") {
                Text(
                    "Eine Vorlage füllt Fahrzeug, Einsatzart, Ort, Besatzung, Stichwort und mehr mit einem Tipp aus. " +
                        "Anlegen im Einsatzformular: ⋮ → „Als Vorlage speichern …“.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            if (daten.vorlagen.isEmpty()) {
                item(key = "leer") {
                    LeerZustand(
                        icon = Icons.Filled.Bookmark,
                        titel = "Noch keine Vorlagen",
                        text = "Zum Beispiel „Nachtdienst RTW“ oder „Hausnotruf Musterstadt“ – für Einsätze, die oft gleich ablaufen.",
                    )
                }
            }
            items(daten.vorlagen, key = { it.id }) { v ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(),
                ) {
                    ListItem(
                        headlineContent = { Text(v.name, fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text(v.beschreibung(), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { Icon(Icons.Filled.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { vm.vorlageLoeschen(v.id) }) { Text("Löschen") }
                        TextButton(onClick = { umbenennen = v }) { Text("Umbenennen") }
                        TextButton(onClick = { vm.neuerEinsatzMitVorlage(v.id) }) { Text("Einsatz beginnen") }
                    }
                }
            }
        }
    }
    umbenennen?.let { v ->
        TextEingabeDialog(
            titel = "Vorlage umbenennen",
            label = "Name",
            initial = v.name,
            onOk = { name -> vm.vorlageUmbenennen(v.id, name).also { if (it == null) umbenennen = null } },
            onAbbrechen = { umbenennen = null },
        )
    }
}
