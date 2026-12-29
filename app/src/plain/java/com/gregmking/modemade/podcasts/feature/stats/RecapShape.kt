package com.gregmking.modemade.podcasts.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.gregmking.modemade.design.api.Modemade

/** What a page's big number stands on: the skin's own card. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun BoxScope.RecapShape(page: Int, size: Dp) =
    Box(Modifier.align(Alignment.Center).size(size).background(Modemade.tokens.colors.selected, Modemade.tokens.shapes.surface))
