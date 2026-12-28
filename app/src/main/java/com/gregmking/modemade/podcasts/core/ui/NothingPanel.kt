package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gregmking.modemade.design.api.AppSurface
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.R

/** Native Nothing-style docked panel, with backdrop/back/handle dismissal and bounded scrolling. */
@Composable
internal fun NothingPanel(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val cancel = stringResource(R.string.cancel)
    val tokens = Modemade.tokens
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.BottomCenter) {
            val height = maxHeight * .92f
            Box(Modifier.matchParentSize().clickable(role = Role.Button, onClickLabel = cancel, onClick = onDismiss))
            AppSurface(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).widthIn(max = 640.dp).fillMaxWidth().heightIn(max = height)) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    var offset by remember { mutableFloatStateOf(0f) }
                    val threshold = with(LocalDensity.current) { 32.dp.toPx() }
                    val drag = rememberDraggableState { offset += it }
                    Box(Modifier.fillMaxWidth().height(36.dp).draggable(drag, Orientation.Vertical,
                        onDragStarted = { offset = 0f }, onDragStopped = { if (offset > threshold || it > 900f) onDismiss(); offset = 0f })
                        .clickable(role = Role.Button, onClickLabel = cancel, onClick = onDismiss), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(40.dp, 4.dp).background(tokens.colors.outline, CircleShape))
                    }
                    content()
                }
            }
        }
    }
}
