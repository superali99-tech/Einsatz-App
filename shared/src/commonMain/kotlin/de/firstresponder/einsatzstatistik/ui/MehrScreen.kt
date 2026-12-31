package de.firstresponder.einsatzstatistik.ui

import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.School
import de.firstresponder.einsatzstatistik.ExtraSeite
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudSync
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
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.Darstellung
import de.firstresponder.einsatzstatistik.plattform.rememberBenachrichtigungsErlaubnis
import de.firstresponder.einsatzstatistik.plattform.rememberDateiOeffnen
import de.firstresponder.einsatzstatistik.plattform.rememberSpeichernUnter
import de.firstresponder.einsatzstatistik.logik.alsIso
import de.firstresponder.einsatzstatistik.logik.heute as heutigesDatum
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.Quelle
import de.firstresponder.einsatzstatistik.data.Vorgaben
import de.firstresponder.einsatzstatistik.logik.zeitpunktDeutsch

private const val XLSX_TYP = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Reiter "Mehr": Profil, Kollegen, Sichern, Einstellungen (Updates, Benachrichtigung, Darstellung), Hinweise, Datenschutz. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MehrScreen(
    vm: AppViewModel,
    daten: AppDaten,
    snackbar: SnackbarHostState,
) {
    val exportStarten = rememberSpeichernUnter(XLSX_TYP) { vm.excelExportieren(it) }
    val backupStarten = rememberSpeichernUnter("application/json") { vm.backupSpeichern(it) }
    val importStarten = rememberDateiOeffnen { vm.dateiPruefen(it) }
    val heute = heutigesDatum().alsIso()
    var berichtOffen by rememberSaveable { mutableStateOf(false) }
    BerichtWahl(vm, daten, berichtOffen) { berichtOffen = false }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text("Mehr", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Profil, Sichern, Bericht, Einstellungen, Datenschutz",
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
            KontoKarte(vm)

            KollegenKarte(vm, daten)

            CloudKarte(vm)

            AbschnittKarte("Checklisten, Material & Fristen") {
                Aktion(
                    icon = Icons.Filled.Checklist,
                    titel = "Checklisten",
                    text = "Fahrzeugcheck, Desinfektion und eigene Listen zum Abhaken",
                    aktiv = true,
                ) { vm.extraSeiteOeffnen(ExtraSeite.CHECKLISTEN) }
                Aktion(
                    icon = Icons.Filled.Inventory2,
                    titel = "Auffüllen",
                    text = "Was bei Einsätzen verbraucht und noch nicht ersetzt wurde",
                    aktiv = true,
                ) { vm.extraSeiteOeffnen(ExtraSeite.MATERIAL) }
                Aktion(
                    icon = Icons.Filled.School,
                    titel = "Fortbildungen & Fristen",
                    text = "Stunden sammeln und rechtzeitig an ablaufende Nachweise erinnert werden",
                    aktiv = true,
                ) { vm.extraSeiteOeffnen(ExtraSeite.FRISTEN) }
            }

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
                ) { exportStarten("Einsatzstatistik_$heute.xlsx") }
                Aktion(
                    icon = Icons.Filled.FileUpload,
                    titel = "Excel, Backup oder Einladung öffnen",
                    text = "Die bisherige Excel-Vorlage (.xlsx), ein Backup dieser App (.json), die Einladung " +
                        "eines Kollegen oder Einsätze, die dir jemand geschickt hat. Vor dem Übernehmen wird eine Vorschau gezeigt.",
                    aktiv = !vm.arbeitet,
                ) { importStarten() }
                Aktion(
                    icon = Icons.Filled.Backup,
                    titel = "Backup speichern",
                    text = "Komplette Sicherung als Datei, z. B. in der Cloud oder auf dem PC. Damit lässt sich alles auf einem neuen Handy wiederherstellen.",
                    aktiv = !vm.arbeitet,
                ) { backupStarten("Einsatz-App-Backup_$heute.json") }
                BackupPasswortZeilen(vm)
            }

            SicherungKarte(vm)

            DatenPflegeKarte(vm, daten)

            AuswertungKarte(vm, onBericht = { berichtOffen = true })

            BereichsTitel("Einstellungen")

            UpdateKarte(vm)

            BenachrichtigungKarte(vm.system)

            ErfassenKarte(vm)

            BereichsTitel("Handy-Funktionen")

            SchnellstartKarte(vm)

            AlarmKarte(vm)

            GpsKarte(vm)

            KalenderKarte(vm, daten)

            SperreKarte(vm)

            DarstellungKarte(vm)

            BereichsTitel("Infos & Rechtliches")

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

            RechtlichesKarte(vm)

            AbschnittKarte("Über die App") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Einsatz-App ${vm.versionName}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "First Responder · Einsatzstatistik. Umsetzung der Excel-Vorlage als App: Einsätze erfassen, " +
                                "Stammdaten pflegen, alle Auswertungen automatisch.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Alle Einsatzdaten bleiben auf diesem Gerät, auch dein Konto – außer du richtest „Cloud & KI“ " +
                                "ein: Dann liegt eine Kopie auf dem Server (bei Cloudflare in der EU), und verbundene " +
                                "KI-Assistenten können damit arbeiten. Die App funktioniert komplett ohne Internet; Internet " +
                                "wird sonst nur für Updates (automatische Updates abschaltbar) und, wenn GPS an ist, für den " +
                                "Ortsnamen genutzt. Regelmäßig ein Backup speichern oder die automatische Sicherung " +
                                "einschalten, damit beim Handywechsel nichts verloren geht – der Abgleich ersetzt keine Sicherung.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Update-Suche: installierte Version und die Suche. Ist eine neue Version da, stehen dort
 * „Aktualisieren“ und ihre Neuerungen; auf Android auch, ob sie schon geladen ist und wann sie kommt.
 */
