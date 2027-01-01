package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.motion.Motion
import kotlin.math.roundToInt

/**
 * Back and what else there is to press stay at the top. A [large] page has its name in the middle under them, and once
 * that has moved up out of sight, beside Back.
 */
@Composable
internal fun PlatformPage(title: String, detail: String?, large: Boolean, onBack: () -> Unit, modifier: Modifier, actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit) {
    val type = Modemade.tokens.typography
    val quiet = Modemade.tokens.colors.secondaryText
    var tall by remember { mutableIntStateOf(0) }
    var folded by rememberSaveable { mutableFloatStateOf(0f) }
    val away = large && tall > 0 && folded >= tall
    val shown by animateFloatAsState(if (away) 1f else 0f, Motion.fade(), label = "page-title")
    // The name leaves before the list moves, and is the last to come back.
    val fold = remember {
        object : NestedScrollConnection {
            fun take(y: Float): Offset {
                val before = folded
                folded = (folded - y).coerceIn(0f, tall.toFloat())
                return Offset(0f, before - folded)
            }
            override fun onPreScroll(available: Offset, source: NestedScrollSource) = if (available.y < 0f) take(available.y) else Offset.Zero
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) = if (available.y > 0f) take(available.y) else Offset.Zero
        }
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column((if (large) Modifier.widthIn(max = 720.dp).nestedScroll(fold) else Modifier).fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = PageSide), verticalAlignment = Alignment.CenterVertically) {
                AppIconButton(UiSymbol.Back, stringResource(R.string.back), onBack)
                if (large) AppStyledText(title, type.headline, Modifier.weight(1f).padding(horizontal = 8.dp).graphicsLayer { alpha = shown }.clearAndSetSemantics {}, maxLines = 1)
                else Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    if (title.isNotEmpty()) AppStyledText(title, type.headline, Modifier.semantics { heading() }, maxLines = 1)
                    detail?.let { AppStyledText(it, type.supporting, color = quiet, maxLines = 1) }
                }
                actions()
            }
            if (large) Column(Modifier.fillMaxWidth().clipToBounds().layout { measurable, constraints ->
                val whole = measurable.measure(constraints)
                if (tall != whole.height) tall = whole.height
                val up = folded.roundToInt().coerceAtMost(whole.height)
                layout(whole.width, whole.height - up) { whole.place(0, -up) }
            }.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AppStyledText(title, type.hero, Modifier.semantics { heading() }, align = TextAlign.Center)
                detail?.let { AppStyledText(it, type.supporting.copy(fontSize = 15.sp), Modifier.padding(top = 4.dp), quiet, align = TextAlign.Center) }
            }
            content()
        }
    }
}
