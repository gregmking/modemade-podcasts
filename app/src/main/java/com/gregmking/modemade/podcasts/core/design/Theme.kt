package com.gregmking.modemade.podcasts.core.design

import android.app.Activity
import com.gregmking.modemade.design.api.ThemeMode as SharedThemeMode
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** The user's theme choice, from Settings. */
enum class ThemeMode { System, Light, Dark }

/**
 * App-wide theme: the skin's, in the light or dark one you chose.
 */
@Composable
fun PodcastsTheme(
    mode: ThemeMode = ThemeMode.System,
    nothingWallpaperColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    // System bar icons follow the app's theme, which can differ from the phone's.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).run {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    SkinTheme(mode, dark, nothingWallpaperColors, content)
}
