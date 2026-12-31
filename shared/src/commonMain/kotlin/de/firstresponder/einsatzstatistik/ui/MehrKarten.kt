package de.firstresponder.einsatzstatistik.ui

import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.Akzent
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.Darstellung
import de.firstresponder.einsatzstatistik.Nachtmodus
import de.firstresponder.einsatzstatistik.Schriftgroesse
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.PAPIERKORB_TAGE
import de.firstresponder.einsatzstatistik.logik.NEUJAHR_BIS_TAG
import de.firstresponder.einsatzstatistik.logik.alsText
import de.firstresponder.einsatzstatistik.logik.heute
import de.firstresponder.einsatzstatistik.logik.neujahr
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.logik.zeitAus

/** Hell/Dunkel, Nachtdienst-Modus und Neujahrs-Design. */
@Composable
internal fun HellDunkelKarte(vm: AppViewModel) {
    AbschnittKarte("Hell & dunkel", icon = Icons.Filled.DarkMode) {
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
        Text(
            "Dunkel entspricht den Farben der Excel-Vorlage. „System“ folgt der Einstellung des Handys.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NachtdienstWahl(vm)
        val heute = heute()
        neujahr(heute)?.let { jahr ->
            SchalterZeile(
                icon = Icons.Filled.Celebration,
                titel = "Neujahrs-Design $jahr",
                text = "Nachtblau und Gold mit Feuerwerk. Endet von selbst am $NEUJAHR_BIS_TAG. Januar. " +
                    "Solange es an ist, gelten seine Farben statt der Farbe unten.",
                an = vm.festlichAktiv(heute),
                onAendern = { vm.festlichSetzen(it, heute) },
            )
        }
    }
}

/** Akzentfarbe und bunte Einsatz-Karten. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FarbeKarte(vm: AppViewModel) {
    AbschnittKarte("Farbe", icon = Icons.Filled.Palette) {
        val dunkel = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Akzent.entries.forEach { a ->
                val gewaehlt = vm.akzent == a
                val farbe = akzentVorschau(a, dunkel)
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .selectable(selected = gewaehlt, role = Role.RadioButton, onClick = { vm.akzentSetzen(a) })
                        .semantics { contentDescription = a.titel },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .background(farbe, CircleShape)
                            .then(
                                if (gewaehlt) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (gewaehlt) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                tint = if (farbe.luminance() > 0.4f) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
        Text(
            "Ändert die Farbe von Knöpfen und Hervorhebungen. Diagramme bleiben gleich, damit sie gut lesbar sind.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SchalterZeile(
            icon = Icons.Filled.ColorLens,
            titel = "Bunte Einsatz-Karten",
            text = "Jede Einsatzart hat in der Liste ihre eigene Farbe und ihr eigenes Symbol.",
            an = vm.bunteKarten,
            onAendern = vm::bunteKartenSetzen,
        )
    }
}

/** Schriftgröße und große Knöpfe. */
@Composable
internal fun GroesseKarte(vm: AppViewModel) {
    AbschnittKarte("Schrift & Knöpfe", icon = Icons.Filled.FormatSize) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val alle = Schriftgroesse.entries
            alle.forEachIndexed { i, s ->
                SegmentedButton(
                    selected = vm.schrift == s,
                    onClick = { vm.schriftSetzen(s) },
                    shape = SegmentedButtonDefaults.itemShape(i, alle.size),
                    label = { Text(s.titel, maxLines = 1) },
                )
            }
        }
        Text(
            "Schriftgröße zusätzlich zu der des Handys – hilft im Einsatz und bei wenig Licht.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SchalterZeile(
            icon = Icons.Filled.TouchApp,
            titel = "Große Knöpfe",
            text = "Größere Tippflächen und die wichtigsten Knöpfe unten über die ganze Breite – gut mit einer Hand oder mit Handschuhen.",
            an = vm.grosseKnoepfe,
            onAendern = vm::grosseKnoepfeSetzen,
        )
    }
}

