package com.gregmking.modemade.podcasts.core.design

import androidx.compose.ui.graphics.luminance
import com.gregmking.modemade.design.api.UiColors

/** True for the colors of a dark theme. */
internal val UiColors.isDark: Boolean get() = page.luminance() < 0.5f
