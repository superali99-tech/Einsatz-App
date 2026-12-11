package de.firstresponder.einsatzstatistik.ui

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
import androidx.compose.material.icons.filled.Check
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
import de.firstresponder.einsatzstatistik.Schriftgroesse
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.data.PAPIERKORB_TAGE
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch

/** Hell/Dunkel, Akzentfarbe und Schriftgröße. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DarstellungKarte(vm: AppViewModel) {
    AbschnittKarte("Darstellung", icon = Icons.Filled.Palette) {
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
        Text("Farbe", style = MaterialTheme.typography.titleSmall)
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text("  Schriftgröße", style = MaterialTheme.typography.titleSmall)
        }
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
            "Zusätzlich zur Schriftgröße des Handys – hilft im Einsatz und bei wenig Licht.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
