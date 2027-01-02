package com.gregmking.modemade.podcasts.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.util.regex.Pattern
import kotlin.math.abs

/**
 * Records the code Modemade Podcasts runs on its common paths (start-up, the tabs, adding and following a
 * show, playing an episode, Now Playing and Settings) as its baseline and startup profiles.
 *
 * Run with ./gradlew :app:generateMaterialReleaseBaselineProfile; the profiles land in
 * app/src/materialRelease/generated/baselineProfiles. The show comes from a public feed, so the device
 * needs the internet; search itself isn't used, as CI builds have no Podcast Index key.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    /** Opening the app into the New tab: the startup profile, and part of the baseline profile. */
    @Test
    fun startup() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        openApp()
    }

    /** Everyday use after start-up: the baseline profile only. */
    @Test
    fun journeys() = rule.collect(packageName = PACKAGE, includeInStartupProfile = false) {
        openApp()
        followAndPlay()
        browseTabs()
        nowPlaying()
        openSettings()
    }

    /** Starts the app and makes sure it ends up on the tabs, passing the welcome once. */
    private fun MacrobenchmarkScope.openApp() {
        device.executeShellCommand("pm grant $PACKAGE android.permission.POST_NOTIFICATIONS")
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.text(Pattern.compile("Find a show|Shows"))), 10_000)
        // The welcome opens Discover; leave it for the tabs.
        if (tap(By.text("Find a show"), timeout = 0)) device.wait(Until.hasObject(By.text("Discover")), 5_000)
        // Search, or Now Playing if an episode was playing, can cover the tabs.
        backToTabs()
        expect(device.hasObject(By.text("Shows"))) { "The tabs didn't open" }
    }

    /** Adds a show by its feed address, follows it, and plays its newest episode. */
    private fun MacrobenchmarkScope.followAndPlay() {
        expect(tapSearch() && device.wait(Until.hasObject(By.text("Discover")), 5_000)) { "Discover didn't open" }
        // Its charts need no key.
        device.wait(Until.hasObject(By.textStartsWith("Top shows")), 15_000)
        settle()
        flingList()
        expect(tapSearch()) { "The search field isn't there" }
        expect(enterText(FEED)) { "The search field didn't take the address" }
        expect(tap(By.text("Add this feed"), timeout = 10_000)) { "The feed address wasn't offered" }
        // The show's page, once its feed is read.
        device.wait(Until.hasObject(By.text(Pattern.compile("Follow|Following"))), 30_000)
        tap(By.text("Follow"), timeout = 0)
        device.waitForIdle()
        flingList()
        settle()
        expect(tapEpisodePlay()) { "The show has nothing to play" }
        expect(device.wait(Until.hasObject(By.descStartsWith("Pause")), 30_000)) { "The episode didn't start" }
        backToTabs()
    }

    /** Plays the episode nearest the middle: one at the top can lie under the page's buttons, which would take the tap. */
    private fun MacrobenchmarkScope.tapEpisodePlay(): Boolean {
        device.wait(Until.hasObject(By.descStartsWith("Play")), 5_000)
        repeat(5) {
            try {
                val middle = device.displayHeight / 2
                val play = device.findObjects(By.descStartsWith("Play")).minByOrNull { abs(it.visibleCenter.y - middle) } ?: return false
                play.click()
                return true
            } catch (_: StaleObjectException) {
                Thread.sleep(200)
            }
        }
        return false
    }

    /** A field with these words, or an icon that goes by them, depending on the skin. */
    private fun MacrobenchmarkScope.tapSearch() = tap(By.text("Search podcasts"), timeout = 2_000) || tap(By.desc("Search podcasts"))

    /** Fills the focused field, which is redrawn while search opens: find it again if so. */
    private fun MacrobenchmarkScope.enterText(text: String): Boolean {
        repeat(3) {
            try {
                device.wait(Until.findObject(By.focused(true).clazz("android.widget.EditText")), 5_000)?.let {
                    it.text = text
                    return true
                }
            } catch (_: StaleObjectException) {
                device.waitForIdle()
            }
        }
        return false
    }

    private fun MacrobenchmarkScope.browseTabs() {
        for (tab in listOf("Shows", "History", "New")) {
            expect(tap(By.text(tab))) { "The $tab tab isn't there" }
            settle()
            flingList()
        }
    }

    /** Opens Now Playing from the mini player, and its speed sheet. */
    private fun MacrobenchmarkScope.nowPlaying() {
        // Shows always has the mini player; New hides it while its top card offers the same episode.
        expect(tap(By.text("Shows"))) { "The Shows tab isn't there" }
        settle()
        // Its play button is at the end; the rest of it opens Now Playing.
        val row = centerY(By.desc(Pattern.compile("Pause|Play")))
        expect(row != null) { "The mini player isn't showing" }
        device.click(device.displayWidth / 3, row!!)
        expect(device.wait(Until.hasObject(By.desc("Close player")), 5_000)) { "Now Playing didn't open" }
        Thread.sleep(1_500) // a few seek bar and time updates
        expect(tap(By.descStartsWith("Playback speed"))) { "The speed sheet didn't open" }
        device.waitForIdle()
        device.pressBack() // the speed sheet
        device.waitForIdle()
        backToTabs()
    }

    /** How far down the screen [selector] is, or null when it isn't there. It may be redrawn while being read. */
    private fun MacrobenchmarkScope.centerY(selector: BySelector): Int? {
        repeat(5) {
            val found = device.wait(Until.findObject(selector), 5_000) ?: return null
            try {
                return found.visibleCenter.y
            } catch (_: StaleObjectException) {
                Thread.sleep(200)
            }
        }
        return null
    }

    private fun MacrobenchmarkScope.openSettings() {
        // Beside the search field, a row of the History tab, or behind the sign for more.
        if (!tap(By.desc("Settings"), timeout = 2_000)) {
            tap(By.text("History"))
            expect(tap(By.text("Settings"), timeout = 2_000) || tap(By.desc("More options")) && tap(By.text("Settings"))) { "Settings didn't open" }
        }
        device.wait(Until.hasObject(By.text("Appearance")), 5_000)
        flingList()
        backToTabs()
    }

    /**
     * Goes back until the tabs show: past the keyboard (where the device has one), search, Discover, a show
     * and Now Playing. One press at a time, so it never backs out of the app.
     */
    private fun MacrobenchmarkScope.backToTabs() {
        repeat(6) {
            if (device.wait(Until.hasObject(By.pkg(PACKAGE).text("Shows")), 2_000)) return
            device.pressBack()
            device.waitForIdle()
        }
    }

    /** Fails the run with what's on screen, so a stuck step shows in the test report. */
    private fun MacrobenchmarkScope.expect(ok: Boolean, what: () -> String) {
        if (!ok) {
            val screen = ByteArrayOutputStream().also { device.dumpWindowHierarchy(it) }.toString()
            // Only what has words: all of it is too long for the report.
            val said = Regex("""(?:text|content-desc)="[^"]+"|bounds="[^"]+"""")
            val lines = screen.lines().map { line -> said.findAll(line).joinToString(" ") { it.value } }.filter { "text=" in it || "content-desc=" in it }
            throw AssertionError("${what()}. In ${device.currentPackageName}, on screen:\n${lines.joinToString("\n")}")
        }
    }

    /** Lets a tab or a sheet finish moving, so what's found next is where it will be tapped. */
    private fun MacrobenchmarkScope.settle() {
        device.waitForIdle()
        Thread.sleep(600)
    }

    private fun MacrobenchmarkScope.flingList() {
        for (direction in listOf(Direction.DOWN, Direction.UP)) {
            try {
                // The page, not a row of covers on it: a swipe over what's left of one at the edge is a tap.
                val list = device.findObjects(By.scrollable(true)).maxByOrNull { it.visibleBounds.height() } ?: return
                // Well above the bottom: a swipe up that starts on the mini player opens Now Playing.
                val side = device.displayWidth / 5
                list.setGestureMargins(side, side, side, device.displayHeight / 5)
                list.fling(direction)
            } catch (_: StaleObjectException) {
                // The list was redrawn while being found; carry on with the next fling.
            }
            device.waitForIdle()
        }
    }

    /**
     * Taps what [selector] finds within [timeout] ms. The screen keeps redrawing while an episode
     * plays (the progress bar), which can replace a found element before it's tapped: find it again.
     */
    private fun MacrobenchmarkScope.tap(selector: BySelector, timeout: Long = 5_000): Boolean {
        repeat(5) {
            val found = device.wait(Until.findObject(selector), timeout) ?: return false
            try {
                found.click()
                return true
            } catch (_: StaleObjectException) {
                Thread.sleep(200) // redrawn between finding and tapping: try again
            }
        }
        return false
    }

    private companion object {
        const val PACKAGE = "com.gregmking.modemade.podcasts"

        /** A long-running public show with short episodes. */
        const val FEED = "https://feeds.npr.org/510289/podcast.xml"
    }
}
