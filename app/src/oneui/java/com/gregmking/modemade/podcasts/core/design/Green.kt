package com.gregmking.modemade.podcasts.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.gregmking.modemade.design.api.Modemade

/** The app's own color, for signs and charts. What can be pressed is blue, as everywhere on the phone. */
@Composable
@ReadOnlyComposable
internal fun podcastsGreen(): Color = if (Modemade.tokens.colors.page.luminance() < 0.5f) Color(0xFF6FD99B) else Color(0xFF0C7A40)
