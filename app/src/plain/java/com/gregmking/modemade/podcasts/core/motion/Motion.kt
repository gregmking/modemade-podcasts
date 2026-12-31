package com.gregmking.modemade.podcasts.core.motion

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.Modemade

/** Named motion tokens. Everything moves the skin's one way: a short time in a straight line, then a stop. */
object Motion {
    @Composable private fun <T> straight(): FiniteAnimationSpec<T> =
        tween(Modemade.tokens.motion.standard.inWholeMilliseconds.toInt(), easing = LinearEasing)

    /** Large surfaces: Now Playing sheet, screen transitions, container transforms. */
    @Composable fun <T> surface(): FiniteAnimationSpec<T> = straight()

    /** Small components: toggles, a row settling back. */
    @Composable fun <T> component(): FiniteAnimationSpec<T> = straight()

    /** Color and fade changes. */
    @Composable fun <T> color(): FiniteAnimationSpec<T> = straight()

    /** Quick fades for small elements. */
    @Composable fun <T> fade(): FiniteAnimationSpec<T> = straight()
}
