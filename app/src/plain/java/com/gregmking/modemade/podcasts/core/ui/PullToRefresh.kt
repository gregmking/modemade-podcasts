package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppBusyMark
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.motion.Motion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** How far a list has to be pulled, at half the finger's speed. The sign rests there while it refreshes. */
private val Threshold = 80.dp

/**
 * A list to pull down to refresh. Dots light as far as it's pulled, and then go round. [top] is what covers
 * its top, which they come out from under.
 */
@Composable
fun PullToRefresh(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, top: Dp = 0.dp, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val threshold = with(LocalDensity.current) { Threshold.toPx() }
    val latestRefreshing by rememberUpdatedState(refreshing)
    val latestRefresh by rememberUpdatedState(onRefresh)
    val settle by rememberUpdatedState(Motion.component<Float>())
    val pull = remember(scope, threshold) { Pull(scope, threshold, { latestRefreshing }, { latestRefresh() }, { settle }) }
    LaunchedEffect(pull, refreshing) { pull.rest(refreshing) }
    Box(modifier.nestedScroll(pull)) {
        content()
        // Clipped, so that it comes out from under what covers the top. As tall as the furthest it's pulled.
        Box(Modifier.align(Alignment.TopCenter).padding(top = top).height(Threshold * 2).clipToBounds()) {
            Box(Modifier.graphicsLayer { translationY = pull.fraction * threshold - size.height }.size(40.dp)
                .background(Modemade.tokens.colors.raised, CircleShape), contentAlignment = Alignment.Center) {
                AppBusyMark(label = if (refreshing) stringResource(R.string.refreshing) else null,
                    progress = if (refreshing) null else ({ pull.fraction.coerceIn(0f, 1f) }), size = 22.dp, color = Modemade.tokens.colors.onRaised)
            }
        }
    }
}

/** Follows the finger once the list is at its top. */
private class Pull(
    private val scope: CoroutineScope,
    private val threshold: Float,
    private val refreshing: () -> Boolean,
    private val onRefresh: () -> Unit,
    private val settle: () -> FiniteAnimationSpec<Float>,
) : NestedScrollConnection {
    private val shown = Animatable(0f)
    /** The finger's own way, in pixels. */
    private var pulled = 0f

    /** 1 at the threshold. */
    val fraction: Float get() = shown.value

    suspend fun rest(refreshing: Boolean) { shown.animateTo(if (refreshing) 1f else 0f, settle()) }

    private fun drag(by: Float): Float {
        if (refreshing()) return 0f
        val next = (pulled + by).coerceAtLeast(0f)
        val used = next - pulled
        pulled = next
        // Now, not on a later frame, where it would undo what letting go started.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { shown.snapTo(resisted(pulled * 0.5f / threshold)) }
        return used
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput && available.y < 0f && pulled > 0f) Offset(0f, drag(available.y)) else Offset.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput && available.y > 0f) Offset(0f, drag(available.y)) else Offset.Zero

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (pulled <= 0f) return Velocity.Zero
        val far = pulled * 0.5f > threshold
        pulled = 0f
        if (far && !refreshing()) onRefresh()
        // If it does start to refresh, the sign goes to its place from wherever this has got to.
        scope.launch { rest(refreshing()) }
        return if (available.y > 0f) Velocity(0f, available.y) else Velocity.Zero
    }

    /** Past the threshold it gives less and less, and stops at twice as far. */
    private fun resisted(at: Float): Float {
        if (at <= 1f) return at
        val over = (at - 1f).coerceAtMost(2f)
        return 1f + over - over * over / 4f
    }
}
