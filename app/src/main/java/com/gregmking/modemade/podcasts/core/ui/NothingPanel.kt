package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gregmking.modemade.design.api.AppPanel
import com.gregmking.modemade.podcasts.R

/** The shared panel from the bottom edge, for the sheets that are Material's own on Pixel. */
@Composable
internal fun NothingPanel(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    AppPanel(onDismiss, stringResource(R.string.close), content = content)
