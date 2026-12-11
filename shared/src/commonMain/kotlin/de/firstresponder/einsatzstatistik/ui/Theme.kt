package de.firstresponder.einsatzstatistik.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import de.firstresponder.einsatzstatistik.Akzent
import de.firstresponder.einsatzstatistik.Schriftgroesse

/*
 * Farbwelt der Excel-Vorlage: Hintergrund #101319, Kopfzeilen #273B49,
 * berechnete Spalten #3E3048, Titel #E5A3ED, Überschriften #8FE6FF,
 * Text #F1F5F9, berechnete Werte #E7ED9D.
 */

private val DunkleFarben = darkColorScheme(
    primary = Color(0xFF8FE6FF),
    onPrimary = Color(0xFF00363F),
    primaryContainer = Color(0xFF273B49),
    onPrimaryContainer = Color(0xFFCFF5FF),
    secondary = Color(0xFFE5A3ED),
    onSecondary = Color(0xFF3E1046),
    secondaryContainer = Color(0xFF3E3048),
    onSecondaryContainer = Color(0xFFF6DAFA),
    tertiary = Color(0xFFE7ED9D),
    onTertiary = Color(0xFF2F3200),
    tertiaryContainer = Color(0xFF45491A),
    onTertiaryContainer = Color(0xFFF4F7C8),
    background = Color(0xFF101319),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF101319),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF232C37),
    onSurfaceVariant = Color(0xFFB0BDCA),
    surfaceTint = Color(0xFF8FE6FF),
    surfaceBright = Color(0xFF2A3440),
    surfaceDim = Color(0xFF0C0F14),
    surfaceContainerLowest = Color(0xFF0B0E13),
    surfaceContainerLow = Color(0xFF141922),
    surfaceContainer = Color(0xFF18202A),
    surfaceContainerHigh = Color(0xFF1E2833),
    surfaceContainerHighest = Color(0xFF26313D),
    outline = Color(0xFF5E6C7A),
    outlineVariant = Color(0xFF2E3A46),
    inverseSurface = Color(0xFFE3E8EE),
    inverseOnSurface = Color(0xFF1A1F26),
    inversePrimary = Color(0xFF00677E),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    scrim = Color(0xFF000000),
)

private val HelleFarben = lightColorScheme(
    primary = Color(0xFF00677E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDEFFA),
    onPrimaryContainer = Color(0xFF001F28),
    secondary = Color(0xFF7D4485),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF6DAFA),
    onSecondaryContainer = Color(0xFF32003D),
    tertiary = Color(0xFF5C6300),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE2EA8F),
    onTertiaryContainer = Color(0xFF1B1D00),
    background = Color(0xFFEEF2F6),
    onBackground = Color(0xFF171C21),
    surface = Color(0xFFEEF2F6),
    onSurface = Color(0xFF171C21),
    surfaceVariant = Color(0xFFDCE3EA),
    onSurfaceVariant = Color(0xFF414A53),
    surfaceTint = Color(0xFF00677E),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFD5DBE1),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F8FB),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE8EDF2),
    surfaceContainerHighest = Color(0xFFE1E7ED),
    outline = Color(0xFF717A83),
    outlineVariant = Color(0xFFC6CED6),
    inverseSurface = Color(0xFF2C3136),
    inverseOnSurface = Color(0xFFEEF1F4),
    inversePrimary = Color(0xFF8FE6FF),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    scrim = Color(0xFF000000),
)

/**
 * Diagrammfarben. Kategoriale Reihenfolge (Cyan, Bernstein, Magenta, Violett) mit dem
 * Paletten-Prüfskript validiert: Helligkeitsband, Chroma, Farbfehlsichtigkeit (benachbart
 * ΔE ≥ 8) und Kontrast ≥ 3:1 gegen die Kartenfläche – getrennt für Hell und Dunkel.
 * Die Heatmap nutzt wie die Excel-Vorlage eine Magenta-Skala.
 */
@Immutable
data class DiagrammFarben(
    val reihen: List<Color>,
    val nebensache: Color,
    val gitter: Color,
    val achse: Color,
    val heatNiedrig: Color,
    val heatHoch: Color,
    val heatLeer: Color,
)

val DiagrammDunkel = DiagrammFarben(
    reihen = listOf(Color(0xFF20A9D8), Color(0xFFC89006), Color(0xFFE0489F), Color(0xFF8A7AF0)),
    nebensache = Color(0xFF5B6876),
    gitter = Color(0xFF2B3542),
    achse = Color(0xFF4A5663),
    heatNiedrig = Color(0xFF3A1F44),
    heatHoch = Color(0xFFFF4FD0),
    heatLeer = Color(0xFF1E2731),
)

