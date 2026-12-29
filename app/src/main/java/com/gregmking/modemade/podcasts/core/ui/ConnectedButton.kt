package com.gregmking.modemade.podcasts.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.runtime.getValue
import com.gregmking.modemade.podcasts.core.haptics.Haptics

/** One half of a [ConnectedButtons] pair. */
class ConnectedButton(
    @param:DrawableRes val icon: Int,
    val label: String,
    val feedback: (Haptics) -> Unit = { it.press() },
    val onClick: () -> Unit,
)
