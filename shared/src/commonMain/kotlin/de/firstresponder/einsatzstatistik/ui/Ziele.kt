package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.Ziele
import de.firstresponder.einsatzstatistik.logik.ZielStand

/** Ring, der sich bis [anteil] füllt; in der Mitte steht [inhalt]. */
@Composable
fun Fortschrittsring(anteil: Float, modifier: Modifier = Modifier, groesse: Dp = 104.dp, inhalt: @Composable () -> Unit) {
    val voll = MaterialTheme.colorScheme.primary
    val leer = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.size(groesse), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val dicke = size.minDimension * 0.1f
            val rand = Offset(dicke / 2, dicke / 2)
            val flaeche = Size(size.width - dicke, size.height - dicke)
            drawArc(leer, 0f, 360f, useCenter = false, topLeft = rand, size = flaeche, style = Stroke(dicke))
            if (anteil > 0f) {
                drawArc(voll, -90f, 360f * anteil.coerceIn(0f, 1f), useCenter = false, topLeft = rand, size = flaeche, style = Stroke(dicke, cap = StrokeCap.Round))
            }
        }
        inhalt()
    }
}

/** Karte „Eigene Ziele“ mit einem Ring je Ziel; ohne Ziele nur der Knopf zum Festlegen. */
@Composable
fun ZieleKarte(staende: List<ZielStand>, onAendern: () -> Unit) {
    AbschnittKarte(
        "Eigene Ziele",
        icon = Icons.Filled.Flag,
        aktion = if (staende.isEmpty()) null else ({ TextButton(onClick = onAendern) { Text("Ändern") } }),
    ) {
        if (staende.isEmpty()) {
            Text(
                "Zum Beispiel 40 Dienststunden im Monat – der Ring zeigt, wie weit du bist.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onAendern, modifier = Modifier.fillMaxWidth()) { Text("Ziel festlegen") }
        } else {
            staende.chunked(2).forEach { zeile ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    zeile.forEach { ZielRing(it, Modifier.weight(1f)) }
                    if (zeile.size == 1 && staende.size > 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ZielRing(z: ZielStand, modifier: Modifier) {
    Column(
        modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Fortschrittsring(z.anteil) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (z.geschafft) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                Text(z.istText, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("von ${z.ziel}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("${z.titel} ${z.zeitraum}", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Text(
            z.rest,
            style = MaterialTheme.typography.bodySmall,
            color = if (z.geschafft) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/** Ziele eintragen; leere Felder heißen „kein Ziel“. */
@Composable
fun ZieleDialog(ziele: Ziele, onOk: (Ziele) -> Unit, onAbbrechen: () -> Unit) {
    fun anfang(n: Int) = if (n > 0) n.toString() else ""
    var stundenMonat by rememberSaveable { mutableStateOf(anfang(ziele.stundenMonat)) }
    var einsaetzeMonat by rememberSaveable { mutableStateOf(anfang(ziele.einsaetzeMonat)) }
    var stundenJahr by rememberSaveable { mutableStateOf(anfang(ziele.stundenJahr)) }
    var einsaetzeJahr by rememberSaveable { mutableStateOf(anfang(ziele.einsaetzeJahr)) }
    fun zahl(s: String) = (s.toIntOrNull() ?: 0).coerceIn(0, Ziele.HOECHSTENS)
    AlertDialog(
        onDismissRequest = onAbbrechen,
        title = { Text("Eigene Ziele") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Leer lassen, was du nicht brauchst. Die Dienststunden zählt die App aus „Dienste & Stunden“.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                ZielFeld("Dienststunden im Monat", stundenMonat) { stundenMonat = it }
                ZielFeld("Einsätze im Monat", einsaetzeMonat) { einsaetzeMonat = it }
                ZielFeld("Dienststunden im Jahr", stundenJahr) { stundenJahr = it }
                ZielFeld("Einsätze im Jahr", einsaetzeJahr) { einsaetzeJahr = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onOk(Ziele(zahl(stundenMonat), zahl(einsaetzeMonat), zahl(stundenJahr), zahl(einsaetzeJahr))) }) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = onAbbrechen) { Text("Abbrechen") } },
    )
}

@Composable
private fun ZielFeld(label: String, wert: String, onWert: (String) -> Unit) {
    OutlinedTextField(
        value = wert,
        onValueChange = { neu -> onWert(neu.filter { it in '0'..'9' }.take(4)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
    )
}
