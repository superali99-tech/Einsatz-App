package de.firstresponder.einsatzstatistik.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntSize

/*
 * Gemeinsame Bewegungen der App: Seiten wechseln ruhig. Die alte Seite wird kurz ausgeblendet,
 * die neue eingeblendet – ohne Schieben, Zoomen oder Nachfedern. Nichts wackelt, und die
 * untere Leiste bleibt stehen.
 */

/** Dauer, in der die neue Seite eingeblendet wird (Millisekunden). */
internal const val SEITE_EIN_MS = 160

/** Dauer, in der die alte Seite ausgeblendet wird (Millisekunden). */
internal const val SEITE_AUS_MS = 90

/** Neue Seite erscheint: nur kurz einblenden, ohne Bewegung. */
internal fun seiteRein(): EnterTransition =
    fadeIn(tween(SEITE_EIN_MS, delayMillis = SEITE_AUS_MS / 2, easing = LinearEasing))

/** Alte Seite verschwindet: nur schnell ausblenden, ohne Bewegung. */
internal fun seiteRaus(): ExitTransition = fadeOut(tween(SEITE_AUS_MS, easing = LinearEasing))

/** Seitenwechsel für [androidx.compose.animation.AnimatedContent]: ruhig, auch die Größe springt sofort. */
internal fun <S> AnimatedContentTransitionScope<S>.seitenWechsel(): ContentTransform =
    (seiteRein() togetherWith seiteRaus()).using(SizeTransform(clip = false) { _, _ -> snap<IntSize>() })
