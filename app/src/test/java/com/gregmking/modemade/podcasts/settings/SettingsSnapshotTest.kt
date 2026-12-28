package com.gregmking.modemade.podcasts.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.gregmking.modemade.podcasts.core.design.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsSnapshotTest {
    @get:Rule val files = TemporaryFolder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store by lazy { PreferenceDataStoreFactory.create(scope = scope) { files.root.resolve("settings.preferences_pb") } }

    @After fun tearDown() = scope.cancel()

    @Test fun `the snapshot holds what was saved, and follows changes`() = runBlocking {
        val before = SettingsRepository(store, scope)
        before.setKeepPlaying(false)
        before.setTrimSilence(true)
        before.setThemeMode(ThemeMode.Dark)
        before.setSkipForwardSeconds(60)
        before.setSkipAdButton(false)

        // As Settings first sees it on a later open: the saved choices, never the defaults.
        val opened = SettingsRepository(store, scope).snapshot.filterNotNull().first()
        assertEquals(false, opened.keepPlaying)
        assertEquals(true, opened.trimSilence)
        assertEquals(ThemeMode.Dark, opened.themeMode)
        assertEquals(60, opened.skipForwardSeconds)
        assertEquals(false, opened.skipAdButton)

        before.setKeepPlaying(true)
        assertEquals(true, before.snapshot.filterNotNull().first { it.keepPlaying }.keepPlaying)
    }
    @Test fun `wallpaper colors are backed up as an explicit typed appearance choice`() = runBlocking {
        val repo = SettingsRepository(store, scope)
        assertEquals(false, repo.nothingWallpaperColors.first())
        repo.setNothingWallpaperColors(true)
        val backup = repo.choices()
        assertEquals(true, backup["nothing_wallpaper_colors"])
        repo.setNothingWallpaperColors(false)
        repo.restoreChoices(backup)
        assertEquals(true, repo.nothingWallpaperColors.first())
        repo.restoreChoices(mapOf("nothing_wallpaper_colors" to "false"))
        assertEquals(true, repo.nothingWallpaperColors.first())
        repo.restoreChoices(mapOf("nothing_wallpaper_colors" to false))
        assertEquals(false, repo.nothingWallpaperColors.first())
    }
    @Test fun `conditional claim checks and retires the exact restore snapshot atomically`() = runBlocking {
        val repo = SettingsRepository(store, scope)
        repo.beginCloudPlaybackRestore("restore")
        repo.restorePlayback(PlaybackSnapshot(listOf(1L, 2L), setOf(2L), 1L), "restore")
        val original = repo.playbackRestoreState.first()
        assertEquals("restore", original.queueLease)
        assertEquals("restore", original.lastLease)
        assertNull(repo.tryRelinquishCloudPlaybackRestore { it.playback.last == 9L })
        assertEquals(original, repo.playbackRestoreState.first())

        repo.restorePlayback(PlaybackSnapshot(listOf(1L, 3L, 2L), setOf(2L, 3L), 1L), "restore")
        val latest = repo.playbackRestoreState.first()
        assertEquals(latest, repo.tryRelinquishCloudPlaybackRestore { it.playback.queue.contains(3L) })
        val claimed = repo.playbackRestoreState.first()
        assertEquals(latest.playback, claimed.playback)
        assertNull(claimed.restoreToken)
        assertNull(claimed.queueLease)
        assertNull(claimed.lastLease)
    }

}
