package de.firstresponder.einsatzstatistik.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.Einsatz
import de.firstresponder.einsatzstatistik.data.NEUIGKEITEN
import de.firstresponder.einsatzstatistik.logik.datumWert
import de.firstresponder.einsatzstatistik.logik.gesamtMin
import de.firstresponder.einsatzstatistik.logik.zeitAus
import de.firstresponder.einsatzstatistik.update.VerfuegbaresUpdate
import kotlinx.coroutines.delay
import de.firstresponder.einsatzstatistik.logik.jetztMillis
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** Karte über der Einsatzliste, solange ein Einsatz im Hintergrund läuft. */
@Composable
fun LaufenderEinsatzKarte(e: Einsatz, onFortsetzen: () -> Unit, modifier: Modifier = Modifier) {
    val jetzt by produceState(jetztMillis(), e.datum, e.alarmzeit) {
        while (true) {
            value = jetztMillis()
            delay(15_000)
        }
    }
    val beginn = e.datumWert()?.let { d ->
        zeitAus(e.alarmzeit)?.let { LocalDateTime(d, it).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds() }
    }
    val minuten = beginn?.let { (jetzt - it) / 60_000 }?.takeIf { it >= 0 }
    val beendet = e.ende.isNotBlank()
    val fahrzeug = e.eigenesFahrzeug.ifBlank { null }
    val vordergrund = MaterialTheme.colorScheme.onPrimaryContainer
    Card(
        onClick = onFortsetzen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (beendet) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = vordergrund, modifier = Modifier.size(22.dp))
            } else {
                PulsPunkt(MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                val thema = e.stichwort.ifBlank { e.alarmierung }
                Text(
                    if (beendet) "Einsatz beendet – noch speichern" else "Einsatz läuft" + (if (thema.isNotBlank()) " · $thema" else ""),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = vordergrund,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val teile = if (beendet) {
                    listOfNotNull("${e.alarmzeit}–${e.ende}", e.gesamtMin()?.let { "$it min" }, fahrzeug)
                } else {
                    listOfNotNull(e.alarmzeit.ifBlank { null }?.let { "seit $it" }, minuten?.let { "$it min" }, fahrzeug)
                }
                Text(
                    teile.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = vordergrund.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Fortsetzen", tint = vordergrund)
        }
    }
}

/** Roter Punkt mit sich ausbreitendem Ring – "läuft gerade". */
@Composable
fun PulsPunkt(farbe: Color) {
    val puls = rememberInfiniteTransition(label = "Puls")
    val ring by puls.animateFloat(
        initialValue = 1f,
        targetValue = 2.4f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "Ring",
    )
    val sichtbar by puls.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "RingSichtbar",
    )
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(10.dp)
                .graphicsLayer {
                    scaleX = ring
                    scaleY = ring
                    alpha = sichtbar
                }
                .background(farbe, CircleShape),
        )
        Box(
            Modifier
                .size(10.dp)
                .background(farbe, CircleShape),
        )
    }
}

/**
 * Hinweis über der Einsatzliste, wenn eine neue Version bereitsteht ([titel] und [text] je nach Stand).
 * [laedt]: mit Balken, der zeigt, wie weit sie geladen ist ([anteil] 0..1, null = noch keine Verbindung).
 */
@Composable
fun UpdateBanner(
    titel: String,
    text: String,
    onAnsehen: () -> Unit,
    onSpaeter: () -> Unit,
    modifier: Modifier = Modifier,
    laedt: Boolean = false,
    anteil: Float? = null,
) {
    val vordergrund = MaterialTheme.colorScheme.onTertiaryContainer
    Card(
        onClick = onAnsehen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = vordergrund)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    titel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = vordergrund,
                )
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = vordergrund.copy(alpha = 0.8f),
                )
                if (laedt) Balken(anteil, vordergrund, Modifier.padding(top = 8.dp, bottom = 2.dp), hoehe = 10.dp)
            }
            IconButton(onClick = onSpaeter) {
                Icon(Icons.Filled.Close, contentDescription = "Später", tint = vordergrund)
            }
        }
    }
}

/**
 * Neue Version gefunden: Neuerungen ansehen und „Aktualisieren“. [bereit]: Sie ist schon geladen
 * und wird mit „Jetzt installieren“ installiert.
 */
