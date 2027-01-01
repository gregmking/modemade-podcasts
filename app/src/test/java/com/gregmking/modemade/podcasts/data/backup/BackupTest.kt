package com.gregmking.modemade.podcasts.data.backup

import com.gregmking.modemade.podcasts.R
import kotlinx.coroutines.delay
import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.gregmking.modemade.design.api.ThemeMode
import com.gregmking.modemade.podcasts.data.ListeningStats
import com.gregmking.modemade.podcasts.data.PodcastRepository
import com.gregmking.modemade.podcasts.data.db.EarnestDatabase
import com.gregmking.modemade.podcasts.data.db.EpisodeEntity
import com.gregmking.modemade.podcasts.data.db.ListenSessionEntity
import com.gregmking.modemade.podcasts.data.db.ShowEntity
import com.gregmking.modemade.podcasts.feature.settings.message
import com.gregmking.modemade.podcasts.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.plus
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class BackupTest {
    @get:Rule val temp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var db: EarnestDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var backup: Backup
    private lateinit var stats: ListeningStats

    /** Feed addresses to the episodes in them; any other address answers 404. */
    private val feeds = mutableMapOf<String, List<String>>()
    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        val guids = feeds[chain.request().url.toString()]
        val body = """<rss version="2.0"><channel><title>Show</title>""" + guids.orEmpty().joinToString("") {
            """<item><title>$it</title><guid>$it</guid><enclosure url="https://example.com/$it.mp3" type="audio/mpeg" length="1"/></item>"""
        } + "</channel></rss>"
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).message("")
            .code(if (guids == null) 404 else 200).body(body.toResponseBody("application/rss+xml".toMediaType())).build()
    }.build()

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, EarnestDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsRepository(
            PreferenceDataStoreFactory.create(scope = scope) { temp.root.resolve("settings-${System.nanoTime()}.preferences_pb") },
            scope,
        )
        stats = ListeningStats(db)
        backup = Backup(context, db, PodcastRepository(db, client), settings, stats)
    }

    @After fun tearDown() {
        db.close()
        scope.cancel()
        LibrarySnapshot.restoringHere = false
    }

    @Test fun `new exports use Modemade identity while explicit legacy files remain readable`() {
        val snapshot = BackupContents(42L, emptyMap(), emptyList(), emptyList(), emptyList(), null, emptyList())
        val exported = ByteArrayOutputStream().also { BackupFile.write(it, snapshot) }.toString(Charsets.UTF_8.name())
        assertTrue(exported.contains("\"modemade-podcasts-backup\""))
        assertEquals(snapshot, BackupFile.read(ByteArrayInputStream(exported.toByteArray())))
        val legacy = exported.replace("modemade-podcasts-backup", "earnest-backup")
        assertEquals(snapshot, BackupFile.read(ByteArrayInputStream(legacy.toByteArray())))
    }

    @Test fun `round-trips shows, progress, saved episodes, queue, listens and settings`() = runBlocking {
        val showId = db.shows().insert(
            ShowEntity(
                feedUrl = "https://example.com/feed", title = "Field Notes", author = null, description = null,
                imageUrl = null, link = null, categories = "", followed = true, followedAt = 100L,
                etag = null, lastModified = null, refreshedAt = 100L, notifyNew = true, autoDownload = true,
            ),
        )
        val epId = db.episodes().insert(
            listOf(
                EpisodeEntity(
                    showId = showId, guid = "ep-1", title = "Episode 1", description = null, publishedAt = 100L,
                    durationMs = 1_800_000L, audioUrl = "https://example.com/1.mp3", audioType = null,
                    audioBytes = null, imageUrl = null, link = null, season = null, number = null,
                    type = null, chaptersUrl = null, played = false, positionMs = 420_000L,
                    lastPlayedAt = 500L, savedAt = 600L,
                ),
            ),
        ).single()
        settings.setThemeMode(ThemeMode.Dark)
        settings.setSpeed(1.5f)
        settings.setQueue(listOf(epId))
        settings.setLastEpisodeId(epId)
        stats.recordListening(epId, "Field Notes", elapsedMs = 300_000L, trimmedMs = 15_000L, playedAt = 700L)

        val collected = backup.collect()
        val bytes = ByteArrayOutputStream().also { BackupFile.write(it, collected) }.toByteArray()
        val parsed = BackupFile.read(ByteArrayInputStream(bytes))

        assertEquals(1, parsed.shows.size)
        assertEquals(true, parsed.shows.single().notifyNew)
        assertEquals(true, parsed.shows.single().autoDownload)
        assertEquals(1, parsed.episodes.size)
        assertEquals(420_000L, parsed.episodes.single().positionMs)
        assertEquals(600L, parsed.episodes.single().savedAt)
        assertEquals(listOf(BackupQueueRef("https://example.com/feed", "ep-1", picked = false)), parsed.queue)
        assertEquals(BackupQueueRef("https://example.com/feed", "ep-1"), parsed.lastEpisode)
        assertEquals(1, parsed.listens.size)
        assertEquals(300_000L, parsed.listens.single().msPlayed)

        // Restore onto a fresh state with the show present but progress cleared.
        db.episodes().setState(epId, played = false, positionMs = 0L, lastPlayedAt = null)
        db.episodes().setSaved(epId, null)
        settings.setThemeMode(ThemeMode.Light)
        settings.setSpeed(1f)
        settings.setQueue(emptyList())
        settings.setLastEpisodeId(null)

        val restored = backup.restore(parsed)
        assertEquals(1, restored.shows)
        assertEquals(1, restored.episodes)
        assertEquals(0, restored.listens)
        assertTrue(restored.settings)
        val after = db.episodes().episodeNow(epId)!!
        assertEquals(420_000L, after.positionMs)
        assertEquals(600L, after.savedAt)
        assertEquals(ThemeMode.Dark, settings.themeMode.first())
        assertEquals(1.5f, settings.speed.first())
        assertEquals(listOf(epId), settings.queue.first())
        assertEquals(emptySet<Long>(), settings.pickedInQueue.first())
        assertEquals(epId, settings.lastEpisodeId.first())

        // Restoring a backup with a new listen session imports and counts it without duplicating existing ones.
        val withNewListen = parsed.copy(
            shows = emptyList(),
            episodes = emptyList(),
            settings = emptyMap(),
            listens = parsed.listens + parsed.listens.single().copy(playedAt = 800L, msPlayed = 120_000L),
        )
        val listensOnly = backup.restore(withNewListen)
        assertEquals(0, listensOnly.shows)
        assertEquals(0, listensOnly.episodes)
        assertEquals(1, listensOnly.listens)
        assertEquals(2, db.stats().allNow().size)
    }

    private fun contents(
        shows: List<BackupShow> = emptyList(),
        episodes: List<BackupEpisodeState> = emptyList(),
        createdAt: Long = 1_000L,
    ) = BackupContents(createdAt, emptyMap(), shows, episodes, emptyList(), null, emptyList())

    private fun reread(b: BackupContents) =
        BackupFile.read(ByteArrayInputStream(ByteArrayOutputStream().also { BackupFile.write(it, b) }.toByteArray()))

    @Test fun `time once saved by skipping ads survives a backup and restore`() = runBlocking {
        db.stats().insert(ListenSessionEntity(playedAt = 700L, showTitle = "Field Notes", msPlayed = 60_000L, adsSkippedMs = 30_000L))
        val bytes = ByteArrayOutputStream().also { BackupFile.write(it, backup.collect()) }.toByteArray()
        db.openHelper.writableDatabase.execSQL("DELETE FROM listening_sessions")

        assertEquals(1, backup.restore(BackupFile.read(ByteArrayInputStream(bytes))).listens)
        assertEquals(30_000L, db.stats().allNow().single().adsSkippedMs)
    }

    private suspend fun show(url: String, followed: Boolean) = db.shows().insert(
        ShowEntity(
            feedUrl = url, title = "Show", author = null, description = null, imageUrl = null, link = null, categories = "",
            followed = followed, followedAt = 100L, etag = null, lastModified = null, refreshedAt = 1L,
        ),
    )

    private suspend fun episode(showId: Long, guid: String, played: Boolean = false, lastPlayedAt: Long? = null, savedAt: Long? = null) =
        db.episodes().insert(
            listOf(
                EpisodeEntity(
                    showId = showId, guid = guid, title = guid, description = null, publishedAt = 1L, durationMs = null,
                    audioUrl = "https://example.com/$guid.mp3", audioType = null, audioBytes = null, imageUrl = null, link = null,
                    season = null, number = null, type = null, chaptersUrl = null, played = played, lastPlayedAt = lastPlayedAt, savedAt = savedAt,
                ),
            ),
        ).single()

    @Test fun `a show you don't follow is kept for its saved episodes, and stays unfollowed`() = runBlocking {
        val url = "https://example.com/gone"
        episode(show(url, followed = false), "kept", savedAt = 5L)
        show("https://example.com/only-looked-at", followed = false)
        val file = reread(backup.collect())
        assertEquals(listOf(url to false), file.shows.map { it.feedUrl to it.followed })

        db.clearAllTables()
        feeds[url] = listOf("kept", "another")
        val result = backup.restore(file)

        val back = db.shows().byFeedUrl(url)!!
        assertFalse(back.followed)
        assertEquals(5L, db.episodes().byShowAndGuid(back.id, "kept")!!.savedAt)
        assertEquals(0, result.shows)
        assertEquals(1, result.episodes)
        assertEquals(0, result.missingEpisodes)
    }

    @Test fun `restoring keeps when each show was followed`() = runBlocking {
        val url = "https://example.com/feed"
        feeds[url] = listOf("a")
        backup.restore(contents(shows = listOf(BackupShow(url, "Show", 42L, notifyNew = false, autoDownload = null))))
        assertEquals(42L, db.shows().byFeedUrl(url)!!.followedAt)
        // One you already follow keeps its own.
        backup.restore(contents(shows = listOf(BackupShow(url, "Show", 7L, notifyNew = false, autoDownload = null))))
        assertEquals(42L, db.shows().byFeedUrl(url)!!.followedAt)
    }

    @Test fun `restoring counts shows it couldn't read and episodes that are gone`() = runBlocking {
        val here = "https://example.com/here"
        val dead = "https://example.com/dead"
        feeds[here] = listOf("new")
        fun played(url: String, guid: String) = BackupEpisodeState(url, guid, played = true, positionMs = 0L, lastPlayedAt = 5L, savedAt = null)
        val result = backup.restore(
            contents(
                shows = listOf(here, dead).map { BackupShow(it, "Show", null, notifyNew = false, autoDownload = null) },
                episodes = listOf(played(here, "new"), played(here, "dropped"), played(dead, "x"), played(dead, "y")),
            ),
        )
        assertEquals(1, result.shows)
        assertEquals(setOf(dead), result.failedFeeds)
        assertEquals(1, result.episodes)
        assertEquals(1, result.missingEpisodes)
    }

    @Test fun `a backup leaves out what was cleared from History`() = runBlocking {
        val id = show("https://example.com/feed", followed = true)
        episode(id, "before", played = true, lastPlayedAt = 10L)
        episode(id, "after", played = true, lastPlayedAt = 30L)
        settings.setHistoryClearedAt(20L)
        assertEquals(mapOf("before" to null, "after" to 30L), backup.collect().episodes.associate { it.guid to it.lastPlayedAt })
    }

    @Test fun `a backup from before History was cleared brings it back`() = runBlocking {
        val url = "https://example.com/feed"
        val id = show(url, followed = true)
        episode(id, "in-backup", played = true, lastPlayedAt = 10L)
        episode(id, "not-in-backup", played = true, lastPlayedAt = 15L)
        settings.setHistoryClearedAt(20L)
        val file = temp.newFile()
        file.outputStream().use {
            BackupFile.write(it, contents(episodes = listOf(BackupEpisodeState(url, "in-backup", true, 0L, 10L, null)), createdAt = 12L))
        }
        backup.import(Uri.fromFile(file))
        val history = db.episodes().history(settings.historyClearedAt.first()).first()
        assertEquals(listOf("in-backup"), history.map { it.episode.guid })
    }

    @Test fun `listening after a backup isn't counted twice when it's restored`() = runBlocking {
        val e = episode(show("https://example.com/feed", followed = true), "a")
        stats.recordListening(e, "Show", elapsedMs = 10_000L, playedAt = 1_000L)
        val file = backup.collect()
        stats.recordListening(e, "Show", elapsedMs = 10_000L, playedAt = 11_000L)
        backup.restore(file)
        assertEquals(20_000L, db.stats().allNow().sumOf { it.msPlayed })
    }

    /** What the app goes on doing on one phone. */
    private var phone = Job(scope.coroutineContext.job)

    private fun snapshot() = LibrarySnapshot(ApplicationProvider.getApplicationContext(), scope + phone, backup, settings, db)

    /** Android has put back the app's files on a new phone: all of them but those it never backs up. */
    private suspend fun newPhone() {
        // The old one doesn't touch the new one's files.
        phone.cancelAndJoin()
        phone = Job(scope.coroutineContext.job)
        db.clearAllTables()
        ApplicationProvider.getApplicationContext<Context>().noBackupFilesDir.listFiles()!!.forEach { it.deleteRecursively() }
        filesAreBack()
    }

    /** Android puts the files back in a process of its own, and then ends it. */
    private fun filesAreBack() {
        LibrarySnapshot.restoring(ApplicationProvider.getApplicationContext())
        LibrarySnapshot.restoringHere = false
    }

    @Test fun `an app started for the restore itself leaves the files alone`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val good = "https://example.com/good"
        val saved = episode(show(good, followed = true), "a", savedAt = 5L)
        settings.setQueue(listOf(saved))
        snapshot().begin()
        snapshot().save()
        val file = LibrarySnapshot.snapshotFile(context)
        val whole = file.readBytes()

        db.clearAllTables()
        context.noBackupFilesDir.listFiles()!!.forEach { it.deleteRecursively() }
        file.delete()
        // Started before the first file, so it looks like a new install.
        assertFalse(snapshot().begin())
        LibrarySnapshot.restoring(context)
        file.writeBytes(whole.copyOf(whole.size / 2))
        assertFalse(snapshot().begin())
        assertFalse(snapshot().isSettled())
        assertEquals(listOf(saved), settings.queue.first())
        file.writeBytes(whole)
        snapshot().save()
        assertTrue(whole.contentEquals(file.readBytes()))

        // The next start is the first in which all of it is there.
        LibrarySnapshot.restoringHere = false
        assertTrue(snapshot().begin())
        assertEquals(emptyList<Long>(), settings.queue.first())
        feeds[good] = listOf("a")
        assertTrue(snapshot().restore(lastTry = false))
        assertEquals(5L, db.episodes().byShowAndGuid(db.shows().byFeedUrl(good)!!.id, "a")!!.savedAt)
        assertFalse(snapshot().begin())
    }

    @Test fun `a library restored before updating to a version with an agent comes back`() = runBlocking {
        episode(show("https://example.com/good", followed = true), "a")
        snapshot().begin()
        snapshot().save()
        newPhone()
        LibrarySnapshot.restoredMark(ApplicationProvider.getApplicationContext()).delete()
        assertTrue(snapshot().begin())
    }

    @Test fun `Android asks the app's own agent about files`() {
        val app = ApplicationProvider.getApplicationContext<Context>().applicationInfo
        assertEquals(LibraryBackupAgent::class.java.name, app.backupAgentName)
        assertTrue(app.flags and ApplicationInfo.FLAG_FULL_BACKUP_ONLY != 0)
    }

    @Test fun `Android's backup brings the library back on a new phone`() = runBlocking {
        val good = "https://example.com/good"
        val slow = "https://example.com/slow"
        val a = episode(show(good, followed = true), "a", savedAt = 5L)
        val b = episode(show(slow, followed = true), "b", played = true, lastPlayedAt = 6L)
        settings.setQueue(listOf(a, b), setOf(b))
        settings.setLastEpisodeId(b)
        assertFalse(snapshot().begin())
        snapshot().save()

        newPhone()
        settings.setQueue(listOf(999L))
        assertTrue(snapshot().begin())
        assertEquals(emptyList<Long>(), settings.queue.first())
        // Nothing's back yet, so this mustn't replace the file with an empty library.
        snapshot().save()

        feeds[good] = listOf("a")
        assertFalse(snapshot().restore(lastTry = false))
        val back = db.shows().byFeedUrl(good)!!
        val restored = db.episodes().byShowAndGuid(back.id, "a")!!
        assertEquals(5L, restored.savedAt)
        assertEquals(listOf(restored.id), settings.queue.first())
        assertEquals(emptySet<Long>(), settings.pickedInQueue.first())
        assertNull(settings.lastEpisodeId.first())
        assertNull(db.shows().byFeedUrl(slow))

        // Trying again is only for the show that's missing: what you've done since stands.
        db.episodes().setSaved(restored.id, null)
        settings.setQueue(listOf(restored.id)) // identical service save must not revoke cloud lease
        settings.setQueue(emptyList(), fromPausedRestore = true) // normalized automatic loading must not revoke it either
        settings.setLastEpisodeId(restored.id, fromPausedRestore = true)
        assertEquals(listOf(restored.id), settings.queue.first())
        assertNull(settings.lastEpisodeId.first())
        feeds[slow] = listOf("b")
        assertTrue(snapshot().begin())
        assertTrue(snapshot().restore(lastTry = false))
        assertNull(db.episodes().episodeNow(restored.id)!!.savedAt)
        val late = db.episodes().byShowAndGuid(db.shows().byFeedUrl(slow)!!.id, "b")!!
        assertTrue(late.played)
        assertEquals(listOf(restored.id, late.id), settings.queue.first())
        assertEquals(setOf(late.id), settings.pickedInQueue.first())
        assertEquals(late.id, settings.lastEpisodeId.first())
        assertFalse(snapshot().begin())
    }

    /** A phone where [private]'s feed can't be read, after the last try, and [public]'s can. */
    private suspend fun restoredWithout(private: String, public: String) {
        episode(show(public, followed = true), "p", savedAt = 5L)
        val id = db.shows().insert(
            ShowEntity(
                feedUrl = private, title = "Members only", author = null, description = null, imageUrl = null, link = null,
                categories = "", followed = true, followedAt = 42L, etag = null, lastModified = null, refreshedAt = 1L,
                notifyNew = true, autoDownload = false,
            ),
        )
        episode(id, "m", played = true, lastPlayedAt = 6L, savedAt = 7L)
        snapshot().begin()
        snapshot().save()
        newPhone()
        assertTrue(snapshot().begin())
        feeds[public] = listOf("p")
        assertTrue(snapshot().restore(lastTry = true))
    }

    @Test fun `a show that can't be read is still listed after the last try`() = runBlocking {
        val private = "https://example.com/private"
        restoredWithout(private, "https://example.com/public")
        val kept = db.shows().byFeedUrl(private)!!
        assertEquals("Members only", kept.title)
        assertTrue(kept.followed)
        assertEquals(42L, kept.followedAt)
        assertTrue(kept.notifyNew)
        assertEquals(false, kept.autoDownload)
        assertFalse(snapshot().begin())
    }

    @Test fun `your place in an unread show comes back once it's read`() = runBlocking {
        val private = "https://example.com/private"
        restoredWithout(private, "https://example.com/public")
        val id = db.shows().byFeedUrl(private)!!.id
        feeds[private] = listOf("m", "older")
        // Its back catalogue isn't news.
        assertEquals(emptyList<Long>(), PodcastRepository(db, client).refreshWithNewIds(id))
        withTimeout(5_000) {
            while (db.episodes().byShowAndGuid(id, "m")!!.savedAt == null) delay(20)
        }
        val back = db.episodes().byShowAndGuid(id, "m")!!
        assertTrue(back.played)
        assertEquals(6L, back.lastPlayedAt)
        assertEquals(7L, back.savedAt)
        assertFalse(db.episodes().byShowAndGuid(id, "older")!!.played)
    }

    @Test fun `an unread show reaches the next phone too`() = runBlocking {
        val private = "https://example.com/private"
        val public = "https://example.com/public"
        restoredWithout(private, public)
        snapshot().save()
        newPhone()
        assertTrue(snapshot().begin())
        feeds[private] = listOf("m")
        assertTrue(snapshot().restore(lastTry = false))
        val back = db.episodes().byShowAndGuid(db.shows().byFeedUrl(private)!!.id, "m")!!
        assertTrue(back.played)
        assertEquals(7L, back.savedAt)
    }

    @Test fun `an unread show you unfollow doesn't come back`() = runBlocking {
        val private = "https://example.com/private"
        restoredWithout(private, "https://example.com/public")
        PodcastRepository(db, client).unfollow(db.shows().byFeedUrl(private)!!.id)
        snapshot().save()
        newPhone()
        assertTrue(snapshot().begin())
        assertTrue(snapshot().restore(lastTry = false))
        assertNull(db.shows().byFeedUrl(private))
    }

    @Test fun `a cloud retry never overwrites queue or last episode changed since first attempt`() = runBlocking {
        val good = "https://example.com/good"
        val slow = "https://example.com/slow"
        val a = episode(show(good, followed = true), "a")
        val b = episode(show(slow, followed = true), "b")
        settings.setQueue(listOf(a, b), setOf(b))
        settings.setLastEpisodeId(b)
        assertFalse(snapshot().begin())
        snapshot().save()

        newPhone()
        assertTrue(snapshot().begin())
        feeds[good] = listOf("a", "manual")
        assertFalse(snapshot().restore(lastTry = false))
        val goodId = db.shows().byFeedUrl(good)!!.id
        val manual = db.episodes().byShowAndGuid(goodId, "manual")!!.id
        settings.setQueue(listOf(manual), setOf(manual))
        settings.setLastEpisodeId(manual)
        feeds[slow] = listOf("b")
        assertTrue(snapshot().restore(lastTry = false))
        assertEquals(listOf(manual), settings.queue.first())
        assertEquals(setOf(manual), settings.pickedInQueue.first())
        assertEquals(manual, settings.lastEpisodeId.first())
    }

    @Test fun `manual picks round trip and old files conservatively preserve noncurrent entries`() = runBlocking {
        val url = "https://example.com/feed"
        val id = show(url, followed = true)
        val current = episode(id, "current")
        val auto = episode(id, "auto")
        val manual = episode(id, "manual")
        settings.setQueue(listOf(current, auto, manual), setOf(manual))
        settings.setLastEpisodeId(current)
        val b = reread(backup.collect())
        assertEquals(listOf(false, false, true), b.queue.map { it.picked })
        settings.forgetQueue()
        backup.restore(b)
        assertEquals(listOf(current, auto, manual), settings.queue.first())
        assertEquals(setOf(manual), settings.pickedInQueue.first())
        assertEquals(current, settings.lastEpisodeId.first())

        settings.forgetQueue()
        backup.restore(reread(b.copy(queue = b.queue.map { it.copy(picked = null) })))
        assertEquals(setOf(auto, manual), settings.pickedInQueue.first())
    }

    @Test fun `backup parser verifies exact decoded byte limit and the entire document`() {
        val json = """{"format":"modemade-podcasts-backup","version":1,"createdAt":42}"""
        val bytes = json.toByteArray()
        assertEquals(42L, BackupFile.read(ByteArrayInputStream(bytes), BackupLimits(bytes = bytes.size)).createdAt)
        assertTrue(runCatching {
            BackupFile.read(ByteArrayInputStream((json + " ").toByteArray()), BackupLimits(bytes = bytes.size))
        }.isFailure)
        assertTrue(runCatching { BackupFile.read(ByteArrayInputStream((json + "{}").toByteArray())) }.isFailure)
    }

    @Test fun `backup parser bounds records unknown fields and depth before restore`() {
        val prefix = """{"format":"modemade-podcasts-backup","version":1,"""
        val record = """{"feedUrl":"https://example.com/feed","title":"Show"}"""
        val two = prefix + """"shows":[$record,$record]}"""
        assertEquals(2, BackupFile.read(ByteArrayInputStream(two.toByteArray()), BackupLimits(shows = 2)).shows.size)
        assertTrue(runCatching { BackupFile.read(ByteArrayInputStream(two.toByteArray()), BackupLimits(shows = 1)) }.isFailure)
        val giant = prefix + """"unknown":"${"x".repeat(65)}"}"""
        assertTrue(runCatching { BackupFile.read(ByteArrayInputStream(giant.toByteArray()), BackupLimits(valueBytes = 64)) }.isFailure)
        val nested = prefix + """"unknown":[[[[0]]]]}"""
        assertTrue(runCatching { BackupFile.read(ByteArrayInputStream(nested.toByteArray()), BackupLimits(depth = 3)) }.isFailure)
    }

    @Test fun `oversized backup cannot follow shows or change local state from its valid prefix`() = runBlocking {
        val existing = show("https://example.com/existing", followed = true)
        val saved = episode(existing, "saved", savedAt = 9L)
        val newFeed = "https://example.com/new"
        feeds[newFeed] = listOf("new")
        settings.setQueue(listOf(saved), setOf(saved))
        val file = temp.newFile()
        file.writeText("""{"format":"modemade-podcasts-backup","version":1,"shows":[{"feedUrl":"$newFeed","title":"New"}],"unknown":"${"x".repeat(128 * 1024 + 1)}"}""")
        assertNull(backup.import(Uri.fromFile(file)))
        assertNull(db.shows().byFeedUrl(newFeed))
        assertEquals(9L, db.episodes().episodeNow(saved)!!.savedAt)
        assertEquals(listOf(saved), settings.queue.first())
        assertEquals(setOf(saved), settings.pickedInQueue.first())
    }

    @Test fun `updating Earnest isn't taken for a new phone`() = runBlocking {
        val e = episode(show("https://example.com/feed", followed = true), "a")
        settings.setQueue(listOf(e))
        ApplicationProvider.getApplicationContext<Context>().noBackupFilesDir.resolve("library-restore").delete()
        assertFalse(snapshot().begin())
        assertEquals(listOf(e), settings.queue.first())
    }

    @Test fun `a restore's result waits for something to show it`() = runBlocking {
        val url = "https://example.com/feed"
        feeds[url] = listOf("a")
        val file = temp.newFile()
        file.outputStream().use { BackupFile.write(it, contents(shows = listOf(BackupShow(url, "Show", 1L, notifyNew = false, autoDownload = null)))) }
        val transfers = LibraryTransfers(ApplicationProvider.getApplicationContext(), scope, backup, PodcastRepository(db, client))
        transfers.restore(Uri.fromFile(file))
        withTimeout(10_000) { transfers.running.first { it == null } }
        val result = withTimeout(10_000) { transfers.results.first() } as TransferResult.Restored
        assertEquals(1, result.result.shows)
        assertTrue(db.shows().byFeedUrl(url)!!.followed)
    }

    @Test fun `a file that isn't a backup says so`() = runBlocking {
        val file = temp.newFile().apply { writeText("{}") }
        val transfers = LibraryTransfers(ApplicationProvider.getApplicationContext(), scope, backup, PodcastRepository(db, client))
        transfers.restore(Uri.fromFile(file))
        assertEquals(TransferResult.Failed(Transfer.Restore), withTimeout(10_000) { transfers.results.first() })
    }

    @Test fun `a restore's message names what didn't come back`() {
        val resources = ApplicationProvider.getApplicationContext<Context>().resources
        fun say(shows: Int, failed: Int, missing: Int) = resources.message(
            TransferResult.Restored(RestoreResult(shows, List(failed) { "$it" }.toSet(), 0, 0, settings = true, missingEpisodes = missing)),
        )
        assertEquals("Restored 2 shows. 1 show couldn’t be read. 3 episodes are no longer in their shows’ feeds", say(2, 1, 3))
        assertEquals("Settings restored. 2 shows couldn’t be read", say(0, 2, 0))
        assertEquals(resources.getString(R.string.restored_settings_only), say(0, 0, 0))
    }
}
