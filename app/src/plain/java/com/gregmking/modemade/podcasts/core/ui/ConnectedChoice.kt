package com.gregmking.modemade.podcasts.core.ui

import com.gregmking.modemade.design.api.AppChoice
import com.gregmking.modemade.design.api.Choice as UiChoice
import androidx.annotation.DrawableRes
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** The skin's choice control, picking one of a few options that sit beside a list's count. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectedChoice(options: List<Choice>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    AppChoice(options.map { option ->
        val iconSlot: com.gregmking.modemade.design.api.UiSlot? =
            option.icon?.let { icon -> { SkinGlyph(icon) } }
        UiChoice(option.label, icon = iconSlot, iconOnly = option.icon != null)
    }, selected, onSelect, modifier)
}

/** Button [index] of [count] in a connected group, for groups whose buttons work separately. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConnectedToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    iconOnly: Boolean = false,
) {
    SkinToggleAction(label, checked, onCheckedChange, modifier, icon, iconOnly)
}
