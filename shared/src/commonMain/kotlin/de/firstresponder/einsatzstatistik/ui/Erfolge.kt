package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.data.AppDaten
import de.firstresponder.einsatzstatistik.logik.Erfolg
import de.firstresponder.einsatzstatistik.logik.ErfolgArt
import de.firstresponder.einsatzstatistik.logik.alsDeutsch
import de.firstresponder.einsatzstatistik.logik.erfolge
import de.firstresponder.einsatzstatistik.logik.jetztLokal
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import de.firstresponder.einsatzstatistik.plattform.ZurueckTaste
import kotlinx.datetime.LocalDateTime

private val ErfolgArt.icon: ImageVector
    get() = when (this) {
        ErfolgArt.EINSAETZE -> Icons.Filled.EmojiEvents
        ErfolgArt.NACHT -> Icons.Filled.Bedtime
        ErfolgArt.WOCHENENDE -> Icons.Filled.Weekend
        ErfolgArt.FEIERTAGE -> Icons.Filled.Celebration
        ErfolgArt.STUNDEN -> Icons.Filled.Schedule
        ErfolgArt.KILOMETER -> Icons.Filled.DirectionsCar
        ErfolgArt.ORTE -> Icons.Filled.Place
        ErfolgArt.KOLLEGEN -> Icons.Filled.Groups
        ErfolgArt.HUBSCHRAUBER -> Icons.Filled.Flight
        ErfolgArt.JAHRE -> Icons.Filled.CalendarMonth
    }

private val Bronze = Color(0xFFC98A56)
private val Silber = Color(0xFFB4BEC9)
private val Gold = Color(0xFFE8B62E)

/** Bronze, Silber oder Gold – je nachdem, wie viele Stufen geschafft sind. Ohne Stufe: grau. */
@Composable
private fun medaillenFarbe(e: Erfolg): Color {
    val farben = MaterialTheme.colorScheme
    val anteil = e.erreicht.size.toFloat() / e.art.stufen.size
    return when {
        e.erreicht.isEmpty() -> farben.outline
        LocalNacht.current -> farben.primary
        anteil <= 0.34f -> Bronze
        anteil <= 0.67f -> Silber
        else -> Gold
    }
}

/** Runde Medaille mit Symbol; der Name steht immer daneben, deshalb ohne Beschreibung. */
@Composable
private fun Medaille(e: Erfolg, groesse: Dp = 52.dp) {
    val farbe = medaillenFarbe(e)
    Box(
        Modifier
            .size(groesse)
            .background(farbe.copy(alpha = if (e.erreicht.isEmpty()) 0.08f else 0.2f), CircleShape)
            .border(2.dp, farbe.copy(alpha = if (e.erreicht.isEmpty()) 0.5f else 1f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(e.art.icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(groesse * 0.5f))
    }
}

/** Seite „Erfolge“: alle Abzeichen mit Stufen und Fortschritt. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ErfolgeSeite(daten: AppDaten, ich: String?, onZurueck: () -> Unit, jetzt: LocalDateTime = jetztLokal()) {
    val liste = remember(daten.einsaetze, daten.dienste, ich) { erfolge(daten, ich, jetzt) }
    val geschafft = liste.sumOf { it.erreicht.size }
    val alle = liste.sumOf { it.art.stufen.size }
    ZurueckTaste { onZurueck() }
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onZurueck) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück") }
                },
                title = {
                    Column {
                        Text("Erfolge", fontWeight = FontWeight.SemiBold)
                        Text(
                            "$geschafft von $alle Stufen geschafft",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(liste, key = { it.art }) { ErfolgZeile(it) }
        }
    }
}

@Composable
private fun ErfolgZeile(e: Erfolg) {
    val farben = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = farben.surfaceContainer),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Medaille(e)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(e.art.titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val letzte = e.erreicht.lastOrNull()
                Text(
                    if (letzte == null) "Noch keine Stufe geschafft"
                    else e.art.text(letzte.stufe) + (letzte.datum?.let { " · geschafft am ${it.alsDeutsch()}" } ?: ""),
                    style = MaterialTheme.typography.bodyMedium,
                    color = farben.onSurfaceVariant,
                )
                val naechste = e.naechste
                if (naechste != null) {
                    LinearProgressIndicator(
                        progress = { e.anteil },
                        color = farben.primary,
                        trackColor = farben.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .clearAndSetSemantics { },
                    )
                    Text(
                        "${zahlDeutsch(e.wert)} von ${zahlDeutsch(naechste)} – noch ${zahlDeutsch(naechste - e.wert)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = farben.onSurfaceVariant,
                    )
                } else {
                    Text("Alle Stufen geschafft – Stand: ${e.art.text(e.wert)}", style = MaterialTheme.typography.bodySmall, color = farben.primary)
                }
            }
        }
    }
}

/** Kurzfassung in der Statistik: die vier zuletzt geschafften Abzeichen. */
@Composable
fun ErfolgeKarte(liste: List<Erfolg>, onAlle: () -> Unit) {
    val letzte = liste.filter { it.erreicht.isNotEmpty() }
        .sortedByDescending { it.erreicht.last().datum?.toString().orEmpty() }
        .take(4)
    AbschnittKarte(
        "Erfolge",
        icon = Icons.Filled.MilitaryTech,
        untertitel = "${liste.sumOf { it.erreicht.size }} von ${liste.sumOf { it.art.stufen.size }} Stufen geschafft",
        aktion = { TextButton(onClick = onAlle) { Text("Alle ansehen") } },
    ) {
        if (letzte.isEmpty()) {
            Text(
                "Mit dem ersten Einsatz gibt es das erste Abzeichen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                letzte.forEach { e ->
                    Column(
                        Modifier
                            .weight(1f)
                            .semantics(mergeDescendants = true) {},
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Medaille(e)
                        Text(zahlDeutsch(e.erreicht.last().stufe), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            e.art.titel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                repeat(4 - letzte.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
