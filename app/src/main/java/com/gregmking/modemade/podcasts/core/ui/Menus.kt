package com.gregmking.modemade.podcasts.core.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable

/** One item of a [GroupedMenu]. */
class MenuAction(
    @param:StringRes val label: Int,
    /** None leaves its space empty, such as beside the options that aren't chosen. */
    @param:DrawableRes val icon: Int?,
    /** A second line under the label, such as a running timer. */
    val supporting: (@Composable () -> Unit)? = null,
    /** On or off by itself, rather than one of a few. */
    val toggles: Boolean = false,
    val onClick: () -> Unit,
)
