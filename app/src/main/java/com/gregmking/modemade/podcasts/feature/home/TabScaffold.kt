package com.gregmking.modemade.podcasts.feature.home

import com.gregmking.modemade.podcasts.core.ui.RefreshIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppEmptyPage
import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.AppPageTop
import com.gregmking.modemade.design.api.LabeledAction
import com.gregmking.modemade.design.api.LocalPageTop
import com.gregmking.modemade.podcasts.core.design.PageSide
import com.gregmking.modemade.podcasts.core.haptics.rememberHaptics
import com.gregmking.modemade.podcasts.core.ui.MenuAction
import androidx.compose.material3.Icon
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.gregmking.modemade.design.api.AppSearchField
import com.gregmking.modemade.design.api.AppSearchState
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.IconButton

/** The app's one search, which a field at the top of a tab opens. */
val LocalAppSearch = staticCompositionLocalOf<AppSearchState> { error("No AppSearchState provided") }

/** What a tab offers beside its name ("Find a show"). [line] says it as a line of its own, for a skin that has no button there. */
class HeaderAction(@param:DrawableRes val icon: Int, val label: String, val line: String = label, val enabled: Boolean = true,
    /** Quieter, for something rarely wanted. */
    val tonal: Boolean = false, val onClick: () -> Unit)

/** How a tab's list is ordered or narrowed. [line] says how it is now; [groups] are the ways it could be. */
class TabMenu(val label: String, val line: String, val groups: List<List<MenuAction>>)

/** What the top of a tab has to say. The skin chooses how, and in what order with what the tab leads with. */
class TabHead(
    val title: String,
    /** How many things the tab holds. */
    val count: String? = null,
    /** What they add up to, such as how long they'd take. */
    val total: String? = null,
    val action: HeaderAction? = null,
    val menu: TabMenu? = null,
)

/**
 * Shared frame for the tabs. The page runs under the status bar, with the skin's search over it if it
 * keeps that at the top; then come the tab's name and [lead], the tab's content, or [empty] when
 * there's nothing yet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TabScaffold(
    head: TabHead,
    contentPadding: PaddingValues,
    onSettings: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    /** The tab's content isn't here yet, so [listState] has nothing to hold its place in. */
    loading: Boolean = false,
    /** One thing worth more than its place in the list. */
    lead: (@Composable () -> Unit)? = null,
    /** Pull to refresh, where the tab has it. */
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    empty: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit = {},
) {
    val layoutDirection = LocalLayoutDirection.current
    val haptics = rememberHaptics()
    AppPageTop(
        Modifier.fillMaxSize().padding(start = contentPadding.calculateStartPadding(layoutDirection), end = contentPadding.calculateEndPadding(layoutDirection)),
        header = {
            AppSearchField(LocalAppSearch.current, stringResource(R.string.search_hint)) {
                IconButton(onSettings) { Icon(painterResource(AppIcons.Settings), contentDescription = stringResource(R.string.settings)) }
            }
        },
    ) {
        val top = LocalPageTop.current
        // A list too short for the place it was left at would move it to the top for good.
        val whileLoading = remember { LazyListState() }
        val list: @Composable () -> Unit = { LazyColumn(
            state = if (loading) whileLoading else listState,
            contentPadding = PaddingValues(start = PageSide, end = PageSide, top = top, bottom = contentPadding.calculateBottomPadding() + 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (empty != null) item(contentType = "empty") { empty() } else {
                item(key = "head", contentType = "head") { PlatformTabHead(head, lead) }
                content()
            }
        } }
        if (onRefresh != null) {
            val state = rememberPullToRefreshState()
            PullToRefreshBox(isRefreshing = refreshing, onRefresh = { haptics.threshold(); onRefresh() }, modifier = Modifier.fillMaxSize(), state = state,
                indicator = { RefreshIndicator(state, refreshing, Modifier.align(Alignment.TopCenter).padding(top = top)) }) { list() }
        } else {
            list()
        }
    }
}

/** A page with nothing in it yet: a short explanation, and the way to fill it. */
@Composable
fun EmptyState(title: String, message: String, action: HeaderAction? = null, scene: EmptyScene = EmptyScene.Queue) {
    val haptics = rememberHaptics()
    AppEmptyPage(title, message, action?.let { LabeledAction(it.label, { haptics.press(); it.onClick() }, it.enabled) },
        scene, Modifier.padding(top = 24.dp))
}
