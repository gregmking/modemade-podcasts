package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.AppBarWithSearch
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import com.gregmking.modemade.podcasts.core.ui.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import kotlinx.coroutines.launch
import androidx.compose.material3.rememberContainedSearchBarState

/** Search opens out of the bar over the tabs, into the whole screen. */
@Stable
class SearchDoor(internal val bar: SearchBarState) {
    val isOpen: Boolean get() = bar.currentValue == SearchBarValue.Expanded
    suspend fun open() = bar.animateToExpanded()
    suspend fun close() = bar.animateToCollapsed()
}

@Composable
internal fun rememberSearchDoor(): SearchDoor {
    val bar = rememberContainedSearchBarState()
    return remember(bar) { SearchDoor(bar) }
}

/** The top of every tab in a skin that keeps search there: the search bar, with Settings beside it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PodcastSearchBar(onSettings: () -> Unit) {
    val search = LocalPodcastSearch.current
    AppBarWithSearch(
        state = search.door.bar,
        inputField = { SearchField(search) },
        actions = {
            IconButton(onClick = onSettings, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(AppIcons.Settings), contentDescription = stringResource(R.string.settings)) }
        },
        colors = SearchBarDefaults.appBarWithSearchColors(
            searchBarColors = SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            appBarContainerColor = Color.Transparent),
        // The page's top already keeps clear of the status bar.
        windowInsets = WindowInsets(0),
    )
}

/** The whole-screen view, with the same field at its top. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlatformSearchWindow(search: PodcastSearch, record: () -> Unit, results: @Composable () -> Unit) {
    // Search opens in a window of its own, which picks light or dark status bar icons from this color.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        ExpandedFullScreenContainedSearchBar(
            state = search.door.bar,
            inputField = { SearchField(search, open = true, record) },
            colors = SearchBarDefaults.containedColors(search.door.bar),
            // Results scroll behind the system navigation, as on the other pages.
            windowInsets = { SearchBarDefaults.fullScreenWindowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal) },
        ) {
            results()
        }
    }
}

/** The query field, in both the bar and the view: back arrow and clear button while expanded. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchField(search: PodcastSearch, open: Boolean = false, record: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val expanded = search.door.bar.currentValue == SearchBarValue.Expanded
    SearchBarDefaults.InputField(
        textFieldState = search.field,
        searchBarState = search.door.bar,
        colors = if (open) SearchBarDefaults.containedColors(search.door.bar).inputFieldColors else SearchBarDefaults.inputFieldColors(),
        onSearch = { record(); keyboard?.hide() },
        placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = {
            if (expanded) {
                IconButton(onClick = { scope.launch { search.collapse() } }, shapes = IconButtonDefaults.shapes()) {
                    Icon(painterResource(AppIcons.ArrowBack), contentDescription = stringResource(R.string.back))
                }
            } else {
                Icon(painterResource(AppIcons.Search), contentDescription = null)
            }
        },
        trailingIcon = {
            AnimatedVisibility(
                visible = expanded && search.field.text.isNotEmpty(),
                enter = scaleIn(Motion.component(), initialScale = 0.7f) + fadeIn(Motion.fade()),
                exit = scaleOut(Motion.component(), targetScale = 0.7f) + fadeOut(Motion.fade()),
            ) {
                IconButton(onClick = { search.field.clearText() }, shapes = IconButtonDefaults.shapes()) {
                    Icon(painterResource(AppIcons.Close), contentDescription = stringResource(R.string.clear))
                }
            }
        },
    )
}

/** Follows a show found in search, or stops following it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun FollowToggle(followed: Boolean, onChange: (Boolean) -> Unit) = FilledTonalIconToggleButton(followed, onChange, shapes = IconButtonDefaults.toggleableShapes()) {
    Icon(
        painterResource(if (followed) AppIcons.Check else AppIcons.Add),
        contentDescription = stringResource(if (followed) R.string.following else R.string.follow),
    )
}
