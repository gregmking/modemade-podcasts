package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.design.api.Choice as UiChoice
import androidx.annotation.DrawableRes

/** One of a [ConnectedChoice]'s options: its [label], drawn as [icon] when it has one. */
class Choice(val label: String, @param:DrawableRes val icon: Int? = null)
