package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.CloudSteuerung
import de.firstresponder.einsatzstatistik.RechtsSeite
import de.firstresponder.einsatzstatistik.abgleich.KiEintrag
import de.firstresponder.einsatzstatistik.abgleich.KiVerbindung
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.logik.zeitpunktDeutsch
import de.firstresponder.einsatzstatistik.plattform.Teilen
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import de.firstresponder.einsatzstatistik.plattform.rememberTeilen

/** Rückfragen auf der Seite „Cloud & KI“. */
private sealed interface CloudFrage {
    data object Trennen : CloudFrage
    data object KontoLoeschen : CloudFrage
    data object Geraetelink : CloudFrage
    data object SensibelAn : CloudFrage
    data class KiTrennen(val v: KiVerbindung) : CloudFrage
}

/**
 * Seite „Cloud & KI“: mit dem eigenen Server verbinden (automatischer Abgleich zwischen den eigenen
 * Geräten) und KI-Assistenten wie ChatGPT oder Claude über MCP anbinden – mit Kopplungscode,
 * Liste der Verbindungen, Protokoll und dem Schalter für Patientendaten.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudSeite(vm: AppViewModel, snackbar: SnackbarHostState, onZurueck: () -> Unit) {
    val c = vm.cloud
    var frage by remember { mutableStateOf<CloudFrage?>(null) }
    val teilen = rememberTeilen { vm.meldung(it) }
    val zwischenablage = LocalClipboardManager.current
    val kopieren = { text: String, meldung: String ->
        zwischenablage.setText(AnnotatedString(text))
        vm.meldung(meldung)
    }

    ZurueckTaste(aktiv = frage == null) { onZurueck() }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                    },
                    title = {
                        Column {
                            Text("Cloud & KI", fontWeight = FontWeight.SemiBold)
                            Text(
                                cloudUntertitel(c),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        if (c.zugang != null) {
                            IconButton(onClick = c::kiLaden, enabled = !c.arbeitet) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Neu laden")
                            }
                        }
                    },
                )
                if (c.arbeitet || c.verbindet || c.laeuft) LinearProgressIndicator(Modifier.fillMaxWidth())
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
            if (c.zugang == null) {
                CloudErklaerung(onDatenschutz = { vm.rechtsSeiteOeffnen(RechtsSeite.DATENSCHUTZ) })
                VerbindenKarte(c, onEinfuegen = { zwischenablage.getText()?.text })
            } else {
                AbgleichKarte(c)
                KiVerbindenKarte(
                    c,
                    onKopieren = kopieren,
                    onSensibel = { an -> if (an) frage = CloudFrage.SensibelAn else c.kiSensibelSetzen(false) },
                )
                KiListeKarte(c, onTrennen = { frage = CloudFrage.KiTrennen(it) })
                KiProtokollKarte(c.kiProtokoll, laedt = c.arbeitet)
                AbschnittKarte("Weiteres eigenes Gerät", icon = Icons.Filled.Devices) {
                    Text(
                        "Auf einem zweiten Handy oder Tablet mit der Einsatz-App unter Mehr → Cloud & KI den " +
                            "Gerätelink einfügen. Dann haben beide Geräte dieselben Einsätze, Dienste und Stammdaten.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FilledTonalButton(onClick = { frage = CloudFrage.Geraetelink }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Link, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Gerätelink holen")
                    }
                }
                AbschnittKarte("Verbindung", icon = Icons.Filled.LinkOff) {
                    Aktion(
                        icon = Icons.Filled.LinkOff,
                        titel = "Dieses Handy trennen",
                        text = "Kein Abgleich mehr. Die Daten auf dem Handy und auf dem Server bleiben, KI-Assistenten auch.",
                        aktiv = !c.arbeitet,
                    ) { frage = CloudFrage.Trennen }
                    Aktion(
                        icon = Icons.Filled.DeleteForever,
                        titel = "Konto auf dem Server löschen",
                        text = "Löscht alle Daten auf dem Server und trennt alle KI-Assistenten. Die Daten auf diesem Handy bleiben.",
                        aktiv = !c.arbeitet,
                        gefahr = true,
                    ) { frage = CloudFrage.KontoLoeschen }
                }
            }
        }
    }

    when (val f = frage) {
        null -> Unit
        CloudFrage.Trennen -> BestaetigenDialog(
            titel = "Dieses Handy trennen?",
            text = "Die App gleicht dann nicht mehr ab. Deine Daten bleiben auf dem Handy und auf dem Server, " +
                "verbundene KI-Assistenten auch. Um dich später wieder mit diesem Konto zu verbinden, brauchst du " +
                "einen Gerätelink – hol ihn dir vorher, falls kein anderes Gerät mehr verbunden ist.",
            bestaetigen = "Trennen",
            onOk = {
                frage = null
                c.trennen(kontoLoeschen = false)
            },
            onAbbrechen = { frage = null },
        )
        CloudFrage.KontoLoeschen -> BestaetigenDialog(
            titel = "Konto auf dem Server löschen?",
            text = "Alle Daten auf dem Server werden gelöscht und alle KI-Assistenten getrennt. Andere Geräte mit " +
                "diesem Konto gleichen danach nicht mehr ab. Die Daten auf diesem Handy bleiben erhalten.",
            bestaetigen = "Konto löschen",
            gefaehrlich = true,
            onOk = {
                frage = null
                c.trennen(kontoLoeschen = true)
            },
            onAbbrechen = { frage = null },
        )
        CloudFrage.SensibelAn -> BestaetigenDialog(
            titel = "Patientendaten für KI freigeben?",
            text = "Dann sehen verbundene KI-Assistenten auch Geschlecht, Altersgruppe, Adresse und Notiz und können " +
                "sie ändern. Diese Angaben gehen dabei an den Anbieter des Assistenten (z. B. OpenAI oder Anthropic). " +
                "Nur freigeben, wenn das für dich und deine Organisation in Ordnung ist. Abschalten geht jederzeit.",
            bestaetigen = "Freigeben",
            gefaehrlich = true,
            onOk = {
                frage = null
                c.kiSensibelSetzen(true)
            },
            onAbbrechen = { frage = null },
        )
        is CloudFrage.KiTrennen -> BestaetigenDialog(
            titel = "„${f.v.name}“ trennen?",
            text = "Der Assistent hat danach keinen Zugriff mehr auf deine Einsätze. Zum erneuten Verbinden " +
                "brauchst du einen neuen Kopplungscode.",
            bestaetigen = "Trennen",
            gefaehrlich = true,
            onOk = {
                frage = null
                c.kiVerbindungTrennen(f.v.id)
            },
            onAbbrechen = { frage = null },
        )
        CloudFrage.Geraetelink -> {
            val link = c.geraetelink()
            if (link == null) {
                // Inzwischen getrennt: nichts mehr anzeigen.
                LaunchedEffect(Unit) { frage = null }
            } else {
                AlertDialog(
                    onDismissRequest = { frage = null },
                    icon = { Icon(Icons.Filled.Warning, contentDescription = null) },
                    title = { Text("Gerätelink") },
                    text = {
                        Text(
                            "Mit diesem Link kann ein Gerät alle deine Einsätze lesen und ändern. Nur an eigene " +
                                "Geräte geben – nicht in Gruppen-Chats teilen und nicht an andere weitergeben.",
                        )
                    },
                    confirmButton = {
                        Row {
                            TextButton(onClick = {
                                frage = null
                                teilen(Teilen(betreff = "Gerätelink für die Einsatz-App", text = link, dateien = emptyList()))
                            }) { Text("Teilen") }
                            TextButton(onClick = {
                                frage = null
                                kopieren(link, "Gerätelink kopiert – auf dem anderen Gerät einfügen")
                            }) { Text("Kopieren") }
                        }
                    },
                    dismissButton = { TextButton(onClick = { frage = null }) { Text("Abbrechen") } },
                )
            }
        }
    }
}

/** Kurzer Stand für die Titelzeile und die Karte unter „Mehr“. */
internal fun cloudUntertitel(c: CloudSteuerung): String {
    val s = c.stand
    return when {
        c.zugang == null -> "Nicht verbunden – alles bleibt auf diesem Handy"
        c.laeuft -> "Gleicht gerade ab …"
        s.fehler != null -> "Abgleich gestört – Details unter Cloud & KI"
        s.ausstehend > 0 -> if (s.ausstehend == 1) "1 Änderung wartet auf den Abgleich" else "${zahlDeutsch(s.ausstehend)} Änderungen warten auf den Abgleich"
        s.zuletzt > 0 -> "Abgeglichen: ${zeitpunktDeutsch(s.zuletzt)}"
        else -> "Verbunden"
    }
}