@Composable
private fun UpdateKarte(vm: AppViewModel) {
    val uri = LocalUriHandler.current
    val android = vm.system != "ios"
    AbschnittKarte("Updates", icon = Icons.Filled.SystemUpdate) {
        val u = vm.update
        if (u != null) {
            val farbe = MaterialTheme.colorScheme.onTertiaryContainer
            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Neue Version ${u.version}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = farbe,
                            )
                            Text("Installiert: ${vm.versionName}", style = MaterialTheme.typography.bodySmall, color = farbe)
                        }
                        Button(
                            onClick = { if (vm.updateDirekt) vm.aktualisieren() else runCatching { uri.openUri(u.seite) } },
                            enabled = !vm.updateLaedt && !vm.updateWirdInstalliert,
                        ) { Text(if (vm.updateDirekt && vm.updateBereit) "Jetzt installieren" else "Aktualisieren") }
                    }
                    updateZustand(vm)?.let { z ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (vm.updateBereit) Icons.Filled.CheckCircle else Icons.Filled.Autorenew,
                                contentDescription = null,
                                tint = farbe,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(z, style = MaterialTheme.typography.bodyMedium, color = farbe)
                        }
                    }
                    vm.updateFehler?.let { f ->
                        Text(f, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (vm.updateLaedt) {
                        val f = vm.updateFortschritt
                        if (f != null) {
                            LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth())
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        Text(
                            "Wird geladen …" + if (f != null) " ${(f * 100).toInt()} %" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = farbe,
                        )
                    }
                    HorizontalDivider(color = farbe.copy(alpha = 0.18f))
                    Text("Neuerungen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = farbe)
                    UpdateNeuerungen(u.hinweise, farbe = farbe)
                    Text(
                        updateHinweis(vm.updateDirekt, vm.system, vonSelbst = vm.updateBereit && vm.updateOhneNachfrage),
                        style = MaterialTheme.typography.bodySmall,
                        color = farbe.copy(alpha = 0.8f),
                    )
                }
            }
        } else {
            Text("Installiert: Version ${vm.versionName}", style = MaterialTheme.typography.bodyMedium)
        }
        val stand = vm.updateStatus ?: if (vm.updateZuletztGeprueft > 0) {
            "Zuletzt nachgesehen: " + zeitpunktDeutsch(vm.updateZuletztGeprueft)
        } else {
            "Noch nicht nachgesehen"
        }
        Text(stand, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Aktion(
            icon = Icons.Filled.Refresh,
            titel = if (vm.updateSucht) "Suche läuft …" else "Nach Updates suchen",
            text = "Fragt auf GitHub nach einer neueren Version. Einsatzdaten werden dabei nicht gesendet.",
            aktiv = !vm.updateSucht,
        ) { vm.updatePruefen() }
        Zeile(
            onClick = { vm.automatischeUpdatesSetzen(!vm.automatischeUpdates) },
            links = { Icon(Icons.Filled.Autorenew, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            rechts = { Switch(checked = vm.automatischeUpdates, onCheckedChange = vm::automatischeUpdatesSetzen) },
        ) {
            Text(if (android) "Automatisch aktualisieren" else "Automatisch nachsehen", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (android) {
                    "Neue Versionen lädt die App selbst und installiert sie, sobald du sie verlässt – " +
                        "nie während eines Einsatzes."
                } else {
                    "Beim Öffnen der App, höchstens einmal pro Stunde"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (vm.updateErlaubnisZeigen) {
            Aktion(
                icon = Icons.Filled.VerifiedUser,
                titel = "Einmal erlauben: Apps installieren",
                text = "Dann kommen Updates ganz von selbst, ohne Nachfrage. Die App installiert damit nur ihre eigenen Updates.",
                aktiv = true,
            ) { vm.updateErlaubnisOeffnen() }
        }
        Aktion(
            icon = Icons.Filled.AutoAwesome,
            titel = "Was ist neu?",
            text = "Die Neuerungen der installierten Version ${vm.versionName}",
            aktiv = true,
        ) { vm.neuigkeitenOeffnen() }
    }
}

/** Was mit der gefundenen Version gerade passiert (nur Android); null = nichts Besonderes. */
private fun updateZustand(vm: AppViewModel): String? = when {
    !vm.updateDirekt || vm.updateLaedt -> null
    vm.updateWirdInstalliert -> "Wird gerade installiert …"
    !vm.updateBereit -> null
    vm.updateOhneNachfrage -> "Geladen. Wird installiert, sobald du die App verlässt."
    else -> "Geladen und bereit zur Installation."
}

/** „Cloud & KI“: Stand des Abgleichs; öffnet die eigene Seite. */
@Composable
private fun CloudKarte(vm: AppViewModel) {
    val c = vm.cloud
    val verbunden = c.zugang != null
    AbschnittKarte(
        "Cloud & KI",
        icon = Icons.Filled.Cloud,
        untertitel = if (verbunden) cloudUntertitel(c) else "Abgleich und KI-Assistenten (ChatGPT, Claude)",
    ) {
        Aktion(
            icon = if (verbunden) Icons.Filled.SmartToy else Icons.Filled.CloudSync,
            titel = if (verbunden) "Abgleich und KI verwalten" else "Einrichten",
            text = if (verbunden) {
                "KI verbinden, Kopplungscode, verbundene Assistenten, Protokoll und Freigabe der Patientendaten."
            } else {
                "Daten mit deinem eigenen Server abgleichen und ChatGPT oder Claude Einsätze erfassen und auswerten " +
                    "lassen. Ohne Verbindung bleibt alles nur auf diesem Handy."
            },
            aktiv = true,
        ) { vm.cloudSeiteOeffnen() }
    }
}

/** Überschrift zwischen den Karten, z. B. „Einstellungen“. */
@Composable
private fun BereichsTitel(titel: String) {
    Text(
        titel,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

/** Erklärt die Einsatz-Benachrichtigung und zeigt, ob sie erlaubt ist. */
@Composable
private fun BenachrichtigungKarte(system: String) {
    val erlaubnis = rememberBenachrichtigungsErlaubnis()
    val erlaubt = erlaubnis.erlaubt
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
            text = if (system == "ios") "In den iPhone-Einstellungen ändern" else "In den Android-Einstellungen ändern",
            aktiv = true,
        ) {
            if (erlaubt) erlaubnis.einstellungenOeffnen() else erlaubnis.anfragen { }
        }
    }
}

@Composable
internal fun Zeile(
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

/** Antippbare Zeile mit Symbol, Titel und Erklärung. [gefahr]: rot, z. B. für Löschen. */
@Composable
internal fun Aktion(icon: ImageVector, titel: String, text: String, aktiv: Boolean, gefahr: Boolean = false, onClick: () -> Unit) {
    val farbe = when {
        !aktiv -> MaterialTheme.colorScheme.outline
        gefahr -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    Zeile(
        onClick = onClick,
        aktiv = aktiv,
        links = { Icon(icon, contentDescription = null, tint = farbe) },
    ) {
        Text(
            titel,
            style = MaterialTheme.typography.bodyLarge,
            color = if (gefahr && aktiv) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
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
