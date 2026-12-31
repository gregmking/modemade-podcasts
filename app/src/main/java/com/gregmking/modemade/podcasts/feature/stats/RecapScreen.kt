@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.gregmking.modemade.podcasts.feature.stats

import com.gregmking.modemade.design.api.EmptyScene
import com.gregmking.modemade.design.api.AppLoadingPage
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import com.gregmking.modemade.podcasts.core.ui.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.decisions
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.CoverTheme
import com.gregmking.modemade.podcasts.core.design.rememberCoverSeed
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.podcasts.core.ui.AppIcons
import com.gregmking.modemade.podcasts.data.ListeningSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** The cards of a podcast recap, in order; any card with nothing to show is omitted. */
internal enum class RecapCard { Intro, Minutes, TopShow, TopShows, TimeSaved, Clock, Months, Summary }

private fun cardsFor(s: ListeningSummary): List<RecapCard> = buildList {
    if (RECAP_HAS_TITLE_PAGE) add(RecapCard.Intro)
    add(RecapCard.Minutes)
    if (s.topShows.isNotEmpty()) add(RecapCard.TopShow)
    if (s.topShows.size > 1) add(RecapCard.TopShows)
    if (s.totals.savedMs >= 60_000L) add(RecapCard.TimeSaved)
    if (s.patterns.peakHour != null) add(RecapCard.Clock)
    if (s.patterns.peakMonth != null) add(RecapCard.Months)
    add(RecapCard.Summary)
}

/**
 * A year in podcasts, as full-screen story cards the skin draws: swipe or tap right to advance, tap left to go
 * back. Themed in the colors of the year's top show; the final card can be shared as an image.
 */
@Composable
fun RecapScreen(
    year: Int,
    onClose: () -> Unit,
    onOpenShow: (Long) -> Unit,
    vm: RecapViewModel = hiltViewModel<RecapViewModel, RecapViewModel.Factory>(key = "recap-$year") { it.create(year) },
) {
    val summary by vm.summary.collectAsStateWithLifecycle()
    val s = summary
    val seed = rememberCoverSeed(s?.topShows?.firstOrNull()?.imageUrl)
    CoverTheme(seed = seed) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            when {
                s == null -> AppLoadingPage(stringResource(R.string.loading_listening), scene = EmptyScene.Shows)
                s.isEmpty -> Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                    CloseButton(onClose, Modifier.align(Alignment.TopEnd))
                    Text(
                        stringResource(R.string.recap_empty, year),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(32.dp),
                    )
                }
                else -> RecapPager(year, s, onClose, onOpenShow)
            }
        }
    }
}

@Composable
internal fun RecapPager(
    year: Int,
    s: ListeningSummary,
    onClose: () -> Unit,
    onOpenShow: (Long) -> Unit,
    initialPage: Int = 0,
) {
    val cards = remember(s) { cardsFor(s) }
    val pager = rememberPagerState(initialPage) { cards.size }
    val scope = rememberCoroutineScope()
    val haptics = rememberUiHaptics()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val turn = Motion.surface<Float>()
    fun go(by: Int) {
        val target = pager.currentPage + by
        if (target in cards.indices) {
            haptics(UiHaptic.Select)
            scope.launch { pager.animateScrollToPage(target, animationSpec = turn) }
        }
    }
    BackHandler(enabled = pager.currentPage > 0) { go(-1) }
    val next = stringResource(R.string.recap_next)
    val previous = stringResource(R.string.recap_previous)
    val position = stringResource(R.string.recap_card_position, pager.currentPage + 1, cards.size)

    val pages: @Composable (Modifier) -> Unit = { modifier ->
        HorizontalPager(
            state = pager,
            modifier = modifier
                .fillMaxWidth()
                .pointerInput(cards.size, rtl) {
                    detectTapGestures { offset ->
                        val back = if (rtl) offset.x > size.width * 2 / 3f else offset.x < size.width / 3f
                        go(if (back) -1 else 1)
                    }
                }
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(next) { go(1); true },
                        CustomAccessibilityAction(previous) { go(-1); true },
                    )
                },
        ) { page ->
            PlatformRecapPage(cards[page], year, s, onOpenShow)
        }
    }
    CompositionLocalProvider(LocalRecapCard provides cards[pager.currentPage]) {
        if (Modemade.decisions.recapFillsScreen) Box(Modifier.fillMaxSize()) {
            pages(Modifier.fillMaxSize())
            PlatformRecapHead(year, pager.currentPage, cards.size, position, onClose)
        } else Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            PlatformRecapHead(year, pager.currentPage, cards.size, position, onClose)
            pages(Modifier.weight(1f))
        }
    }
}

/** The page being looked at, for what's drawn over it. */
internal val LocalRecapCard = compositionLocalOf { RecapCard.Minutes }

@Composable
internal fun CloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClose, shapes = IconButtonDefaults.shapes(), modifier = modifier) {
        Icon(painterResource(AppIcons.Close), contentDescription = stringResource(R.string.recap_close))
    }
}

internal fun roundedMinutes(ms: Long): Int =
    if (ms <= 0L) 0 else ((ms + 30_000L) / 60_000L).toInt().coerceAtLeast(1)

internal suspend fun shareImage(context: Context, layer: GraphicsLayer, name: String, title: String) {
    val bitmap = layer.toImageBitmap().asAndroidBitmap()
    val file = withContext(Dispatchers.IO) {
        File(context.cacheDir, "shared").apply { mkdirs() }.resolve(name).also { f ->
            f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newUri(context.contentResolver, title, uri)
    val chooser = Intent.createChooser(send, title).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try { context.startActivity(chooser) } catch (_: ActivityNotFoundException) {}
}
