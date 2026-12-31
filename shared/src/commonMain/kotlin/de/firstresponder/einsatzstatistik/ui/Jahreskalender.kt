package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.firstresponder.einsatzstatistik.logik.MONATE
import de.firstresponder.einsatzstatistik.logik.MONATE_KURZ
import de.firstresponder.einsatzstatistik.logik.WOCHENTAGE
import de.firstresponder.einsatzstatistik.logik.alsDeutsch
import de.firstresponder.einsatzstatistik.logik.monatNummer
import de.firstresponder.einsatzstatistik.logik.plusTage
import de.firstresponder.einsatzstatistik.logik.wochentagNummer
import de.firstresponder.einsatzstatistik.logik.zahlDeutsch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * Das ganze Jahr als kleine Kästchen, je Monat ein Block mit den Wochentagen als Spalten: je mehr
 * Einsätze an einem Tag, desto kräftiger die Farbe. Antippen zeigt den Tag, „Anzeigen“ öffnet ihn
 * in der Einsatzliste.
 */
@Composable
fun JahreskalenderKarte(jeTag: Map<LocalDate, Int>, heute: LocalDate, startJahr: Int = heute.year, onTag: ((LocalDate) -> Unit)? = null) {
    var jahr by remember(startJahr) { mutableStateOf(startJahr) }
    var gewaehlt by remember { mutableStateOf<LocalDate?>(null) }
    val erstes = remember(jeTag, heute) { minOf(jeTag.keys.minOrNull()?.year ?: heute.year, heute.year) }
    val letztes = remember(jeTag, heute) { maxOf(jeTag.keys.maxOrNull()?.year ?: heute.year, heute.year) }
    val imJahr = remember(jeTag, jahr) { jeTag.filterKeys { it.year == jahr } }
    val maximum = imJahr.values.maxOrNull() ?: 0
    val summe = imJahr.values.sum()
    fun wechseln(neu: Int) {
        jahr = neu
        gewaehlt = null
    }
    AbschnittKarte(
        "Jahreskalender",
        icon = Icons.Filled.CalendarMonth,
        untertitel = if (summe == 0) "Keine Einsätze in $jahr" else "$summe ${if (summe == 1) "Einsatz" else "Einsätze"} an ${imJahr.size} ${if (imJahr.size == 1) "Tag" else "Tagen"}",
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            IconButton(onClick = { wechseln(jahr - 1) }, enabled = jahr > erstes) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Jahr ${jahr - 1}")
            }
            Text(jahr.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp))
            IconButton(onClick = { wechseln(jahr + 1) }, enabled = jahr < letztes) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Jahr ${jahr + 1}")
            }
        }
        (0 until 4).forEach { reihe ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                (1..3).forEach { spalte ->
                    MonatsBlock(jahr, reihe * 3 + spalte, imJahr, maximum, heute, gewaehlt, Modifier.weight(1f)) { gewaehlt = if (gewaehlt == it) null else it }
                }
            }
        }
        val tag = gewaehlt
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (tag == null) "Tag antippen für Details"
                else "${WOCHENTAGE[tag.wochentagNummer - 1]}, ${tag.alsDeutsch()}: " + when (val n = imJahr[tag] ?: 0) {
                    0 -> "kein Einsatz"
                    1 -> "1 Einsatz"
                    else -> "$n Einsätze"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (tag == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            if (tag != null && onTag != null && tag in imJahr) TextButton(onClick = { onTag(tag) }) { Text("Anzeigen") }
        }
        if (maximum > 0) Farbskala(maximum)
    }
}

@Composable
private fun MonatsBlock(
    jahr: Int,
    monat: Int,
    jeTag: Map<LocalDate, Int>,
    maximum: Int,
    heute: LocalDate,
    gewaehlt: LocalDate?,
    modifier: Modifier,
    onTag: (LocalDate) -> Unit,
) {
    val farben = LocalDiagrammFarben.current
    val rand = MaterialTheme.colorScheme.onSurface
    val erster = LocalDate(jahr, monat, 1)
    val tage = erster.daysUntil(if (monat == 12) LocalDate(jahr + 1, 1, 1) else LocalDate(jahr, monat + 1, 1))
    val versatz = erster.wochentagNummer - 1
    val summe = (0 until tage).sumOf { jeTag[erster.plusTage(it)] ?: 0 }
    fun farbe(n: Int): Color = kalenderFarbe(n, maximum, farben)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(MONATE_KURZ[monat - 1], style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(7f / 6f)
                .semantics { contentDescription = "${MONATE[monat - 1]} $jahr: ${zahlDeutsch(summe)} ${if (summe == 1) "Einsatz" else "Einsätze"}" }
                .pointerInput(jahr, monat, gewaehlt) {
                    detectTapGestures { p ->
                        val spalte = (p.x / (size.width / 7f)).toInt().coerceIn(0, 6)
                        val zeile = (p.y / (size.height / 6f)).toInt().coerceIn(0, 5)
                        val t = zeile * 7 + spalte - versatz
                        if (t in 0 until tage) onTag(erster.plusTage(t))
                    }
                },
        ) {
            val zelle = size.width / 7f
            val abstand = 1.dp.toPx()
            val radius = CornerRadius(2.5.dp.toPx())
            for (t in 0 until tage) {
                val tag = erster.plusTage(t)
                val i = t + versatz
                val oben = Offset((i % 7) * zelle + abstand, (i / 7) * zelle + abstand)
                val flaeche = Size(zelle - 2 * abstand, zelle - 2 * abstand)
                drawRoundRect(farbe(jeTag[tag] ?: 0), oben, flaeche, radius)
                if (tag == gewaehlt || tag == heute) {
                    drawRoundRect(rand.copy(alpha = if (tag == gewaehlt) 1f else 0.55f), oben, flaeche, radius, style = Stroke(if (tag == gewaehlt) 2.dp.toPx() else 1.dp.toPx()))
                }
            }
        }
    }
}

/**
 * Eine Farbe, die mit der Zahl der Einsätze kräftiger wird. Anders als in der Heatmap beginnt sie
 * schon bei einem Einsatz deutlich: Die Kästchen sind klein und tragen keine Zahl.
 */
internal fun kalenderFarbe(n: Int, maximum: Int, farben: DiagrammFarben): Color = when {
    n <= 0 -> farben.heatLeer
    maximum <= 1 -> farben.heatHoch
    else -> lerp(farben.heatNiedrig, farben.heatHoch, 0.35f + 0.65f * (n - 1) / (maximum - 1))
}

@Composable
private fun Farbskala(maximum: Int) {
    val farben = LocalDiagrammFarben.current
    val stufen = if (maximum <= 5) (1..maximum).toList() else listOf(1, (maximum + 1) / 2, maximum)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        (listOf(0) + stufen).distinct().forEach { n ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    Modifier
                        .size(12.dp)
                        .background(kalenderFarbe(n, maximum, farben), RoundedCornerShape(3.dp)),
                )
                Text(n.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("Einsätze am Tag", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
