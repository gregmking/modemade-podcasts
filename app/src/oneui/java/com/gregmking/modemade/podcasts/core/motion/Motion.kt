package com.gregmking.modemade.podcasts.core.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.Modemade

private val OneUiEasing = CubicBezierEasing(0.22f, 0.25f, 0f, 1f)

/** Named motion tokens. Everything starts fast and comes to rest slowly, large surfaces over a longer time. */
object Motion {
    @Composable private fun <T> eased(share: Float): FiniteAnimationSpec<T> =
        tween((Modemade.tokens.motion.standard.inWholeMilliseconds * share).toInt(), easing = OneUiEasing)

    /** Large surfaces: Now Playing sheet, screen transitions, container transforms. */
    @Composable fun <T> surface(): FiniteAnimationSpec<T> = eased(1.3f)

    /** Small components: toggles, a row settling back. */
    @Composable fun <T> component(): FiniteAnimationSpec<T> = eased(1f)

    /** Color and fade changes. */
    @Composable fun <T> color(): FiniteAnimationSpec<T> = eased(1f)

    /** Quick fades for small elements. */
    @Composable fun <T> fade(): FiniteAnimationSpec<T> = eased(0.6f)
}
