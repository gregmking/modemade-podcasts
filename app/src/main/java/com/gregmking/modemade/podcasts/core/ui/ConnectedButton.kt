package com.gregmking.modemade.podcasts.core.ui

import androidx.annotation.DrawableRes

/** One half of a [ConnectedButtons] pair. */
class ConnectedButton(
    @param:DrawableRes val icon: Int,
    val label: String,
    val onClick: () -> Unit,
)
