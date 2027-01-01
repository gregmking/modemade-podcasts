package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gregmking.modemade.design.api.Modemade

/** A question with fields of its own, on a card over the bottom of the screen where a thumb reaches it. */
@Composable
fun AlertDialog(onDismissRequest: () -> Unit, confirmButton: @Composable () -> Unit, title: @Composable () -> Unit, text: @Composable () -> Unit,
    modifier: Modifier = Modifier, dismissButton: (@Composable () -> Unit)? = null, properties: DialogProperties = DialogProperties()) {
    val own = DialogProperties(properties.dismissOnBackPress, properties.dismissOnClickOutside, properties.securePolicy, usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    Dialog(onDismissRequest, own) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), Alignment.BottomCenter) {
            if (properties.dismissOnClickOutside) Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { onDismissRequest() } })
            Ink(Modemade.tokens.colors.onSurface) {
                Column(modifier.padding(horizontal = 12.dp).padding(bottom = 16.dp).widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Modemade.tokens.colors.surface)
                    .pointerInput(Unit) { detectTapGestures {} }.padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 14.dp), Arrangement.spacedBy(12.dp)) {
                    Styled(Modemade.tokens.typography.headline) { Box(Modifier.semantics { heading() }) { title() } }
                    Styled(Modemade.tokens.typography.body) {
                        Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { text() }
                    }
                    if (LocalDensity.current.fontScale >= 1.5f) {
                        Box(Modifier.fillMaxWidth(), Alignment.Center) { confirmButton() }
                        dismissButton?.let { Box(Modifier.fillMaxWidth(), Alignment.Center) { it() } }
                    } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        dismissButton?.let { Box(Modifier.weight(1f), Alignment.Center) { it() } }
                        Box(Modifier.weight(1f), Alignment.Center) { confirmButton() }
                    }
                }
            }
        }
    }
}
