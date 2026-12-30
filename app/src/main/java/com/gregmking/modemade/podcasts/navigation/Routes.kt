package com.gregmking.modemade.podcasts.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.data.search.PodcastCategory
import kotlinx.serialization.Serializable

sealed interface Route : NavKey

@Serializable data object NewRoute : Route
@Serializable data object ShowsRoute : Route
@Serializable data object HistoryRoute : Route
@Serializable data object SavedRoute : Route
@Serializable data object DownloadsRoute : Route
@Serializable data object StatsRoute : Route
@Serializable data class RecapRoute(val year: Int) : Route
@Serializable data object SettingsRoute : Route
@Serializable data object LicensesRoute : Route
@Serializable data class ShowRoute(val showId: Long) : Route
@Serializable data class EpisodeRoute(val episodeId: Long) : Route
@Serializable data class TranscriptRoute(val episodeId: Long, val title: String) : Route
@Serializable data class CategoryRoute(val category: PodcastCategory) : Route
@Serializable data object CategoriesRoute : Route
/** All of a list on Discover: the top shows, or the new and [rising] ones. */
@Serializable data class ShowListRoute(val rising: Boolean) : Route

/** Whether this is one of the lists that Discover opens, which are full-screen and lead back to its search. */
internal val NavKey.isDiscoverList: Boolean get() = this is CategoryRoute || this is CategoriesRoute || this is ShowListRoute

/** How many of these pages are under everything that Discover opened. Never none: the last page can't close. */
internal fun List<NavKey>.underDiscoverLists(): Int = (indexOfFirst { it.isDiscoverList }.takeIf { it >= 0 } ?: size).coerceAtLeast(1)

/** The bottom-nav tabs, in order. New is where the app opens. */
enum class Tab(
    val route: Route,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    New(NewRoute, R.string.tab_new, AppIcons.Inbox, AppIcons.InboxFilled),
    Shows(ShowsRoute, R.string.tab_shows, AppIcons.GridView, AppIcons.GridViewFilled),
    History(HistoryRoute, R.string.tab_history, AppIcons.History, AppIcons.HistoryFilled),
}