@Composable
fun UpdateDialog(
    u: VerfuegbaresUpdate,
    direkt: Boolean,
    system: String,
    onAktualisieren: () -> Unit,
    onSchliessen: () -> Unit,
    bereit: Boolean = false,
) {
    val uri = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onSchliessen,
        icon = { Icon(Icons.Filled.SystemUpdate, contentDescription = null) },
        title = { Text(if (bereit) "Version ${u.version} ist bereit" else "Version ${u.version} ist da") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Neuerungen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                UpdateNeuerungen(u.hinweise)
                Text(
                    updateHinweis(direkt, system),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (direkt) {
                    onAktualisieren()
                } else {
                    runCatching { uri.openUri(u.seite) }
                    onSchliessen()
                }
            }) { Text(if (direkt && bereit) "Jetzt installieren" else "Aktualisieren") }
        },
        dismissButton = { TextButton(onClick = onSchliessen) { Text("Später") } },
    )
}

/** Was nach „Aktualisieren“ passiert – je nach Gerät. [vonSelbst]: Das Update kommt ohnehin beim Verlassen der App. */
fun updateHinweis(direkt: Boolean, system: String, vonSelbst: Boolean = false): String = when {
    direkt && vonSelbst -> "Du musst nichts tun. Wer nicht warten will: „Jetzt installieren“ – Android fragt dann " +
        "kurz nach. Deine Einsätze bleiben erhalten."
    direkt -> "Android fragt kurz nach – einmal „Aktualisieren“ tippen (beim ersten Mal auch „Apps installieren“ " +
        "erlauben). Deine Einsätze bleiben erhalten."
    system == "ios" -> "Die Download-Seite öffnet sich. Die neue Datei wie beim ersten Mal mit Sideloadly auf " +
        "das iPhone bringen – deine Einsätze bleiben erhalten."
    else -> "Die Download-Seite öffnet sich im Browser. Die neue Datei laden und antippen – deine Einsätze " +
        "bleiben erhalten."
}

/**
 * Die Neuerungen einer gefundenen Version (aus den Release-Notizen): Aufzählungen mit Punkt,
 * sonstige Zeilen als Text. Lange Listen lassen sich aufklappen.
 */
@Composable
fun UpdateNeuerungen(text: String, farbe: Color = Color.Unspecified, maxZeilen: Int = 10) {
    val zeilen = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (zeilen.isEmpty()) {
        Text("Zu dieser Version gibt es keine Beschreibung.", style = MaterialTheme.typography.bodyMedium, color = farbe)
        return
    }
    var alle by rememberSaveable { mutableStateOf(false) }
    val sichtbar = if (alle || zeilen.size <= maxZeilen) zeilen else zeilen.take(maxZeilen - 1)
    val punktFarbe = if (farbe == Color.Unspecified) MaterialTheme.colorScheme.primary else farbe
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        sichtbar.forEach { z ->
            if (z.startsWith("•")) {
                Row {
                    Text("•", style = MaterialTheme.typography.bodyMedium, color = punktFarbe)
                    Spacer(Modifier.width(10.dp))
                    Text(z.removePrefix("•").trim(), style = MaterialTheme.typography.bodyMedium, color = farbe)
                }
            } else {
                Text(z, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = farbe)
            }
        }
        if (sichtbar.size < zeilen.size) {
            TextButton(onClick = { alle = true }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                Text("Alle Neuerungen anzeigen")
            }
        }
    }
}

/** "Was ist neu" nach einem Update. [zusatz]: weiterer Knopf, z. B. „Updates erlauben“. */
@Composable
fun NeuigkeitenDialog(version: String, onOk: () -> Unit, zusatz: Pair<String, () -> Unit>? = null) {
    AlertDialog(
        onDismissRequest = onOk,
        icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null) },
        title = { Text("Neu in Version ${aktuelleNeuigkeit(version).version}") },
        text = { NeuigkeitenInhalt(version) },
        confirmButton = { TextButton(onClick = onOk) { Text("Alles klar") } },
        dismissButton = zusatz?.let { (titel, aktion) -> { TextButton(onClick = aktion) { Text(titel) } } },
    )
}

fun aktuelleNeuigkeit(version: String) =
    NEUIGKEITEN.firstOrNull { it.version == version.substringBefore('-') } ?: NEUIGKEITEN.first()

@Composable
fun NeuigkeitenInhalt(version: String, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        aktuelleNeuigkeit(version).punkte.forEach { p ->
            Row {
                Text("•", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(p, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun LaufendHinweisDialog(onZumEinsatz: () -> Unit, onSchliessen: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSchliessen,
        title = { Text("Es läuft noch ein Einsatz") },
        text = {
            Text(
                "Bitte den laufenden Einsatz zuerst speichern oder verwerfen. " +
                    "Danach lassen sich andere Einsätze wieder öffnen.",
            )
        },
        confirmButton = { TextButton(onClick = onZumEinsatz) { Text("Zum laufenden Einsatz") } },
        dismissButton = { TextButton(onClick = onSchliessen) { Text("Schließen") } },
    )
}
