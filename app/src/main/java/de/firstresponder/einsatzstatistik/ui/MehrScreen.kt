package de.firstresponder.einsatzstatistik.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.BuildConfig
import de.firstresponder.einsatzstatistik.Darstellung
import de.firstresponder.einsatzstatistik.benachrichtigung.EinsatzBenachrichtigung
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Quelle
import de.firstresponder.einsatzstatistik.data.Vorgaben
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val XLSX_TYP = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Reiter "Mehr": Excel-Austausch, Backup, Darstellung, Hinweise und Quellen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MehrScreen(
    vm: AppViewModel,
    daten: AppDaten,
    snackbar: SnackbarHostState,
) {
    val exportStarten = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(XLSX_TYP)) { uri ->
        if (uri != null) vm.excelExportieren(uri)
    }
    val backupStarten = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.backupSpeichern(uri)
    }
    val importStarten = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.dateiPruefen(uri)
    }
    val heute = LocalDate.now()

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("Mehr", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Sichern, austauschen, Darstellung, Quellen",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
                if (vm.arbeitet) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AbschnittKarte("Daten sichern & austauschen") {
                Text(
                    "${daten.einsaetze.size} Einsätze · ${daten.besatzung.size} Personen · ${daten.stichworte.size} Stichwörter",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Aktion(
                    icon = Icons.Filled.FileDownload,
                    titel = "Als Excel-Datei exportieren",
                    text = "Alle Einsätze mit berechneten Spalten, Statistik, Besatzung, Stammdaten und Stichwortkatalog.",
                    aktiv = !vm.arbeitet,
                ) { exportStarten.launch("Einsatzstatistik_$heute.xlsx") }
                Aktion(
                    icon = Icons.Filled.FileUpload,
                    titel = "Excel-Tabelle oder Backup importieren",
                    text = "Die bisherige Excel-Vorlage (.xlsx) oder ein Backup dieser App (.json). Vor dem Übernehmen wird eine Vorschau gezeigt.",
                    aktiv = !vm.arbeitet,
                ) { importStarten.launch(arrayOf("*/*")) }
                Aktion(
                    icon = Icons.Filled.Backup,
                    titel = "Backup speichern",
                    text = "Komplette Sicherung als Datei, z. B. in der Cloud oder auf dem PC. Damit lässt sich alles auf einem neuen Handy wiederherstellen.",
                    aktiv = !vm.arbeitet,
                ) { backupStarten.launch("Einsatz-App-Backup_$heute.json") }
            }

            UpdateKarte(vm)

            BenachrichtigungKarte()

            AbschnittKarte("Darstellung") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        val alle = Darstellung.entries
                        alle.forEachIndexed { i, d ->
                            SegmentedButton(
                                selected = vm.darstellung == d,
                                onClick = { vm.darstellungSetzen(d) },
                                shape = SegmentedButtonDefaults.itemShape(i, alle.size),
                                label = { Text(d.titel) },
                            )
                        }
                    }
                }
                Text(
                    "Dunkel entspricht den Farben der Excel-Vorlage. „System“ folgt der Einstellung des Handys.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AbschnittKarte("Hinweise") {
                Vorgaben.HINWEISE.forEach { h ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            if (h.startsWith("Keine Patientennamen")) Icons.Filled.Shield else Icons.Filled.Lightbulb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Text(h, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            AbschnittKarte("Quellen") {
                Text(
                    "Öffentlich recherchierte Angaben aus der Excel-Vorlage. Örtliche Alarm- und Ausrückeordnung ist maßgeblich.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column {
                    Vorgaben.QUELLEN_ALLGEMEIN.forEachIndexed { i, q ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        QuellenZeile(q)
                    }
                    var funkOffen by rememberSaveable { mutableStateOf(false) }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Zeile(
                        onClick = { funkOffen = !funkOffen },
                        rechts = { Icon(if (funkOffen) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null) },
                    ) {
                        Text("Funkrufnamen (${Vorgaben.QUELLEN_FUNKRUFNAMEN.size})", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (funkOffen) "Zum Einklappen antippen" else "Quellen der einzelnen Funkkennungen anzeigen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (funkOffen) {
                        Vorgaben.QUELLEN_FUNKRUFNAMEN.forEach { q ->
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            QuellenZeile(q)
                        }
                    }
                }
            }

            AbschnittKarte("Über die App") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Einsatz-App ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "First Responder · Einsatzstatistik. Umsetzung der Excel-Vorlage als App: Einsätze erfassen, " +
                                "Stammdaten pflegen, alle Auswertungen automatisch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Alle Einsatzdaten bleiben ausschließlich auf diesem Gerät – kein Konto nötig. Internet wird nur " +
                                "für die Suche nach Updates genutzt (abschaltbar). Regelmäßig ein Backup speichern, damit " +
                                "beim Handywechsel nichts verloren geht.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/** Installierte Version, gefundene Updates und die Update-Suche. */
@Composable
private fun UpdateKarte(vm: AppViewModel) {
    AbschnittKarte("Updates", icon = Icons.Filled.SystemUpdate) {
        val u = vm.update
        if (u != null) {
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Version ${u.version} ist verfügbar",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Text(
                            "Installiert: ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                    FilledTonalButton(onClick = vm::updateAnsehen) { Text("Ansehen") }
                }
            }
        } else {
            Text("Installiert: Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium)
        }
        val stand = vm.updateStatus ?: if (vm.updateZuletztGeprueft > 0) {
            "Zuletzt nachgesehen: " + DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm")
                .format(Instant.ofEpochMilli(vm.updateZuletztGeprueft).atZone(ZoneId.systemDefault()))
        } else {
            "Noch nicht nachgesehen"
        }
        Text(stand, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Aktion(
            icon = Icons.Filled.Refresh,
            titel = if (vm.updateSucht) "Suche läuft …" else "Jetzt nach Updates suchen",
            text = "Fragt auf GitHub nach einer neueren Version. Einsatzdaten werden dabei nicht gesendet.",
            aktiv = !vm.updateSucht,
        ) { vm.updatePruefen() }
        Zeile(
            onClick = { vm.automatischeUpdatesSetzen(!vm.automatischeUpdates) },
            links = { Icon(Icons.Filled.Autorenew, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            rechts = { Switch(checked = vm.automatischeUpdates, onCheckedChange = vm::automatischeUpdatesSetzen) },
        ) {
            Text("Automatisch nachsehen", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Beim Öffnen der App, höchstens zweimal am Tag",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Aktion(
            icon = Icons.Filled.AutoAwesome,
            titel = "Was ist neu?",
            text = "Die Neuerungen dieser Version",
            aktiv = true,
        ) { vm.neuigkeitenOeffnen() }
    }
}

/** Erklärt die Einsatz-Benachrichtigung und zeigt, ob sie erlaubt ist. */
@Composable
private fun BenachrichtigungKarte() {
    val ctx = LocalContext.current
    var erlaubt by remember { mutableStateOf(EinsatzBenachrichtigung.erlaubt(ctx)) }
    LifecycleResumeEffect(Unit) {
        erlaubt = EinsatzBenachrichtigung.erlaubt(ctx)
        onPauseOrDispose { }
    }
    AbschnittKarte("Benachrichtigung im Einsatz", icon = Icons.Filled.NotificationsActive) {
        Text(
            "Bei einem neuen Einsatz bei der Alarmzeit auf „Jetzt“ tippen (oder „Laufender Einsatz“ einschalten). " +
                "Dann zeigt eine Benachrichtigung Datum, Alarmzeit, Fahrzeug und die Dauer. Status 3, Status 4 und " +
                "Einsatzende lassen sich direkt dort antippen. Nach dem Ende steht dort „von … bis …“, bis der Einsatz " +
                "gespeichert ist.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Aktion(
            icon = if (erlaubt) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff,
            titel = if (erlaubt) "Benachrichtigungen sind erlaubt" else "Benachrichtigungen sind ausgeschaltet",
            text = "In den Android-Einstellungen ändern",
            aktiv = true,
        ) {
            runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
}

@Composable
private fun Zeile(
    onClick: (() -> Unit)?,
    aktiv: Boolean = true,
    links: (@Composable () -> Unit)? = null,
    rechts: (@Composable () -> Unit)? = null,
    inhalt: @Composable ColumnScope.() -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(enabled = aktiv, onClick = onClick) else Modifier)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        links?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp), content = inhalt)
        rechts?.invoke()
    }
}

@Composable
private fun Aktion(icon: ImageVector, titel: String, text: String, aktiv: Boolean, onClick: () -> Unit) {
    Zeile(
        onClick = onClick,
        aktiv = aktiv,
        links = {
            Icon(
                icon,
                contentDescription = null,
                tint = if (aktiv) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            )
        },
    ) {
        Text(titel, style = MaterialTheme.typography.bodyLarge)
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QuellenZeile(q: Quelle) {
    val uri = LocalUriHandler.current
    val hatLink = q.link.isNotBlank()
    Zeile(
        onClick = if (hatLink) ({ runCatching { uri.openUri(q.link) } }) else null,
        rechts = if (hatLink) ({ Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Link öffnen", modifier = Modifier.size(18.dp)) }) else null,
    ) {
        Text(q.thema, style = MaterialTheme.typography.bodyLarge)
        Text(q.information, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (hatLink) {
            Text(
                q.link.removePrefix("https://").removePrefix("http://").removePrefix("www."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
