package com.gregmking.modemade.podcasts.core.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker

/** Whether a fold or hinge splits the window in two right now. */
@Composable
internal fun foldSeparates(): Boolean {
    val activity = LocalActivity.current ?: return false
    val layout by remember(activity) { WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity) }.collectAsState(null)
    return layout?.displayFeatures.orEmpty().any { it is FoldingFeature && it.isSeparating }
}
