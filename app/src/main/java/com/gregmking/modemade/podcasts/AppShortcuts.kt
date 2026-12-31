package com.gregmking.modemade.podcasts

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.gregmking.modemade.design.api.shortcutIcon
import com.gregmking.modemade.podcasts.core.design.SelectedSkin

/**
 * Long-press shortcuts on the launcher icon: Play new and Search.
 * Registered dynamically so debug and release builds always target their own package name and
 * pick up per-app language changes automatically.
 */
object AppShortcuts {
    const val ID_PLAY_NEW = "play_new"
    const val ID_SEARCH = "search"

    fun publish(context: Context) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        val shortcuts = listOf(
            shortcut(context, ID_PLAY_NEW, R.string.shortcut_play_new, R.drawable.ic_play_arrow_fill, MainActivity.ACTION_PLAY_NEW),
            shortcut(context, ID_SEARCH, R.string.shortcut_search, R.drawable.ic_search, MainActivity.ACTION_OPEN_SEARCH),
        )
        // Refused while the phone is locked, rate-limited or past the launcher's limit: the shortcuts stay as they were.
        try { manager.dynamicShortcuts = shortcuts } catch (_: RuntimeException) {}
    }

    fun reportUsed(context: Context, id: String) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        try { manager.reportShortcutUsed(id) } catch (_: RuntimeException) {}
    }

    private fun shortcut(
        context: Context,
        id: String,
        @StringRes label: Int,
        @DrawableRes iconRes: Int,
        action: String,
    ): ShortcutInfo = ShortcutInfo.Builder(context, id)
        .setShortLabel(context.getString(label))
        .setIcon(SelectedSkin.shortcutIcon(context, iconRes))
        .setIntent(
            Intent(context, MainActivity::class.java)
                .setAction(action)
                // Single top: an open Podcasts gets the intent as it is, instead of starting over.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        .build()
}
