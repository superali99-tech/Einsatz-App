package de.firstresponder.einsatzstatistik.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset

/*
 * Gemeinsame Bewegungen der App: Beim Öffnen einer Seite gleitet sie aus der Tipp-Richtung
 * herein und federt dabei sichtbar nach („wackelt“). Leisten – vor allem die untere
 * Navigation – bleiben dabei ruhig stehen.
 */

/** Dämpfung der Seiten-Feder: unter 1 schwingt sie nach, 0,5 ergibt ein deutliches, kurzes Wackeln. */
internal const val SEITE_DAEMPFUNG = 0.5f

/** Steifigkeit der Seiten-Feder: nach etwa einer halben Sekunde ist die Seite in Ruhe. */
internal const val SEITE_STEIFIGKEIT = 300f

/** Neue Seite kommt herein: von der Seite, leicht vergrößernd, mit Nachfedern. */
internal fun seiteRein(vorwaerts: Boolean): EnterTransition {
    val richtung = if (vorwaerts) 1 else -1
    return slideInHorizontally(
        spring(dampingRatio = SEITE_DAEMPFUNG, stiffness = SEITE_STEIFIGKEIT, visibilityThreshold = IntOffset.VisibilityThreshold),
    ) { breite -> richtung * breite / 5 } +
        fadeIn(tween(200, delayMillis = 30)) +
        scaleIn(spring(dampingRatio = 0.45f, stiffness = SEITE_STEIFIGKEIT), initialScale = 0.94f)
}

/** Alte Seite geht: schnell und ohne Federn, damit nichts unruhig wirkt. */
internal fun seiteRaus(vorwaerts: Boolean): ExitTransition {
    val richtung = if (vorwaerts) 1 else -1
    return slideOutHorizontally(tween(180, easing = FastOutLinearInEasing)) { breite -> -richtung * breite / 7 } +
        fadeOut(tween(140))
}

/** Seitenwechsel für [androidx.compose.animation.AnimatedContent]. */
internal fun <S> AnimatedContentTransitionScope<S>.seitenWechsel(vorwaerts: Boolean): ContentTransform =
    (seiteRein(vorwaerts) togetherWith seiteRaus(vorwaerts)).using(SizeTransform(clip = false))