val DiagrammHell = DiagrammFarben(
    reihen = listOf(Color(0xFF0B84B0), Color(0xFFB07F00), Color(0xFFC42B8E), Color(0xFF6A4CE2)),
    nebensache = Color(0xFFB9C1C9),
    gitter = Color(0xFFE7E7E7),
    achse = Color(0xFFC2C2C2),
    heatNiedrig = Color(0xFFFBE1F3),
    heatHoch = Color(0xFF9C1677),
    heatLeer = Color(0xFFF3F5F8),
)

val LocalDiagrammFarben = staticCompositionLocalOf { DiagrammDunkel }

/** Farbe für berechnete Werte (in der Excel-Vorlage gelb hervorgehoben). */
val LocalBerechnetFarbe = staticCompositionLocalOf { Color(0xFFE7ED9D) }

/** Hauptfarbe je Akzent: primary, onPrimary, primaryContainer, onPrimaryContainer (dunkel / hell). */
private class AkzentFarben(val dunkel: List<Long>, val hell: List<Long>)

private fun akzentFarben(a: Akzent): AkzentFarben? = when (a) {
    Akzent.TUERKIS -> null
    Akzent.ROT -> AkzentFarben(listOf(0xFFFFB3B0, 0xFF5F1416, 0xFF6E2526, 0xFFFFDAD8), listOf(0xFFA8322D, 0xFFFFFFFF, 0xFFFFDAD6, 0xFF410003))
    Akzent.BLAU -> AkzentFarben(listOf(0xFFA8C8FF, 0xFF003062, 0xFF1F3A5F, 0xFFD6E3FF), listOf(0xFF2F5DA8, 0xFFFFFFFF, 0xFFD6E3FF, 0xFF001B3E))
    Akzent.GRUEN -> AkzentFarben(listOf(0xFF8FD9A0, 0xFF003919, 0xFF1E4A2C, 0xFFABF5BB), listOf(0xFF1F6B3A, 0xFFFFFFFF, 0xFFABF5BB, 0xFF00210B))
    Akzent.ORANGE -> AkzentFarben(listOf(0xFFFFB68A, 0xFF522300, 0xFF5E3414, 0xFFFFDBC8), listOf(0xFF9A4A12, 0xFFFFFFFF, 0xFFFFDBC8, 0xFF321200))
    Akzent.LILA -> AkzentFarben(listOf(0xFFCDBDFF, 0xFF33275E, 0xFF443A6E, 0xFFE8DDFF), listOf(0xFF6750A4, 0xFFFFFFFF, 0xFFE9DDFF, 0xFF22005D))
}

/** Hauptfarbe eines Akzents – für die Farbauswahl unter „Mehr“. */
internal fun akzentVorschau(a: Akzent, dunkel: Boolean): Color = farbschema(dunkel, a).primary

/** Farbschema mit Akzent: nur die Hauptfarbe wechselt, alles andere bleibt. */
internal fun farbschema(dunkel: Boolean, akzent: Akzent): ColorScheme {
    val basis = if (dunkel) DunkleFarben else HelleFarben
    val a = akzentFarben(akzent) ?: return basis
    val f = (if (dunkel) a.dunkel else a.hell).map { Color(it) }
    val gegen = (if (dunkel) a.hell else a.dunkel).map { Color(it) }
    return basis.copy(
        primary = f[0],
        onPrimary = f[1],
        primaryContainer = f[2],
        onPrimaryContainer = f[3],
        surfaceTint = f[0],
        inversePrimary = gegen[0],
    )
}

@Composable
fun EinsatzTheme(
    dunkel: Boolean,
    akzent: Akzent = Akzent.TUERKIS,
    schrift: Schriftgroesse = Schriftgroesse.NORMAL,
    content: @Composable () -> Unit,
) {
    val farben = farbschema(dunkel, akzent)
    val dichte = LocalDensity.current
    MaterialTheme(colorScheme = farben) {
        CompositionLocalProvider(
            LocalDiagrammFarben provides if (dunkel) DiagrammDunkel else DiagrammHell,
            LocalBerechnetFarbe provides farben.tertiary,
            // Größere Schrift zusätzlich zur Einstellung des Handys.
            LocalDensity provides Density(dichte.density, dichte.fontScale * schrift.faktor),
            content = content,
        )
    }
}