/** Nachtdienst-Modus: aus, automatisch in einem Zeitraum oder immer an. */
@Composable
private fun NachtdienstWahl(vm: AppViewModel) {
    var zeitFuer by remember { mutableStateOf<Boolean?>(null) } // true = Beginn, false = Ende
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text("  Nachtdienst-Modus", style = MaterialTheme.typography.titleSmall)
    }
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        val alle = Nachtmodus.entries
        alle.forEachIndexed { i, n ->
            SegmentedButton(
                selected = vm.nachtmodus == n,
                onClick = { vm.nachtmodusSetzen(n) },
                shape = SegmentedButtonDefaults.itemShape(i, alle.size),
                label = { Text(n.titel, maxLines = 1) },
            )
        }
    }
    if (vm.nachtmodus == Nachtmodus.AUTO) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            KlickFeld(label = "Von", wert = vm.nachtVon, onClick = { zeitFuer = true }, modifier = Modifier.weight(1f))
            KlickFeld(label = "Bis", wert = vm.nachtBis, onClick = { zeitFuer = false }, modifier = Modifier.weight(1f))
        }
    }
    Text(
        if (vm.nachtmodus == Nachtmodus.AUTO && vm.nachtVon == vm.nachtBis) {
            "Beginn und Ende sind gleich – so schaltet er sich nie ein."
        } else {
            "Ganz schwarz mit gedämpftem Rot, damit das Handy nachts nicht blendet."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    zeitFuer?.let { beginn ->
        ZeitDialog(
            titel = if (beginn) "Nachtdienst-Modus ab" else "Nachtdienst-Modus bis",
            initial = zeitAus(if (beginn) vm.nachtVon else vm.nachtBis),
            onOk = {
                if (beginn) vm.nachtZeitSetzen(von = it.alsText()) else vm.nachtZeitSetzen(bis = it.alsText())
                zeitFuer = null
            },
            onAbbrechen = { zeitFuer = null },
        )
    }
}

/** Daten-Check und Papierkorb. */
@Composable
internal fun DatenPflegeKarte(vm: AppViewModel, daten: AppDaten) {
    AbschnittKarte("Daten pflegen") {
        Aktion(
            icon = Icons.AutoMirrored.Filled.FactCheck,
            titel = "Daten-Check",
            text = "Findet doppelte Einsätze, Tippfehler bei Zeiten, fehlende Angaben und unterschiedliche Schreibweisen – " +
                "und behebt sie mit einem Tipp.",
            aktiv = daten.einsaetze.isNotEmpty(),
        ) { vm.datenCheckOeffnen() }
        val n = daten.papierkorb.size
        Aktion(
            icon = Icons.Filled.RestoreFromTrash,
            titel = if (n == 0) "Papierkorb" else "Papierkorb (${zahlDeutsch(n)})",
            text = "Gelöschte Einsätze bleiben $PAPIERKORB_TAGE Tage und lassen sich zurückholen.",
            aktiv = true,
        ) { vm.papierkorbOeffnen() }
    }
}

/** Schalter „Backup mit Passwort“ samt Dialogen (für die Karte „Daten sichern“). */
@Composable
internal fun BackupPasswortZeilen(vm: AppViewModel) {
    var dialog by remember { mutableStateOf<Boolean?>(null) } // false = einschalten, true = ändern
    SchalterZeile(
        icon = Icons.Filled.Lock,
        titel = "Backup mit Passwort",
        text = if (vm.backupPasswortAn) {
            "An: Backups und automatische Sicherung sind mit AES-256 verschlüsselt – ohne Passwort nicht zu öffnen."
        } else {
            "Aus: Backups sind lesbar für jeden, der die Datei hat. Einschalten für Cloud oder PC empfohlen."
        },
        an = vm.backupPasswortAn,
        onAendern = { an -> if (an) dialog = false else vm.backupPasswortAus() },
    )
    if (vm.backupPasswortAn) {
        Aktion(
            icon = Icons.Filled.Key,
            titel = "Passwort ändern",
            text = "Gilt für neue Backups. Ältere Backups öffnen weiter mit dem alten Passwort.",
            aktiv = !vm.arbeitet,
        ) { dialog = true }
    }
    dialog?.let { aendern ->
        BackupPasswortDialog(
            aendern = aendern,
            onOk = { pw, wdh -> vm.backupPasswortSetzen(pw, wdh).also { if (it == null) dialog = null } },
            onAbbrechen = { dialog = null },
        )
    }
}
