package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.design.api.AppBusyMark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconButtonShapes
import androidx.compose.material3.IconToggleButtonColors
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.AlertDialog as M3AlertDialog
import androidx.compose.material3.Button as M3Button
import androidx.compose.material3.FilledIconButton as M3FilledIconButton
import androidx.compose.material3.FilledTonalButton as M3FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton as M3FilledTonalIconButton
import androidx.compose.material3.FilterChip as M3FilterChip
import androidx.compose.material3.IconButton as M3IconButton
import androidx.compose.material3.IconToggleButton as M3IconToggleButton
import androidx.compose.material3.LoadingIndicator as M3LoadingIndicator
import androidx.compose.material3.TextButton as M3TextButton

/*
 * The app's ordinary controls, under Material's names so that a screen reads the same in any skin.
 * This skin draws the Material control.
 */

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonDefaults.shapes(), colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    content: @Composable () -> Unit) {
    M3IconButton(onClick, shapes, modifier, enabled, colors, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconToggleButton(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconToggleButtonShapes = IconButtonDefaults.toggleableShapes(),
    colors: IconToggleButtonColors = IconButtonDefaults.iconToggleButtonColors(), content: @Composable () -> Unit) {
    M3IconToggleButton(checked, onCheckedChange, shapes, modifier, enabled, colors, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilledTonalIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    shapes: IconButtonShapes = IconButtonDefaults.shapes(), colors: IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(),
    content: @Composable () -> Unit) {
    M3FilledTonalIconButton(onClick, shapes, modifier, enabled, colors, content = content)
}

@Composable
fun FilledIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = IconButtonDefaults.filledShape,
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(), interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit) {
    M3FilledIconButton(onClick, modifier, enabled, shape, colors, interactionSource, content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(),
    content: @Composable RowScope.() -> Unit) {
    M3TextButton(onClick, shapes, modifier, enabled, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Button(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(),
    colors: ButtonColors? = null, contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) {
    M3Button(onClick, shapes, modifier, enabled, colors ?: ButtonDefaults.buttonColors(), contentPadding = contentPadding,
        interactionSource = interactionSource, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilledTonalButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shapes: ButtonShapes = ButtonDefaults.shapes(),
    colors: ButtonColors? = null, contentPadding: PaddingValues = ButtonDefaults.ContentPadding, interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit) {
    M3FilledTonalButton(onClick, shapes, modifier, enabled, colors ?: ButtonDefaults.filledTonalButtonColors(), contentPadding = contentPadding,
        interactionSource = interactionSource, content = content)
}

@Composable
fun AlertDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, title: @Composable () -> Unit, text: @Composable () -> Unit,
    modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null, properties: DialogProperties = DialogProperties()) {
    M3AlertDialog(onDismissRequest, confirmButton, modifier, dismissButton, title = title,
        // Long words or a form scroll, and the buttons stay in reach.
        text = { Box(Modifier.verticalScroll(rememberScrollState())) { text() } }, properties = properties)
}

/** One of several choices, such as a season. */
@Composable
fun FilterChip(selected: Boolean, onClick: () -> Unit, label: @Composable () -> Unit, modifier: Modifier = Modifier, leadingIcon: (@Composable () -> Unit)? = null) {
    M3FilterChip(selected, onClick, label, modifier, leadingIcon = leadingIcon)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingIndicator(modifier: Modifier = Modifier, color: Color = LoadingIndicatorDefaults.indicatorColor) {
    M3LoadingIndicator(modifier, color)
}

/** What comes down when a list is pulled. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RefreshIndicator(state: PullToRefreshState, refreshing: Boolean, modifier: Modifier = Modifier) =
    Box(modifier) { PullToRefreshDefaults.LoadingIndicator(state, refreshing) }

/** How far a download is, around the cross that stops it. [progress] is 0 until there's something to measure. */
@Composable
fun DownloadMark(progress: Float, cancel: String) = Box(contentAlignment = Alignment.Center) {
    AppBusyMark(label = cancel, progress = if (progress > 0f) ({ progress }) else null, size = 28.dp)
    Icon(painterResource(AppIcons.Close), null, Modifier.size(12.dp))
}
