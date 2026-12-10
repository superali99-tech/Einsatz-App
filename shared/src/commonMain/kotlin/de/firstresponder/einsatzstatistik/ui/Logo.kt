package de.firstresponder.einsatzstatistik.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Stern des Lebens mit EKG-Linie – dasselbe Bild wie das App-Symbol. */
fun einsatzLogo(stern: Color, linie: Color): ImageVector =
    ImageVector.Builder("EinsatzLogo", 108.dp, 108.dp, 108f, 108f).apply {
        addPath(
            pathData = addPathNodes(
                "M61.60,28.00 L46.40,28.00 L46.40,80.00 L61.60,80.00 ZM80.32,47.58 L72.72,34.42 L27.68,60.42 " +
                    "L35.28,73.58 ZM72.72,73.58 L80.32,60.42 L35.28,34.42 L27.68,47.58 Z",
            ),
            fill = SolidColor(stern),
        )
        addPath(
            pathData = addPathNodes("M33,55.5 L44,55.5 L47.5,47 L52.5,63.5 L57,44 L60.5,58 L63,55.5 L75,55.5"),
            stroke = SolidColor(linie),
            strokeLineWidth = 3f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()

@Composable
fun EinsatzLogo(stern: Color, hintergrund: Color, modifier: Modifier = Modifier) {
    val bild = remember(stern, hintergrund) { einsatzLogo(stern, hintergrund) }
    Image(bild, contentDescription = null, modifier = modifier)
}
