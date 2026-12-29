package com.gregmking.modemade.podcasts.core.design

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Light or dark icons in the status bar, and with [navigation] in the navigation bar, while this is shown; then as they were. */
@Composable
internal fun SystemBarIcons(lightIcons: Boolean, navigation: Boolean = true) {
    val view = LocalView.current
    DisposableEffect(view, lightIcons, navigation) {
        val controller = (view.context as? Activity)?.window?.let { WindowCompat.getInsetsController(it, view) }
        val status = controller?.isAppearanceLightStatusBars
        val bar = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = !lightIcons
        if (navigation) controller?.isAppearanceLightNavigationBars = !lightIcons
        onDispose {
            if (status != null) controller.isAppearanceLightStatusBars = status
            if (navigation && bar != null) controller.isAppearanceLightNavigationBars = bar
        }
    }
}
