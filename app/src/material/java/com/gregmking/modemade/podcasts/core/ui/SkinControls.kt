package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.design.api.AppBusyMark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.Icon as M3Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text as M3Text
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.runtime.Composable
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

/** The page's ink here: a button or a card gives what is on it one of its own. */
@Composable
internal fun currentInk(): Color = LocalContentColor.current

@Composable
fun Text(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified, style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null, maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true) =
    M3Text(text, modifier, color, style = style, textAlign = textAlign, maxLines = maxLines, overflow = overflow, softWrap = softWrap)

@Composable
fun Text(text: AnnotatedString, modifier: Modifier = Modifier, color: Color = Color.Unspecified, style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null, maxLines: Int = Int.MAX_VALUE, overflow: TextOverflow = TextOverflow.Clip, softWrap: Boolean = true) =
    M3Text(text, modifier, color, style = style, textAlign = textAlign, maxLines = maxLines, overflow = overflow, softWrap = softWrap)

@Composable
fun Icon(painter: Painter, contentDescription: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) =
    M3Icon(painter, contentDescription, modifier, tint)

@Composable
fun Surface(modifier: Modifier = Modifier, shape: Shape = RectangleShape, color: Color = MaterialTheme.colorScheme.surface, content: @Composable () -> Unit) =
    M3Surface(modifier, shape, color, content = content)

/** A surface to tap. */
@Composable
fun Surface(onClick: () -> Unit, modifier: Modifier = Modifier, shape: Shape = RectangleShape, color: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(color), content: @Composable () -> Unit) =
    M3Surface(onClick, modifier, shape = shape, color = color, contentColor = contentColor, content = content)

/** [ink] is for its icon, where the page's own can't be read. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, ink: Color = Color.Unspecified, content: @Composable () -> Unit) {
    val colors = if (ink.isSpecified) IconButtonDefaults.iconButtonColors(contentColor = ink) else IconButtonDefaults.iconButtonColors()
    M3IconButton(onClick, IconButtonDefaults.shapes(), modifier, enabled, colors, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IconToggleButton(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    M3IconToggleButton(checked, onCheckedChange, IconButtonDefaults.toggleableShapes(), modifier, enabled, content = content)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FilledTonalIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    container: Color = Color.Unspecified, ink: Color = Color.Unspecified, content: @Composable () -> Unit) {
    val colors = if (container.isSpecified) IconButtonDefaults.filledTonalIconButtonColors(container, ink) else IconButtonDefaults.filledTonalIconButtonColors()
    M3FilledTonalIconButton(onClick, IconButtonDefaults.shapes(), modifier, enabled, colors, content = content)
}

@Composable
fun FilledIconButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, shape: Shape = IconButtonDefaults.filledShape,
    container: Color = Color.Unspecified, ink: Color = Color.Unspecified, interactionSource: MutableInteractionSource? = null, content: @Composable () -> Unit) {
    val colors = if (container.isSpecified) IconButtonDefaults.filledIconButtonColors(container, ink) else IconButtonDefaults.filledIconButtonColors()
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

/** A list to pull down to refresh. [top] is what covers its top, which the sign comes out from under. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PullToRefresh(refreshing: Boolean, onRefresh: () -> Unit, modifier: Modifier = Modifier, top: Dp = 0.dp, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(refreshing, onRefresh, modifier, state, indicator = {
        Box(Modifier.align(Alignment.TopCenter).padding(top = top)) { PullToRefreshDefaults.LoadingIndicator(state, refreshing) }
    }) { content() }
}

/** How far a download is, around the cross that stops it. [progress] is 0 until there's something to measure. */
@Composable
fun DownloadMark(progress: Float, cancel: String) = Box(contentAlignment = Alignment.Center) {
    AppBusyMark(label = cancel, progress = if (progress > 0f) ({ progress }) else null, size = 28.dp)
    M3Icon(painterResource(AppIcons.Close), null, Modifier.size(12.dp))
}
