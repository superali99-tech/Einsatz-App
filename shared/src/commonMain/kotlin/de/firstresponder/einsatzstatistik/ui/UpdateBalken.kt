package de.firstresponder.einsatzstatistik.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.AppViewModel
import de.firstresponder.einsatzstatistik.update.Ladeanzeige
import de.firstresponder.einsatzstatistik.update.UpdateSchritt
import de.firstresponder.einsatzstatistik.update.ladeanzeige

/** Nur der Balken: dick, rund und ruhig – er wächst gleichmäßig, statt zu springen. */
@Composable
internal fun Balken(anteil: Float?, farbe: Color, modifier: Modifier = Modifier, hoehe: Dp = 14.dp) {
    val form = CircleShape
    if (anteil == null) {
        LinearProgressIndicator(
            modifier
                .fillMaxWidth()
                .height(hoehe)
                .clip(form),
            color = farbe,
            trackColor = farbe.copy(alpha = 0.18f),
        )
        return
    }
    val breite by animateFloatAsState(anteil.coerceIn(0f, 1f), tween(450, easing = FastOutSlowInEasing), label = "Update")
    Box(
        modifier
            .fillMaxWidth()
            .height(hoehe)
            .clip(form)
            .background(farbe.copy(alpha = 0.18f))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(anteil.coerceIn(0f, 1f), 0f..1f) },
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(breite)
                .clip(form)
                .background(farbe),
        )
    }
}

/** Großer Update-Balken: Prozent, geladene MB, Restzeit und die drei Schritte. */
@Composable
fun UpdateBalken(a: Ladeanzeige, modifier: Modifier = Modifier, farbe: Color = MaterialTheme.colorScheme.primary) {
    val text = LocalContentColor.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(a.titel, style = MaterialTheme.typography.titleSmall, color = text, modifier = Modifier.weight(1f))
            if (a.anteil != null) {
                Text(a.prozent, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = text)
            }
        }
        Balken(a.anteil, farbe)
        if (a.detail.isNotEmpty()) {
            Text(a.detail, style = MaterialTheme.typography.bodySmall, color = text.copy(alpha = 0.8f))
        }
        Schritte(a.schritt, farbe, text)
    }
}

/** „Laden – Prüfen – Installieren“ mit Haken bei dem, was fertig ist. */
@Composable
private fun Schritte(jetzt: UpdateSchritt, farbe: Color, text: Color) {
    Row(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        UpdateSchritt.entries.forEach { s ->
            val fertig = s < jetzt
            val aktiv = s == jetzt
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .size(20.dp)
                        .background(if (fertig || aktiv) farbe else farbe.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    val vorn = if (fertig || aktiv) kontrast(farbe) else text.copy(alpha = 0.7f)
                    if (fertig) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = vorn, modifier = Modifier.size(14.dp))
                    } else {
                        Text("${s.ordinal + 1}", style = MaterialTheme.typography.labelSmall, color = vorn)
                    }
                }
                Text(
                    s.titel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (aktiv) FontWeight.Bold else null,
                    color = if (aktiv) text else text.copy(alpha = 0.7f),
                )
            }
        }
    }
}

/** Schwarz oder Weiß – was auf [farbe] besser zu lesen ist. */
internal fun kontrast(farbe: Color): Color = if (farbe.luminance() > 0.4f) Color(0xFF0B0B0B) else Color.White

/** Der Stand des Ladens aus dem ViewModel. */
internal fun ladeanzeige(vm: AppViewModel): Ladeanzeige =
    ladeanzeige(vm.updateFortschritt, vm.update?.groesse, vm.updateRestSekunden)

/** Zeigt nach „Aktualisieren“, wie die neue Version lädt – oder warum es nicht geklappt hat. */
@Composable
internal fun UpdateLadeDialog(vm: AppViewModel) {
    val u = vm.update ?: return
    val fehler = vm.updateFehler.takeIf { !vm.updateLaedt }
    AlertDialog(
        onDismissRequest = vm::updateBalkenSchliessen,
        icon = { Icon(if (fehler == null) Icons.Filled.SystemUpdate else Icons.Filled.ErrorOutline, contentDescription = null) },
        title = { Text(if (fehler == null) "Update auf ${u.version}" else "Das hat nicht geklappt") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (fehler != null) {
                    Text(fehler, style = MaterialTheme.typography.bodyMedium)
                } else {
                    UpdateBalken(ladeanzeige(vm))
                    Text(
                        "Du kannst die App dabei weiter benutzen. Deine Einsätze bleiben erhalten.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            if (fehler != null) {
                TextButton(onClick = vm::aktualisieren) { Text("Nochmal versuchen") }
            } else {
                TextButton(onClick = vm::updateBalkenSchliessen) { Text("Im Hintergrund weiter") }
            }
        },
        dismissButton = if (fehler != null) ({ TextButton(onClick = vm::updateBalkenSchliessen) { Text("Schließen") } }) else null,
    )
}
