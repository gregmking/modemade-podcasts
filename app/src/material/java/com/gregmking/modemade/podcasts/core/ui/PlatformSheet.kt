package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.material.belowStatusBar
import androidx.compose.ui.Modifier

/** A sheet from the bottom edge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlatformSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.belowStatusBar(), containerColor = MaterialTheme.colorScheme.surfaceContainerLow, content = content)
