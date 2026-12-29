package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A sheet from the bottom edge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlatformSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.belowStatusBar(), containerColor = MaterialTheme.colorScheme.surfaceContainerLow, content = content)

/**
 * Keeps a sheet below the status bar. Left to itself, a sheet makes room for the status bar inside, more
 * the further up it is, so it grows as it opens. When that takes it to the full height of the screen, its
 * opening animation never ends, and until it does the sheet takes every touch: the list doesn't scroll to
 * its end and taps do nothing.
 */
internal fun Modifier.belowStatusBar(): Modifier = statusBarsPadding()
