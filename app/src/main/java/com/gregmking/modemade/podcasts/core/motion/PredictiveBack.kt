package com.gregmking.modemade.podcasts.core.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween

/**
 * Predictive back, from Android's predictive back design guidance (developer.android.com,
 * "Predictive back design").
 *
 * A back swipe between full-screen pages: the page you leave shrinks from 100% to 90% and
 * the page you return to from 110% to 100%, with a fade through between them: the leaving
 * page is gone by 35% of the swipe, and the returning one fades in from there. The swipe
 * seeks these, so each value follows its share of the swipe.
 */
object PredictiveBack {
    /** The guidance's curve for a swipe's progress, the one SystemUI and Material 3 use. */
    private val easing: Easing = CubicBezierEasing(0.1f, 0.1f, 0f, 1f)

    /** A back swipe's progress eased for display, rather than used as it comes. */
    fun transform(progress: Float): Float = easing.transform(progress)

    /** The whole transition; the swipe's progress is a fraction of it. */
    private const val DURATION_MS = 300

    /** Where the fade through turns: the leaving page has faded out, the returning one starts. */
    private const val FADE_THROUGH_AT = 0.35f
    private const val FADE_THROUGH_MS = (DURATION_MS * FADE_THROUGH_AT).toInt()

    const val EXIT_SCALE = 0.9f
    const val ENTER_SCALE = 1.1f

    fun <T> scale(): FiniteAnimationSpec<T> = tween(DURATION_MS, easing = easing)
    fun <T> fadeOut(): FiniteAnimationSpec<T> = tween(FADE_THROUGH_MS, easing = LinearEasing)
    fun <T> fadeIn(): FiniteAnimationSpec<T> =
        tween(DURATION_MS - FADE_THROUGH_MS, delayMillis = FADE_THROUGH_MS, easing = LinearEasing)
}
