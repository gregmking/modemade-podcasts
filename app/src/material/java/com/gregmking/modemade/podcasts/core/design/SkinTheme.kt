package com.gregmking.modemade.podcasts.core.design

import com.gregmking.modemade.design.api.ModemadeTheme
import com.gregmking.modemade.design.api.ThemeMode as SharedThemeMode
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/** Wallpaper colors (always available on our minSdk 33), Google Sans Flex, and Material 3 Expressive's springs. */
@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SkinTheme(mode: ThemeMode, dark: Boolean, wallpaperColors: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    ModemadeTheme(SelectedSkin, SharedThemeMode.valueOf(mode.name)) {
        MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive(), typography = AppTypography, content = content)
    }
}
