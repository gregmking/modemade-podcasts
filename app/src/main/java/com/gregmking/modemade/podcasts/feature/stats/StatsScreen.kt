@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.gregmking.modemade.podcasts.feature.stats

import com.gregmking.modemade.podcasts.core.ui.PlatformPage
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.data.ListeningSummary
import com.gregmking.modemade.podcasts.data.StatsPeriod

/**
 * Your listening: minutes listened, time saved by trimming silence and skipping ads, top shows,
 * when you listen (for week, month, year or all time), and yearly recaps.
 */
@Composable
fun StatsScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenShow: (Long) -> Unit,
    onRecap: (Int) -> Unit,
    vm: StatsViewModel = hiltViewModel(),
) {
    val period by vm.period.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val years by vm.recapYears.collectAsStateWithLifecycle()
    StatsContent(
        period = period,
        summary = summary,
        years = years,
        contentPadding = contentPadding,
        onSelect = vm::select,
        onBack = onBack,
        onOpenShow = onOpenShow,
        onRecap = onRecap,
    )
}

@Composable
internal fun StatsContent(
    period: StatsPeriod,
    summary: ListeningSummary?,
    years: List<Int>,
    contentPadding: PaddingValues,
    onSelect: (StatsPeriod) -> Unit,
    onBack: () -> Unit,
    onOpenShow: (Long) -> Unit,
    onRecap: (Int) -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current

    PlatformPage(stringResource(R.string.listening), null, large = true, onBack = onBack,
        modifier = Modifier.padding(start = contentPadding.calculateStartPadding(layoutDirection), end = contentPadding.calculateEndPadding(layoutDirection)), actions = {}) {
        LazyColumn(
            contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            platformStats(period, summary, years, onSelect, onOpenShow, onRecap)
        }
    }
}
