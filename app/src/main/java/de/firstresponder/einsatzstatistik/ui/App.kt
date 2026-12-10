package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.ImportVorschau
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class Bereich(val titel: String, val icon: ImageVector) {
    EINSAETZE("Einsätze", Icons.AutoMirrored.Filled.ListAlt),
    STATISTIK("Statistik", Icons.Filled.BarChart),
    STAMMDATEN("Stammdaten", Icons.Filled.Tune),
    MEHR("Mehr", Icons.Filled.MoreHoriz),
}

@Composable
fun EinsatzApp(vm: AppViewModel) {
    val daten by vm.daten.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var bereich by rememberSaveable { mutableStateOf(Bereich.EINSAETZE) }

    LaunchedEffect(vm) {
        vm.meldungen.collect { text ->
            snackbar.currentSnackbarData?.dismiss()
            launch { snackbar.showSnackbar(text, withDismissAction = true) }
        }
    }

    if (!vm.geladen) {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator() }
        return
    }

    val entwurf = vm.entwurf
    if (entwurf != null) {
        EinsatzEditor(vm, daten, entwurf, snackbar)
    } else {
        val navigation: @Composable () -> Unit = {
            NavigationBar {
                Bereich.entries.forEach { b ->
                    NavigationBarItem(
                        selected = bereich == b,
                        onClick = { bereich = b },
                        icon = { Icon(b.icon, contentDescription = null) },
                        label = { Text(b.titel) },
                    )
                }
            }
        }
        when (bereich) {
            Bereich.EINSAETZE -> EinsaetzeScreen(
                daten = daten,
                onNeu = vm::neuerEinsatz,
                onOeffnen = vm::bearbeiten,
                snackbar = snackbar,
                navigation = navigation,
            )
            Bereich.STATISTIK -> StatistikScreen(daten, navigation)
            Bereich.STAMMDATEN -> StammdatenScreen(vm, daten, snackbar, navigation)
            Bereich.MEHR -> MehrScreen(vm, daten, snackbar, navigation)
        }
    }

    if (entwurf != null && vm.entwurfWiederhergestellt) {
        WiederhergestelltHinweis(vm)
    }

    vm.importVorschau?.let { v ->
        ImportDialog(
            vorschau = v,
            aktuell = daten,
            onOk = {
                vm.importUebernehmen()
                bereich = Bereich.EINSAETZE
            },
            onAbbrechen = vm::importVerwerfen,
        )
    }
}

/** Kurzer Hinweis, wenn nach einem Neustart ein ungespeicherter Entwurf wiederhergestellt wurde. */
@Composable
private fun WiederhergestelltHinweis(vm: AppViewModel) {
    var gezeigt by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!gezeigt) {
            gezeigt = true
            vm.meldung("Nicht gespeicherter Einsatz wiederhergestellt")
        }
    }
}

@Composable
private fun ImportDialog(vorschau: ImportVorschau, aktuell: AppDaten, onOk: () -> Unit, onAbbrechen: () -> Unit) {
    when (vorschau) {
        is ImportVorschau.Excel -> {
            val p = vorschau.paket
            val neues = vorschau.neueEinsaetze.isNotEmpty() || vorschau.neueListenEintraege > 0 ||
                vorschau.neuePersonen > 0 || vorschau.neueStichworte > 0
            AlertDialog(
                onDismissRequest = onAbbrechen,
                title = { Text("Excel-Datei übernehmen?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZahlZeile(vorschau.neueEinsaetze.size, "neue Einsätze", "neuer Einsatz", hervorheben = true)
                        if (vorschau.doppelte > 0) {
                            ZahlZeile(vorschau.doppelte, "Einsätze schon vorhanden (gleiche Nummer und Datum) – werden übersprungen", "Einsatz schon vorhanden – wird übersprungen")
                        }
                        if (p.ohneNummer > 0) {
                            ZahlZeile(p.ohneNummer, "Zeilen ohne Einsatznummer – werden übersprungen", "Zeile ohne Einsatznummer – wird übersprungen")
                        }
                        if (vorschau.neueListenEintraege > 0) ZahlZeile(vorschau.neueListenEintraege, "neue Stammdaten-Einträge", "neuer Stammdaten-Eintrag")
                        if (vorschau.neuePersonen > 0) ZahlZeile(vorschau.neuePersonen, "neue Personen in der Besatzung", "neue Person in der Besatzung")
                        if (vorschau.neueStichworte > 0) ZahlZeile(vorschau.neueStichworte, "neue Stichwörter", "neues Stichwort")
                        Text(
                            if (neues) "Vorhandene Daten bleiben erhalten, es wird nur ergänzt."
                            else "Die Datei enthält nichts, was nicht schon in der App ist.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    if (neues) TextButton(onClick = onOk) { Text("Übernehmen") }
                    else TextButton(onClick = onAbbrechen) { Text("Schließen") }
                },
                dismissButton = if (neues) ({ TextButton(onClick = onAbbrechen) { Text("Abbrechen") } }) else null,
            )
        }
        is ImportVorschau.Backup -> {
            val zeit = vorschau.zeitpunkt?.let {
                DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm").format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))
            }
            val d = vorschau.daten
            AlertDialog(
                onDismissRequest = onAbbrechen,
                title = { Text("Backup wiederherstellen?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (zeit != null) Text("Backup vom $zeit", style = MaterialTheme.typography.titleSmall)
                        ZahlZeile(d.einsaetze.size, "Einsätze", "Einsatz", hervorheben = true)
                        ZahlZeile(d.besatzung.size, "Personen", "Person")
                        ZahlZeile(d.stichworte.size, "Stichwörter", "Stichwort")
                        Text(
                            "Achtung: Alle aktuellen Daten in der App (${zahlDeutsch(aktuell.einsaetze.size)} Einsätze) " +
                                "werden durch das Backup ersetzt. Tipp: Vorher selbst ein Backup speichern.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = onOk) { Text("Wiederherstellen", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
            )
        }
    }
}

@Composable
private fun ZahlZeile(n: Int, mehrzahl: String, einzahl: String, hervorheben: Boolean = false) {
    Text(
        "${zahlDeutsch(n)} ${if (n == 1) einzahl else mehrzahl}",
        style = if (hervorheben) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
        fontWeight = if (hervorheben) FontWeight.SemiBold else null,
    )
}
