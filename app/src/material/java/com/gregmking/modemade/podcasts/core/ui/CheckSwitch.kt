package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.runtime.Composable
import com.gregmking.modemade.design.material.MaterialCheckSwitch

/**
 * M3 switch with a check in the thumb when on. Pass a null [onCheckedChange] when the whole row
 * toggles, so the switch is drawn but not a second touch and TalkBack target.
 */
@Composable
fun CheckSwitch(checked: Boolean, onCheckedChange: ((Boolean) -> Unit)?) = MaterialCheckSwitch(checked, onCheckedChange)
