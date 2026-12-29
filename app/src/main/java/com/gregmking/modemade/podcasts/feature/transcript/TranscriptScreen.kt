package com.gregmking.modemade.podcasts.feature.transcript

import androidx.activity.compose.BackHandler
import com.gregmking.modemade.design.api.AppText
import com.gregmking.modemade.design.api.TextRole
import com.gregmking.modemade.design.api.TextTone
import com.gregmking.modemade.podcasts.core.design.IS_NOTHING_SKIN
import com.gregmking.modemade.podcasts.core.ui.NothingIconAction
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import com.gregmking.modemade.podcasts.core.ui.IconButton
import androidx.compose.material3.IconButtonDefaults
import com.gregmking.modemade.podcasts.core.ui.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.page
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.core.ui.LocalNowPlaying
import com.gregmking.modemade.podcasts.feature.player.LocalPlayerActions
import kotlinx.coroutines.delay

/**
 * An episode's transcript on a page of its own, opened from the episode's page. While the episode
 * is playing it follows along; otherwise tapping a line plays the episode from there.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TranscriptScreen(
    episodeId: Long,
    title: String,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    vm: TranscriptViewModel = hiltViewModel(key = "transcript-$episodeId"),
) {
    LaunchedEffect(episodeId) { vm.show(episodeId) }
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = LocalPlayerActions.current
    val nowPlaying = LocalNowPlaying.current
    val current = nowPlaying.isCurrent(episodeId)
    // The player's place, read twice a second while this episode plays.
    val position by produceState(0L, current, nowPlaying.playing) {
        while (current) {
            value = actions.positionOf(episodeId) ?: 0L
            if (!nowPlaying.playing) break
            delay(500)
        }
    }
    val ads by vm.ads.collectAsStateWithLifecycle()
    var searchOpen by rememberSaveable(episodeId) { mutableStateOf(false) }
    BackHandler(enabled = searchOpen) { searchOpen = false }
    MeteredTranscribeDialog(vm)
    val layoutDirection = LocalLayoutDirection.current
    Column(
        Modifier.fillMaxSize().padding(
            start = contentPadding.calculateStartPadding(layoutDirection),
            end = contentPadding.calculateEndPadding(layoutDirection),
            bottom = contentPadding.calculateBottomPadding(),
        ),
    ) {
        if (IS_NOTHING_SKIN) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NothingIconAction(AppIcons.ArrowBack, stringResource(R.string.back), { if (searchOpen) searchOpen = false else onBack() })
                Column(Modifier.weight(1f)) {
                    AppText(stringResource(R.string.transcript), Modifier.semantics { heading() }, role = TextRole.Display)
                    AppText(title, role = TextRole.Supporting, tone = TextTone.Secondary, maxLines = 2)
                }
                if (state is TranscriptState.Ready) NothingIconAction(AppIcons.Search, stringResource(R.string.transcript_search), { searchOpen = !searchOpen })
            }
        } else TopAppBar(
            title = {
                Column {
                    Text(stringResource(R.string.transcript), modifier = Modifier.semantics { heading() })
                    Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            navigationIcon = {
                IconButton(onClick = { if (searchOpen) searchOpen = false else onBack() }, shapes = IconButtonDefaults.shapes()) {
                    Icon(painterResource(AppIcons.ArrowBack), contentDescription = stringResource(R.string.back))
                }
            },
            actions = {
                if (state is TranscriptState.Ready) {
                    IconToggleButton(
                        checked = searchOpen,
                        onCheckedChange = { searchOpen = it },
                        shapes = IconButtonDefaults.toggleableShapes(),
                    ) {
                        Icon(painterResource(AppIcons.Search), contentDescription = stringResource(R.string.transcript_search))
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.page),
        )
        val item by androidx.compose.runtime.remember(episodeId) { vm.episode(episodeId) }.collectAsStateWithLifecycle(null)
        TranscriptView(
            episode = item,
            state = state,
            positionMs = if (current) ({ position }) else null,
            onSeek = { ms -> actions.play(episodeId, ms) },
            onRetry = vm::retry,
            onTranscribe = { vm.transcribe() },
            onStop = vm::stop,
            modifier = Modifier.fillMaxSize(),
            ads = ads,
            searchOpen = searchOpen,
            onCloseSearch = { searchOpen = false },
        )
    }
}
