package com.gregmking.modemade.podcasts.feature.stats

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gregmking.modemade.common.StatsPeriod
import com.gregmking.modemade.common.StatsRange
import com.gregmking.modemade.common.newRecapYear
import com.gregmking.modemade.common.recapYears
import com.gregmking.modemade.common.today
import com.gregmking.modemade.podcasts.data.ListeningStats
import com.gregmking.modemade.podcasts.data.ListeningSummary
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject

/** The years with a recap, newest first, of those since the [firstPlay]. */
internal fun recapYearsSince(firstPlay: Long?, today: LocalDate, zone: ZoneId): List<Int> =
    if (firstPlay == null) emptyList() else recapYears((Instant.ofEpochMilli(firstPlay).atZone(zone).year..today.year).toList(), today)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val stats: ListeningStats,
    private val saved: SavedStateHandle,
) : ViewModel() {
    val period: StateFlow<StatsPeriod> = saved.getStateFlow(PERIOD, StatsPeriod.Week)

    fun select(period: StatsPeriod) { saved[PERIOD] = period }

    /** The selected period's stats; keeps showing the last while the next loads. Null at first. */
    val summary: StateFlow<ListeningSummary?> = combine(period, stats.changes) { p, _ -> p }
        .mapLatest { p ->
            val zone = ZoneId.systemDefault()
            stats.summary(StatsRange.of(p, ZonedDateTime.now(zone), WeekFields.of(Locale.getDefault()).firstDayOfWeek), zone)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val recapYears: StateFlow<List<Int>> = combine(stats.firstPlay, today()) { first, today ->
        recapYearsSince(first, today, ZoneId.systemDefault())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private companion object {
        const val PERIOD = "period"
    }
}

/** History › Your listening: minutes this week, or that the year's recap is out. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ListeningRowViewModel @Inject constructor(stats: ListeningStats) : ViewModel() {
    sealed interface Line {
        data class Minutes(val minutes: Long) : Line
        data class RecapReady(val year: Int) : Line
        data object Nothing : Line
    }

    val line: StateFlow<Line?> = combine(stats.changes, stats.firstPlay, today()) { _, first, today -> first to today }
        .mapLatest { (first, today) ->
            val zone = ZoneId.systemDefault()
            val ready = newRecapYear(today)?.takeIf { it in recapYearsSince(first, today, zone) }
            when {
                first == null -> Line.Nothing
                ready != null -> Line.RecapReady(ready)
                else -> {
                    val range = StatsRange.of(StatsPeriod.Week, ZonedDateTime.now(zone), WeekFields.of(Locale.getDefault()).firstDayOfWeek)
                    Line.Minutes(stats.minutes(range))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = RecapViewModel.Factory::class)
class RecapViewModel @AssistedInject constructor(
    @Assisted val year: Int,
    stats: ListeningStats,
) : ViewModel() {
    val summary: StateFlow<ListeningSummary?> = stats.changes
        .mapLatest {
            val zone = ZoneId.systemDefault()
            stats.summary(StatsRange.year(year, zone), zone)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @AssistedFactory
    interface Factory {
        fun create(year: Int): RecapViewModel
    }
}
