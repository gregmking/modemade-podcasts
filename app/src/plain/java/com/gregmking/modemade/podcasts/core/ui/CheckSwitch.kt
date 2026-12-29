package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.api.AppSwitch

/**
 * The skin's switch. Pass a null [onCheckedChange] when the whole row
 * toggles, so the switch is drawn but not a second touch and TalkBack target.
 */
@Composable
fun CheckSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?) {
    AppSwitch(checked, onCheckedChange)
}
