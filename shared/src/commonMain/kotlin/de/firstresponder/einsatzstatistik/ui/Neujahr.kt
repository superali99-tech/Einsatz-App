package de.firstresponder.einsatzstatistik.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Farben des Neujahrs-Designs – dieselben wie beim App-Symbol. */
internal object NeujahrsFarben {
    val NachtOben = Color(0xFF0C1026)
    val NachtUnten = Color(0xFF33206B)
    val Gold = Color(0xFFFFD166)
    val Creme = Color(0xFFFFF4D6)
    val Feuerwerk = listOf(Color(0xFFFF7AC6), Color(0xFF8FE6FF), Color(0xFFB9A5FF), Color(0xFF9BE8A8), Gold)
}

/** Eine Rakete: Ort (Anteil von Breite und Höhe), Größe (Anteil der Höhe), Start (0..1), Farbe, Strahlen. */
private class Rakete(val x: Float, val y: Float, val radius: Float, val start: Float, val farbe: Int, val strahlen: Int)

private val RAKETEN = listOf(
    Rakete(0.88f, 0.26f, 0.24f, 0.00f, 1, 16),
    Rakete(0.68f, 0.16f, 0.13f, 0.18f, 0, 12),
    Rakete(0.95f, 0.66f, 0.15f, 0.30f, 2, 12),
    Rakete(0.78f, 0.52f, 0.11f, 0.42f, 3, 12),
    Rakete(0.55f, 0.10f, 0.08f, 0.50f, 4, 10),
)

/**
 * Feuerwerk hinter dem Neujahrsgruß. Es geht genau einmal auf und bleibt dann ruhig stehen –
 * in der App soll nichts dauernd wackeln.
 */
@Composable
internal fun Feuerwerk(modifier: Modifier = Modifier, einmalig: Boolean = true) {
    var gezeigt by rememberSaveable { mutableStateOf(false) }
    val ruhig = LocalInspectionMode.current || !einmalig || gezeigt
    val zeit = remember { Animatable(if (ruhig) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (zeit.value < 1f) {
            zeit.animateTo(1f, tween(2600, easing = LinearEasing))
            gezeigt = true
        }
    }
    Canvas(modifier) {
        val t = zeit.value
        RAKETEN.forEach { r -> rakete(r, ((t - r.start) / 0.5f).coerceIn(0f, 1f)) }
    }
}

private fun DrawScope.rakete(r: Rakete, auf: Float) {
    if (auf <= 0f) return
    val mitte = Offset(size.width * r.x, size.height * r.y)
    val weit = size.height * r.radius * (1f - (1f - auf) * (1f - auf)) // schnell auf, langsam aus
    val farbe = NeujahrsFarben.Feuerwerk[r.farbe]
    repeat(r.strahlen) { i ->
        val winkel = (i * 2 * PI / r.strahlen + r.start).toFloat()
        val laenge = if (i % 2 == 0) weit else weit * 0.76f
        val richtung = Offset(cos(winkel), sin(winkel))
        drawLine(
            color = farbe.copy(alpha = 0.9f),
            start = mitte + richtung * (laenge * 0.36f),
            end = mitte + richtung * laenge,
            strokeWidth = 2.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}

/** Großer Neujahrsgruß auf der Startseite, mit Feuerwerk und (wenn es Einsätze gab) dem Jahresrückblick. */
@Composable
internal fun NeujahrsKarte(
    gruss: String,
    text: String,
    rueckblickJahr: Int?,
    onRueckblick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(NeujahrsFarben.NachtOben, NeujahrsFarben.NachtUnten))),
    ) {
        Feuerwerk(Modifier.matchParentSize())
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                gruss,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = NeujahrsFarben.Gold,
                modifier = Modifier.fillMaxWidth(0.62f),
            )
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = NeujahrsFarben.Creme,
                modifier = Modifier.fillMaxWidth(0.74f),
            )
            if (rueckblickJahr != null) {
                Button(
                    onClick = { onRueckblick(rueckblickJahr) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeujahrsFarben.Gold,
                        contentColor = NeujahrsFarben.NachtOben,
                    ),
                ) { Text("Dein Jahr $rueckblickJahr ansehen") }
            }
        }
    }
}
