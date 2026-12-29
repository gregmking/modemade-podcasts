package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.gregmking.modemade.podcasts.core.design.MATERIAL_SCREENS

/**
 * Lets a list below collapse the page's large top bar. The Nothing look has no such bar, and with
 * none to say how far it collapses, [behavior] would take every upward scroll and the list would
 * never move.
 */
@OptIn(ExperimentalMaterial3Api::class)
internal fun Modifier.collapsesTopBar(behavior: TopAppBarScrollBehavior): Modifier =
    if (!MATERIAL_SCREENS) this else nestedScroll(behavior.nestedScrollConnection)
