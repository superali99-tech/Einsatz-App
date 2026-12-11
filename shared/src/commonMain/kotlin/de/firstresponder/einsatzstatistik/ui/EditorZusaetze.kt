package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.GpsStand
import de.firstresponder.einsatzstatistik.data.gleichWie
import de.firstresponder.einsatzstatistik.logik.aufzaehlung
import de.firstresponder.einsatzstatistik.logik.gpsKilometer
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch

/** Höchstlänge der Notiz zu einem Einsatz. */
internal const val NOTIZ_MAX = 1000

/** Notiz zum Einsatz: Besonderheiten – ausdrücklich ohne Patientennamen. */
@Composable
internal fun NotizFeld(wert: String, onAendern: (String) -> Unit) {
    OutlinedTextField(
        value = wert,
        onValueChange = { onAendern(it.take(NOTIZ_MAX)) },
        label = { Text("Notiz (optional)") },
        placeholder = { Text("z. B. Besonderheiten, Material, Übergabe") },
        supportingText = {
            Row {
                Text("Keine Patientennamen oder Geburtsdaten.", modifier = Modifier.weight(1f))
                if (wert.length > NOTIZ_MAX - 200) Text("${wert.length}/$NOTIZ_MAX")
            }
        },
        minLines = 3,
        maxLines = 8,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Hinweis oben im Formular: Welche wichtigen Angaben noch fehlen. */
@Composable
internal fun FehltHinweis(fehlt: List<String>) {
    val farbe = MaterialTheme.colorScheme.onTertiaryContainer
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.PendingActions, contentDescription = null, tint = farbe)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Noch offen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = farbe)
                Text(aufzaehlung(fehlt), style = MaterialTheme.typography.bodyMedium, color = farbe)
            }
        }
    }
}

/**
 * GPS-Zeile unter den Kilometern: misst gerade („3,2 km bis jetzt“) oder zeigt das Ergebnis mit
 * Knöpfen zum Übernehmen, wo es von den eingetragenen Werten abweicht.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GpsHinweis(
    e: Einsatz,
    gps: GpsStand?,
    misstGerade: Boolean,
    erlaubnisFehlt: Boolean,
    onErlauben: () -> Unit,
    onUebernehmen: (kilometer: Boolean, ort: Boolean, adresse: Boolean) -> Unit,
) {
    val fertig = gps?.fertig == true
    if (!fertig && !misstGerade) return
    if (!fertig && erlaubnisFehlt) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.LocationSearching,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "GPS ist an, aber der Standort ist nicht erlaubt.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onErlauben) { Text("Erlauben") }
        }
        return
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (fertig) Icons.Filled.GpsFixed else Icons.Filled.LocationSearching,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                val km = zahlDeutsch((gps?.meter ?: 0.0) / 1000.0, 1)
                Text(
                    when {
                        fertig -> "Per GPS gemessen: $km km"
                        e.status3.isBlank() -> "GPS misst ab Status 3 die Strecke bis Status 4"
                        else -> "GPS misst die Anfahrt: $km km bis jetzt"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (fertig && gps != null) {
                if (gps.ort.isNotBlank()) GpsZeile("Ort laut GPS: ${gps.ort}")
                if (gps.adresse.isNotBlank()) GpsZeile("Adresse laut GPS: ${gps.adresse}")
                val kmNeu = gpsKilometer(gps.meter)
                val kmAnders = kmNeu != null && e.kilometer != kmNeu
                val ortAnders = gps.ort.isNotBlank() && !e.ort.gleichWie(gps.ort)
                val adresseAnders = gps.adresse.isNotBlank() && !e.adresse.gleichWie(gps.adresse)
                if (kmAnders || ortAnders || adresseAnders) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (kmAnders) TextButton(onClick = { onUebernehmen(true, false, false) }) { Text("km übernehmen") }
                        if (ortAnders) TextButton(onClick = { onUebernehmen(false, true, false) }) { Text("Ort übernehmen") }
                        if (adresseAnders) TextButton(onClick = { onUebernehmen(false, false, true) }) { Text("Adresse übernehmen") }
                    }
                }
            }
        }
    }
}

@Composable
private fun GpsZeile(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 26.dp),
    )
}
