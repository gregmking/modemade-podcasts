package com.gregmking.modemade.podcasts.core.design

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

internal class NothingWallpaperPreference(private val preferences: SharedPreferences) {
    var enabled by mutableStateOf(preferences.getBoolean("wallpaper_accent", false))
        private set
    fun set(value: Boolean) {
        enabled = value
        preferences.edit().putBoolean("wallpaper_accent", value).apply()
    }
}
internal val LocalNothingWallpaperPreference = staticCompositionLocalOf<NothingWallpaperPreference?> { null }
