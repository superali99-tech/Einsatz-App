package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.logik.SprachErkennung
import de.firstresponder.einsatzstatistik.plattform.rememberSpracheingabe

/**
 * „Einsatz per Sprache“: sprechen (oder diktieren), sehen, was verstanden wurde, übernehmen. Mehrmals
 * sprechen hängt an – so lässt sich etwas ergänzen. Der Text selbst wird nicht gespeichert.
 */
@Composable
fun SpracheDialog(
    einsatzOffen: Boolean,
    beispiel: String,
    erkennen: (String) -> SprachErkennung,
    onUebernehmen: (String) -> Unit,
    onAbbrechen: () -> Unit,
    vorbelegt: String = "",
) {
    var text by rememberSaveable { mutableStateOf(vorbelegt) }
    val sprechen = rememberSpracheingabe("z. B. " + beispiel.split(", ").take(3).joinToString(", ")) { t ->
        text = (if (text.isBlank()) t else "${text.trimEnd().trimEnd(',')}, $t").take(MAX_SPRACHTEXT)
    }
    val erkannt = remember(text) { if (text.isBlank()) null else erkennen(text) }
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text("Einsatz per Sprache") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Sag zum Beispiel:", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "„$beispiel“",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (sprechen != null) {
                    FilledTonalButton(
                        onClick = sprechen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                    ) {
                        Icon(Icons.Filled.Mic, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (text.isBlank()) "Sprechen" else "Weiter sprechen")
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_SPRACHTEXT) },
                    label = { Text("Gesprochener Text") },
                    supportingText = {
                        Text(if (sprechen == null) "Tippe ins Feld und dann auf das Mikrofon der Tastatur." else "Hier kannst du etwas verbessern.")
                    },
                    minLines = 2,
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite },
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val farbe = MaterialTheme.colorScheme.onSecondaryContainer
                        Text(
                            if (erkannt == null || erkannt.leer) "Noch nichts erkannt" else "Erkannt",
                            style = MaterialTheme.typography.labelLarge,
                            color = farbe,
                        )
                        erkannt?.zeilen?.forEach { (titel, wert) ->
                            Row {
                                Text(titel, style = MaterialTheme.typography.bodyMedium, color = farbe, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    wert,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = farbe,
                                    modifier = Modifier.weight(1.2f),
                                )
                            }
                        }
                    }
                }
                Text(
                    "Fahrzeuge, Orte, Stichwörter und Namen werden erkannt, wenn sie in deinen Stammdaten stehen. Bitte keine Patientennamen sprechen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onUebernehmen(text) }, enabled = erkannt != null && !erkannt.leer) {
                Text(if (einsatzOffen) "Einsatz ergänzen" else "Einsatz ausfüllen")
            }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

private const val MAX_SPRACHTEXT = 2000
