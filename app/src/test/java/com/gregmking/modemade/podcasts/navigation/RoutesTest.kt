package com.gregmking.modemade.podcasts.navigation

import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class RoutesTest {
    private val news = CategoryRoute(PodcastCategory.News)

    @Test fun `searching again from a list leaves the tab it was opened over`() {
        assertEquals(2, listOf(NewRoute, ShowsRoute, news).underDiscoverLists())
        assertEquals(2, listOf(NewRoute, ShowsRoute, CategoriesRoute, news, ShowRoute(1), ShowListRoute(rising = true)).underDiscoverLists())
        assertEquals(3, listOf(NewRoute, ShowsRoute, ShowRoute(1), news).underDiscoverLists())
    }

    @Test fun `the last page never closes`() {
        assertEquals(1, listOf(news).underDiscoverLists())
        assertEquals(2, listOf(NewRoute, ShowsRoute).underDiscoverLists())
    }
}
