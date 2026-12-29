package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.page

/** The page's name stands large under the bar, and shrinks into it as the page scrolls. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlatformPage(title: String, detail: String?, large: Boolean, onBack: () -> Unit, modifier: Modifier, actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit) {
    val page = MaterialTheme.colorScheme.page
    val back: @Composable () -> Unit = {
        IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) { Icon(painterResource(AppIcons.ArrowBack), contentDescription = stringResource(R.string.back)) }
    }
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
    val colors = TopAppBarDefaults.topAppBarColors(containerColor = page, scrolledContainerColor = page)
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (large) {
            val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
                LargeFlexibleTopAppBar(title = { Text(title, Modifier.semantics { heading() }) }, subtitle = detail?.let { { Text(it) } },
                    navigationIcon = back, actions = actions, windowInsets = insets, colors = colors, scrollBehavior = scroll)
                content()
            }
        } else Column(Modifier.fillMaxSize()) {
            TopAppBar(title = {
                Column {
                    if (title.isNotEmpty()) Text(title, Modifier.semantics { heading() })
                    detail?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }, navigationIcon = back, actions = actions, windowInsets = insets, colors = colors)
            content()
        }
    }
}
