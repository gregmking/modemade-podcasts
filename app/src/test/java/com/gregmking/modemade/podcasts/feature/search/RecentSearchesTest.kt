package com.gregmking.modemade.podcasts.feature.search

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RecentSearchesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun `terms from before the redesign are still there, and each can go on its own`() {
        context.getSharedPreferences("recent_queries", Context.MODE_PRIVATE).edit().putString("queries", "harbor\nslow news\npaper trail").commit()
        val recent = RecentSearches(context)
        recent.remove("slow news")
        assertEquals(listOf("harbor", "paper trail"), recent.terms.value)
        assertEquals(listOf("harbor", "paper trail"), RecentSearches(context).terms.value)
    }

    @Test fun `the newest five stay, each once`() {
        val recent = RecentSearches(context)
        listOf("a", "b", "c", "d", "a", "e", "f").forEach(recent::add)
        assertEquals(listOf("f", "e", "a", "d", "c"), recent.terms.value)
    }
}