@Composable
private fun CloudErklaerung(onDatenschutz: () -> Unit) {
    AbschnittKarte("Was ist Cloud & KI?", icon = Icons.Filled.Cloud) {
        ErklaerZeile(
            Icons.Filled.Sync,
            "Automatischer Abgleich",
            "Einsätze, Papierkorb, Dienste, Vorlagen, Checklisten, Nachweise, Ziele, Besatzung, Stichwörter und " +
                "Auswahllisten werden mit dem " +
                "Server aus deinem Verbindungslink abgeglichen – auf all deinen Geräten gleich.",
        )
        ErklaerZeile(
            Icons.Filled.SmartToy,
            "KI-Assistenten",
            "ChatGPT oder Claude können Einsätze anlegen, ändern, suchen und auswerten – alles, was du in der App " +
                "machst. Jede Änderung einer KI steht im Protokoll.",
        )
        ErklaerZeile(
            Icons.Filled.Shield,
            "Datenschutz",
            "Gespeichert wird bei Cloudflare nur in der EU. Patientendaten (Geschlecht, Altersgruppe), Adresse und " +
                "Notiz sieht eine KI nur, wenn du es erlaubst. Profil, Einstellungen und Passwörter bleiben immer " +
                "auf dem Handy.",
        )
        ErklaerZeile(
            Icons.Filled.CloudOff,
            "Freiwillig",
            "Ohne Verbindung bleibt alles wie bisher nur auf diesem Handy.",
        )
        TextButton(onClick = onDatenschutz) {
            Icon(Icons.Filled.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Datenschutzerklärung lesen (Abschnitt 6)")
        }
    }
}

@Composable
private fun ErklaerZeile(icon: ImageVector, titel: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(titel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun VerbindenKarte(c: CloudSteuerung, onEinfuegen: () -> String?) {
    var link by rememberSaveable { mutableStateOf("") }
    AbschnittKarte("Mit dem Server verbinden", icon = Icons.Filled.Link) {
        Text(
            "Füge den Verbindungslink ein. Du bekommst ihn von der Person, die den Server eingerichtet hat. " +
                "Für ein weiteres eigenes Gerät nimmst du den Gerätelink von deinem ersten Gerät.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = link,
            onValueChange = {
                link = it
                c.verbindenFehlerAusblenden()
            },
            label = { Text("Verbindungslink") },
            placeholder = { Text("https://…#…") },
            minLines = 2,
            maxLines = 4,
            isError = c.verbindenFehler != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(onClick = { onEinfuegen()?.let { link = it.trim() } }) {
            Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Aus der Zwischenablage einfügen")
        }
        c.verbindenFehler?.let { f ->
            Text(
                f,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Button(
            onClick = { c.verbinden(link) },
            enabled = link.isNotBlank() && !c.verbindet,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (c.verbindet) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
                Text("Verbinde …")
            } else {
                Icon(Icons.Filled.Cloud, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Verbinden")
            }
        }
        Text(
            "Beim Verbinden werden die Einsätze, Dienste, Vorlagen, Checklisten, Nachweise, Ziele und Stammdaten " +
                "dieses Handys auf den Server " +
                "übertragen und mit dem zusammengeführt, was dort schon liegt.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AbgleichKarte(c: CloudSteuerung) {
    val s = c.stand
    AbschnittKarte(
        "Abgleich",
        icon = Icons.Filled.Sync,
        untertitel = s.server.removePrefix("https://").removePrefix("http://"),
    ) {
        val (icon, farbe, text) = when {
            c.laeuft -> Triple(Icons.Filled.Sync, MaterialTheme.colorScheme.primary, "Gleicht gerade ab …")
            s.fehler != null -> Triple(Icons.Filled.ErrorOutline, MaterialTheme.colorScheme.error, s.fehler)
            s.ausstehend > 0 -> Triple(
                Icons.Filled.Sync,
                MaterialTheme.colorScheme.primary,
                if (s.ausstehend == 1) "1 Änderung wartet auf den Abgleich" else "${zahlDeutsch(s.ausstehend)} Änderungen warten auf den Abgleich",
            )
            s.zuletzt > 0 -> Triple(Icons.Filled.CheckCircle, MaterialTheme.colorScheme.primary, "Alles abgeglichen")
            else -> Triple(Icons.Filled.Sync, MaterialTheme.colorScheme.primary, "Noch nicht abgeglichen")
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Icon(icon, contentDescription = null, tint = farbe, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge, color = if (s.fehler != null && !c.laeuft) farbe else MaterialTheme.colorScheme.onSurface)
        }
        if (s.zuletzt > 0) {
            Text(
                "Zuletzt abgeglichen: ${zeitpunktDeutsch(s.zuletzt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (s.abgelehnt > 0) {
            Text(
                (if (s.abgelehnt == 1) "1 Eintrag hat" else "${zahlDeutsch(s.abgelehnt)} Einträge hat") +
                    " der Server nicht angenommen (z. B. zu lang oder ungültig). Sie bleiben auf diesem Handy; " +
                    "nach einer Änderung versucht die App es erneut.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        FilledTonalButton(onClick = c::jetztAbgleichen, enabled = !c.laeuft, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Sync, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Jetzt abgleichen")
        }
        Text(
            "Abgeglichen wird automatisch nach jeder Änderung und jede Minute, solange die App offen ist.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun KiVerbindenKarte(c: CloudSteuerung, onKopieren: (String, String) -> Unit, onSensibel: (Boolean) -> Unit) {
    AbschnittKarte(
        "KI verbinden",
        icon = Icons.Filled.SmartToy,
        untertitel = "ChatGPT, Claude oder andere Assistenten mit MCP",
    ) {
        Text(
            "1. Im KI-Assistenten einen eigenen Konnektor (MCP-Server) mit dieser Adresse hinzufügen:",
            style = MaterialTheme.typography.bodyMedium,
        )
        c.mcpAdresse?.let { adresse ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SelectionContainer(Modifier.weight(1f)) {
                        Text(adresse, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                    }
                    IconButton(onClick = { onKopieren(adresse, "Adresse kopiert") }) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Adresse kopieren")
                    }
                }
            }
        }
        Text(
            "2. Beim Verbinden öffnet sich eine Seite deines Servers. Dort den Kopplungscode eingeben und " +
                "festlegen, ob die KI nur lesen oder auch ändern darf.",
            style = MaterialTheme.typography.bodyMedium,
        )
        val code = c.kiCode
        if (code == null) {
            Button(onClick = c::kiCodeAnfordern, enabled = !c.arbeitet, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Pin, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Kopplungscode anzeigen")
            }
        } else {
            val lesbar = code.code.chunked(4).joinToString(" ")
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(16.dp)) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "Kopplungscode",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        lesbar,
                        style = MaterialTheme.typography.displaySmall,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.semantics { contentDescription = "Kopplungscode ${code.code.toList().joinToString(" ")}" },
                    )
                    Text(
                        "Gilt bis ${zeitpunktDeutsch(code.gueltigBis).substringAfter(", ")} Uhr und nur einmal. " +
                            "Die App meldet sich, sobald die KI verbunden ist.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Row {
                        TextButton(onClick = { onKopieren(code.code, "Code kopiert") }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kopieren")
                        }
                        TextButton(onClick = c::kiCodeAusblenden) { Text("Ausblenden") }
                    }
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        val sensibel = c.konto?.kiSensibel
        Zeile(
            onClick = if (sensibel != null) ({ onSensibel(!sensibel) }) else null,
            aktiv = sensibel != null && !c.arbeitet,
            links = { Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            rechts = {
                Switch(
                    checked = sensibel == true,
                    onCheckedChange = onSensibel,
                    enabled = sensibel != null && !c.arbeitet,
                )
            },
        ) {
            Text("Patientendaten, Adresse und Notiz freigeben", style = MaterialTheme.typography.bodyLarge)
            Text(
                when (sensibel) {
                    null -> "Wird geladen …"
                    true -> "An: Die KI sieht und ändert auch Geschlecht, Altersgruppe, Adresse und Notiz."
                    false -> "Aus (empfohlen): Die KI sieht Geschlecht, Altersgruppe, Adresse und Notiz nicht."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun KiListeKarte(c: CloudSteuerung, onTrennen: (KiVerbindung) -> Unit) {
    val liste = c.kiVerbindungen
    AbschnittKarte(
        "Verbundene KI-Assistenten",
        icon = Icons.Filled.Hub,
        untertitel = when {
            liste == null -> null
            liste.isEmpty() -> "Keine"
            liste.size == 1 -> "1 Verbindung"
            else -> "${liste.size} Verbindungen"
        },
    ) {
        when {
            liste == null -> Text(
                if (c.arbeitet) "Wird geladen …" else "Konnte nicht geladen werden – oben rechts auf „Neu laden“ tippen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            liste.isEmpty() -> Text(
                "Noch keine KI verbunden.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> Column {
                liste.forEachIndexed { i, v ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Zeile(
                        onClick = null,
                        rechts = {
                            TextButton(onClick = { onTrennen(v) }, enabled = !c.arbeitet) {
                                Text("Trennen", color = MaterialTheme.colorScheme.error)
                            }
                        },
                    ) {
                        Text(v.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            (if (v.schreiben) "Darf lesen und ändern" else "Darf nur lesen") +
                                " · seit ${zeitpunktDeutsch(v.erstellt).substringBefore(",")}" +
                                (v.ablauf?.let { " · bis ${zeitpunktDeutsch(it).substringBefore(",")}" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KiProtokollKarte(protokoll: List<KiEintrag>?, laedt: Boolean) {
    var alle by rememberSaveable { mutableStateOf(false) }
    AbschnittKarte("KI-Protokoll", icon = Icons.Filled.History, untertitel = "Was eine KI geändert hat") {
        when {
            protokoll == null -> Text(
                if (laedt) "Wird geladen …" else "Noch nicht geladen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            protokoll.isEmpty() -> Text(
                "Noch keine Änderungen durch eine KI.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> {
                val sichtbar = if (alle) protokoll else protokoll.take(PROTOKOLL_ANFANG)
                sichtbar.forEachIndexed { i, e ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "${zeitpunktDeutsch(e.zeit)} · ${e.ki}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(e.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (protokoll.size > PROTOKOLL_ANFANG) {
                    TextButton(onClick = { alle = !alle }) {
                        Text(if (alle) "Weniger anzeigen" else "Alle ${zahlDeutsch(protokoll.size)} Einträge anzeigen")
                    }
                }
            }
        }
    }
}

/** So viele Protokolleinträge sind zuerst zu sehen. */
private const val PROTOKOLL_ANFANG = 8
