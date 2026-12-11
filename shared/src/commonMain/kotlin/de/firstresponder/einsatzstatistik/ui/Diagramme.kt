package de.firstresponder.einsatzstatistik.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.firstresponder.einsatzstatistik.logik.Zeile
import de.firstresponder.einsatzstatistik.logik.prozentDeutsch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

private val Tabellenziffern = TextStyle(fontFeatureSettings = "tnum")

// ============================================================================ Kennzahlen

/** Kennzahl-Kachel: Bezeichnung, Wert, optional ein Zusatz. */
@Composable
fun Kennzahl(label: String, wert: String, modifier: Modifier = Modifier, zusatz: String? = null) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            Spacer(Modifier.height(2.dp))
            Text(wert, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (zusatz != null) {
                Text(zusatz, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Die eine große Zahl, mit der die Übersicht beginnt. */
@Composable
fun HeroZahl(label: String, wert: String, zusatz: String? = null) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(wert, fontSize = 56.sp, lineHeight = 60.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        if (zusatz != null) {
            Text(zusatz, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ============================================================================ Einblenden

/**
 * Diagramme wachsen beim Erscheinen ruhig auf ihre Größe (0 → 1), ohne Nachfedern.
 * In Vorschauen und Bildschirmfotos sind sie sofort fertig.
 */
@Composable
private fun einblendFortschritt(): State<Float> {
    val vorschau = LocalInspectionMode.current
    val fortschritt = remember { Animatable(if (vorschau) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!vorschau) fortschritt.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }
    return fortschritt.asState()
}

// ============================================================================ Balkenliste

/**
 * Rangliste als Balkenliste: je Zeile Name, Anzahl, Anteil und ein Balken (eine Farbe).
 * Ersetzt die Excel-Tabellen "Kategorie | Anzahl | Anteil" samt Balkendiagramm.
 */
@Composable
fun BalkenListe(
    zeilen: List<Zeile>,
    modifier: Modifier = Modifier,
    anfangs: Int = 8,
    anteilZeigen: Boolean = true,
    leerText: String = "Noch keine Einsätze mit diesem Merkmal.",
) {
    val farbe = LocalDiagrammFarben.current.reihen[0]
    if (zeilen.isEmpty() || zeilen.all { it.anzahl == 0 }) {
        Text(leerText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)
        return
    }
    var alle by rememberSaveable { mutableStateOf(false) }
    val maximum = zeilen.maxOf { it.anzahl }
    val sichtbar = if (alle || zeilen.size <= anfangs + 1) zeilen else zeilen.take(anfangs)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        sichtbar.forEach { z ->
            Column(
                Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${z.kategorie}: ${z.anzahl}" + (z.anteil?.let { ", " + prozentDeutsch(it) } ?: "")
                },
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(z.kategorie, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (z.zusatz.isNotBlank()) {
                            Text(z.zusatz, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        z.anzahl.toString(),
                        style = MaterialTheme.typography.titleSmall.merge(Tabellenziffern),
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (anteilZeigen) {
                        Text(
                            prozentDeutsch(z.anteil),
                            style = MaterialTheme.typography.bodySmall.merge(Tabellenziffern),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.widthIn(min = 60.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Balken(if (maximum > 0) z.anzahl.toFloat() / maximum else 0f, farbe)
            }
        }
        if (zeilen.size > anfangs + 1) {
            TextButton(onClick = { alle = !alle }) {
                Text(if (alle) "Weniger anzeigen" else "Alle ${zeilen.size} anzeigen")
            }
        }
    }
}

@Composable
private fun Balken(anteil: Float, farbe: Color) {
    val fortschritt by einblendFortschritt()
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(8.dp),
    ) {
        if (anteil <= 0f || fortschritt <= 0f) return@Canvas
        val breite = max(size.width * anteil, 4.dp.toPx()) * fortschritt
        balkenZeichnen(Offset(0f, 0f), Size(breite, size.height), farbe, horizontal = true)
    }
}

/** Balken mit abgerundetem Datenende (4 dp) und eckiger Grundlinie. */
private fun DrawScope.balkenZeichnen(topLeft: Offset, groesse: Size, farbe: Color, horizontal: Boolean) {
    val r = min(4.dp.toPx(), min(groesse.width, groesse.height) / 2f)
    val rund = CornerRadius(r, r)
    val rr = if (horizontal) {
        RoundRect(
            left = topLeft.x, top = topLeft.y, right = topLeft.x + groesse.width, bottom = topLeft.y + groesse.height,
            topLeftCornerRadius = CornerRadius.Zero, topRightCornerRadius = rund,
            bottomRightCornerRadius = rund, bottomLeftCornerRadius = CornerRadius.Zero,
        )
    } else {
        RoundRect(
            left = topLeft.x, top = topLeft.y, right = topLeft.x + groesse.width, bottom = topLeft.y + groesse.height,
            topLeftCornerRadius = rund, topRightCornerRadius = rund,
            bottomRightCornerRadius = CornerRadius.Zero, bottomLeftCornerRadius = CornerRadius.Zero,
        )
    }
    drawPath(Path().apply { addRoundRect(rr) }, farbe)
}

// ============================================================================ Anteile (Teil vom Ganzen)

/**
 * Aufteilung eines Ganzen (≤ 4 feste Kategorien): schmaler Segmentbalken plus Liste mit
 * Farbfeld, Anzahl und Anteil. Farben gehören fest zur Kategorie (nicht zum Rang).
 */
@Composable
fun AnteilsAufteilung(zeilen: List<Zeile>, modifier: Modifier = Modifier) {
    val farben = LocalDiagrammFarben.current
    val summe = zeilen.sumOf { it.anzahl }
    val fortschritt by einblendFortschritt()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(50)),
        ) {
            if (summe == 0) {
                drawRect(farben.gitter)
                return@Canvas
            }
            val luecke = 2.dp.toPx()
            val teile = zeilen.withIndex().filter { it.value.anzahl > 0 }
            val verfuegbar = size.width - luecke * (teile.size - 1)
            // Von links nach rechts aufdecken
            clipRect(right = size.width * fortschritt.coerceIn(0f, 1f)) {
                var x = 0f
                teile.forEach { (i, z) ->
                    val w = verfuegbar * z.anzahl / summe
                    drawRect(farben.reihen[i % farben.reihen.size], topLeft = Offset(x, 0f), size = Size(w, size.height))
                    x += w + luecke
                }
            }
        }
        zeilen.forEachIndexed { i, z ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = "${z.kategorie}: ${z.anzahl}, ${prozentDeutsch(z.anteil)}"
                },
            ) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(farben.reihen[i % farben.reihen.size]),
                )
                Spacer(Modifier.width(10.dp))
                Text(z.kategorie, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(
                    z.anzahl.toString(),
                    style = MaterialTheme.typography.titleSmall.merge(Tabellenziffern),
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    prozentDeutsch(z.anteil),
                    style = MaterialTheme.typography.bodySmall.merge(Tabellenziffern),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(min = 60.dp),
                )
            }
        }
        if (summe == 0) {
            Text(
                "Noch keine Angaben erfasst.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ============================================================================ Säulen

/** Legende: Farbfeld + Name je Reihe. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Legende(eintraege: List<Pair<Color, String>>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        eintraege.forEach { (farbe, name) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(farbe),
                )
                Spacer(Modifier.width(6.dp))
                Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Gut lesbare Achsenschritte (1, 2, 5, 10 …). */
private fun schrittweite(maximum: Int, ziel: Int = 4): Int {
    if (maximum <= ziel) return 1
    val roh = maximum.toDouble() / ziel
    val basis = 10.0.pow(floor(log10(roh)))
    val n = roh / basis
    val schritt = when {
        n <= 1 -> 1.0
        n <= 2 -> 2.0
        n <= 5 -> 5.0
        else -> 10.0
    } * basis
    return max(1, schritt.roundToInt())
}

/**
 * Säulendiagramm mit einer oder zwei Reihen (gruppiert). Antippen einer Säule zeigt
 * die Werte darüber an. Y-Achse mit Hilfslinien; der Höchstwert ist direkt beschriftet.
 */
@Composable
fun SaeulenDiagramm(
    reihen: List<List<Int>>,
    reihenFarben: List<Color>,
    xBeschriftung: (Int) -> String,
    detail: (Int) -> String,
    modifier: Modifier = Modifier,
    hoehe: Dp = 180.dp,
    standardText: String? = null,
) {
    val farben = LocalDiagrammFarben.current
    val textFarbe = MaterialTheme.colorScheme.onSurfaceVariant
    val hauptText = MaterialTheme.colorScheme.onSurface
    val hervorhebung = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val messer = rememberTextMeasurer()
    val n = reihen.firstOrNull()?.size ?: 0
    var auswahl by remember(n) { mutableStateOf<Int?>(null) }
    val maximum = reihen.flatten().maxOrNull() ?: 0
    val schritt = schrittweite(maximum)
    val oben = max(schritt, ceil(maximum.toDouble() / schritt).toInt() * schritt)
    val achsenStil = MaterialTheme.typography.labelSmall.merge(Tabellenziffern).copy(color = textFarbe)
    val wertStil = MaterialTheme.typography.labelMedium.merge(Tabellenziffern).copy(color = hauptText, fontWeight = FontWeight.SemiBold)
    // Index des höchsten Werts der ersten Reihe (direkte Beschriftung)
    val maxIndex = reihen.firstOrNull()?.let { r -> r.indices.maxByOrNull { r[it] } }?.takeIf { maximum > 0 }
    val fortschritt by einblendFortschritt()

    Column(modifier) {
        Text(
            auswahl?.let(detail) ?: standardText ?: "Säule antippen für Details",
            style = MaterialTheme.typography.bodyMedium,
            color = if (auswahl != null) hauptText else textFarbe,
            maxLines = 2,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(hoehe)
                .pointerInput(n) {
                    detectTapGestures { pos ->
                        val links = 28.dp.toPx()
                        val breite = size.width - links
                        if (n > 0 && pos.x >= links) {
                            val i = ((pos.x - links) / (breite / n)).toInt().coerceIn(0, n - 1)
                            auswahl = if (auswahl == i) null else i
                        }
                    }
                },
        ) {
            val links = 28.dp.toPx()
            val untenBand = 20.dp.toPx()
            val obenRand = 18.dp.toPx()
            val plotH = size.height - untenBand - obenRand
            val plotW = size.width - links
            val basis = obenRand + plotH
            if (n == 0) return@Canvas
            // Hilfslinien + Achsenwerte
            var t = 0
            while (t <= oben) {
                val y = basis - plotH * t / oben
                drawLine(if (t == 0) farben.achse else farben.gitter, Offset(links, y), Offset(size.width, y), strokeWidth = 1f)
                val text = messer.measure(t.toString(), achsenStil)
                drawText(text, topLeft = Offset(links - 6.dp.toPx() - text.size.width, y - text.size.height / 2f))
                t += schritt
            }
            val slot = plotW / n
            val gruppe = min(slot * 0.7f, 24.dp.toPx() * reihen.size + 2.dp.toPx() * (reihen.size - 1))
            val luecke = 2.dp.toPx()
            val saeule = (gruppe - luecke * (reihen.size - 1)) / reihen.size
            for (i in 0 until n) {
                val mitte = links + slot * (i + 0.5f)
                if (auswahl == i) {
                    drawRect(hervorhebung, topLeft = Offset(links + slot * i, obenRand), size = Size(slot, plotH))
                }
                reihen.forEachIndexed { r, werte ->
                    val v = werte[i]
                    if (v > 0) {
                        val h = plotH * v / oben * fortschritt
                        val x = mitte - gruppe / 2f + r * (saeule + luecke)
                        balkenZeichnen(Offset(x, basis - h), Size(saeule, h), reihenFarben[r], horizontal = false)
                    }
                }
                val beschriftung = xBeschriftung(i)
                if (beschriftung.isNotEmpty()) {
                    val text = messer.measure(beschriftung, achsenStil)
                    drawText(text, topLeft = Offset(mitte - text.size.width / 2f, basis + 4.dp.toPx()))
                }
                // Wert am Säulenkopf: Höchstwert und ausgewählte Säule
                if (i == maxIndex || i == auswahl) {
                    val v = reihen[0][i]
                    val text = messer.measure(v.toString(), wertStil)
                    val h = plotH * v / oben * fortschritt
                    val x = if (reihen.size == 1) mitte else mitte - gruppe / 2f + saeule / 2f
                    drawText(text, topLeft = Offset(x - text.size.width / 2f, basis - h - text.size.height - 2.dp.toPx()))
                }
            }
        }
    }
}

// ============================================================================ Linien

/**
 * Liniendiagramm mit zwei Reihen (z. B. Kalenderwochen aktuelles Jahr vs. Vorjahr).
 * [enden] begrenzt je Reihe den gezeichneten Bereich (laufendes Jahr endet in der aktuellen KW).
 */
@Composable
fun LinienDiagramm(
    reihen: List<List<Int>>,
    reihenFarben: List<Color>,
    enden: List<Int>,
    xBeschriftung: (Int) -> String,
    detail: (Int) -> String,
    modifier: Modifier = Modifier,
    hoehe: Dp = 180.dp,
) {
    val farben = LocalDiagrammFarben.current
    val flaeche = MaterialTheme.colorScheme.surfaceContainer
    val textFarbe = MaterialTheme.colorScheme.onSurfaceVariant
    val messer = rememberTextMeasurer()
    val n = reihen.firstOrNull()?.size ?: 0
    var auswahl by remember(n) { mutableStateOf<Int?>(null) }
    val maximum = reihen.flatten().maxOrNull() ?: 0
    val schritt = schrittweite(maximum)
    val oben = max(schritt, ceil(maximum.toDouble() / schritt).toInt() * schritt)
    val achsenStil = MaterialTheme.typography.labelSmall.merge(Tabellenziffern).copy(color = textFarbe)

    val fortschritt by einblendFortschritt()

    fun indexBei(x: Float, links: Float, breite: Float): Int =
        if (n <= 1) 0 else ((x - links) / (breite / (n - 1))).roundToInt().coerceIn(0, n - 1)

    Column(modifier) {
        Text(
            auswahl?.let(detail) ?: "Diagramm antippen für Details",
            style = MaterialTheme.typography.bodyMedium,
            color = if (auswahl != null) MaterialTheme.colorScheme.onSurface else textFarbe,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(hoehe)
                .pointerInput(n) {
                    detectTapGestures { pos ->
                        val links = 28.dp.toPx()
                        val rechts = 8.dp.toPx()
                        val i = indexBei(pos.x, links, size.width - links - rechts)
                        auswahl = if (auswahl == i) null else i
                    }
                },
        ) {
            val links = 28.dp.toPx()
            val rechts = 8.dp.toPx()
            val untenBand = 20.dp.toPx()
            val obenRand = 8.dp.toPx()
            val plotH = size.height - untenBand - obenRand
            val plotW = size.width - links - rechts
            val basis = obenRand + plotH
            if (n == 0) return@Canvas
            var t = 0
            while (t <= oben) {
                val y = basis - plotH * t / oben
                drawLine(if (t == 0) farben.achse else farben.gitter, Offset(links, y), Offset(links + plotW, y), strokeWidth = 1f)
                val text = messer.measure(t.toString(), achsenStil)
                drawText(text, topLeft = Offset(links - 6.dp.toPx() - text.size.width, y - text.size.height / 2f))
                t += schritt
            }
            fun x(i: Int) = links + if (n <= 1) 0f else plotW * i / (n - 1)
            fun y(v: Int) = basis - plotH * v / oben
            for (i in 0 until n) {
                val b = xBeschriftung(i)
                if (b.isNotEmpty()) {
                    val text = messer.measure(b, achsenStil)
                    drawText(text, topLeft = Offset(x(i) - text.size.width / 2f, basis + 4.dp.toPx()))
                }
            }
            auswahl?.let { i ->
                drawLine(farben.achse, Offset(x(i), obenRand), Offset(x(i), basis), strokeWidth = 1.dp.toPx())
            }
            // Linien von links nach rechts aufdecken
            clipRect(right = links + (plotW + rechts) * fortschritt.coerceIn(0f, 1f)) {
            // Vorjahr zuerst, damit die aktuelle Reihe oben liegt
            for (r in reihen.indices.reversed()) {
                val werte = reihen[r]
                val ende = enden.getOrElse(r) { n }.coerceIn(0, n)
                if (ende <= 0) continue
                val pfad = Path()
                for (i in 0 until ende) {
                    if (i == 0) pfad.moveTo(x(i), y(werte[i])) else pfad.lineTo(x(i), y(werte[i]))
                }
                drawPath(
                    pfad,
                    reihenFarben[r],
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val markiert = auswahl?.takeIf { it < ende } ?: (ende - 1).takeIf { r == 0 }
                markiert?.let { i ->
                    drawCircle(flaeche, radius = 6.dp.toPx(), center = Offset(x(i), y(werte[i])))
                    drawCircle(reihenFarben[r], radius = 4.dp.toPx(), center = Offset(x(i), y(werte[i])))
                }
            }
            }
        }
    }
}

// ============================================================================ Heatmap

/**
 * Wochentag × Alarmstunde als farbige Matrix (wie die bedingte Formatierung in der
 * Excel-Vorlage). Antippen einer Zelle zeigt den Wert.
 */
@Composable
fun Heatmap(matrix: List<IntArray>, tage: List<String>, detail: (stunde: Int, tag: Int) -> String) {
    val farben = LocalDiagrammFarben.current
    val maximum = matrix.maxOfOrNull { it.maxOrNull() ?: 0 } ?: 0
    var auswahl by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val textFarbe = MaterialTheme.colorScheme.onSurfaceVariant
    fun zellFarbe(n: Int): Color = when {
        n <= 0 -> farben.heatLeer
        maximum <= 1 -> farben.heatHoch
        else -> lerp(farben.heatNiedrig, farben.heatHoch, (n - 1).toFloat() / (maximum - 1))
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            auswahl?.let { (h, t) -> detail(h, t) } ?: "Zelle antippen für Details",
            style = MaterialTheme.typography.bodyMedium,
            color = if (auswahl != null) MaterialTheme.colorScheme.onSurface else textFarbe,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Row {
            Spacer(Modifier.width(32.dp))
            tage.forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = textFarbe,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        for (h in 0..23) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    h.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.labelSmall.merge(Tabellenziffern),
                    color = textFarbe,
                    modifier = Modifier.width(32.dp),
                )
                for (t in 0..6) {
                    val n = matrix[h][t]
                    val farbe = zellFarbe(n)
                    val gewaehlt = auswahl == (h to t)
                    Box(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = 1.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(farbe)
                            .then(
                                if (gewaehlt) {
                                    Modifier.background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))
                                } else {
                                    Modifier
                                },
                            )
                            .clickable { auswahl = if (gewaehlt) null else h to t },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (n > 0) {
                            Text(
                                n.toString(),
                                style = MaterialTheme.typography.labelSmall.merge(Tabellenziffern),
                                color = if (farbe.luminance() > 0.4f) Color(0xFF0B0B0B) else Color.White,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("1", style = MaterialTheme.typography.labelSmall, color = textFarbe)
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(listOf(farben.heatNiedrig, farben.heatHoch))),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (maximum > 0) "$maximum Einsätze" else "–",
                style = MaterialTheme.typography.labelSmall,
                color = textFarbe,
            )
        }
    }
}

// ============================================================================ Tabelle

/** Einfache Tabelle (Tabellenansicht zu jedem Diagramm). Erste Spalte links, Rest rechtsbündig. */
@Composable
fun Tabelle(kopf: List<String>, zeilen: List<List<String>>, gewichte: List<Float> = List(kopf.size) { if (it == 0) 2f else 1f }) {
    Column {
        Row(Modifier.padding(vertical = 6.dp)) {
            kopf.forEachIndexed { i, k ->
                Text(
                    k,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                    modifier = Modifier.weight(gewichte[i]),
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        zeilen.forEach { z ->
            Row(Modifier.padding(vertical = 5.dp)) {
                z.forEachIndexed { i, w ->
                    Text(
                        w,
                        style = MaterialTheme.typography.bodySmall.merge(Tabellenziffern),
                        textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                        modifier = Modifier.weight(gewichte[i]),
                    )
                }
            }
        }
    }
}

/** Schaltet unter einem Diagramm die Tabellenansicht ein und aus. */
@Composable
fun TabellenAnsicht(inhalt: @Composable () -> Unit) {
    var offen by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        TextButton(onClick = { offen = !offen }) { Text(if (offen) "Tabelle ausblenden" else "Als Tabelle anzeigen") }
        if (offen) inhalt()
    }
}
