package com.gregmking.modemade.podcasts.feature.episodes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.GroupPosition
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.design.api.groupLine
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.ui.Artwork
import com.gregmking.modemade.podcasts.core.ui.clockTime
import com.gregmking.modemade.podcasts.core.ui.count
import com.gregmking.modemade.podcasts.core.ui.openSafely
import com.gregmking.modemade.podcasts.core.ui.segmentShape
import com.gregmking.modemade.podcasts.data.db.ChapterEntity

/**
 * Chapter [index] of [count]: its name and when it starts, and a button for its link when it has one. In the player the
 * rows stand on the page itself, which [container] says by having no color.
 */
@Composable
fun ChapterRow(
    chapter: ChapterEntity,
    index: Int,
    count: Int,
    current: Boolean,
    @Suppress("UNUSED_PARAMETER") playing: Boolean,
    container: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showArtwork: Boolean = false,
    fallbackArtUrl: String? = null,
    @Suppress("UNUSED_PARAMETER") progress: (() -> Float)? = null,
) {
    val type = Modemade.tokens.typography
    val c = Modemade.tokens.colors
    val bare = container.alpha == 0f
    val shape = if (bare) RoundedCornerShape(20.dp) else segmentShape(index, count)
    val fill = if (!bare) (if (current) c.selected else container) else if (current) c.onPage.copy(alpha = 0.14f) else container
    val ink = if (bare) c.onPage else if (current) c.onSelected else c.onSurface
    Row(modifier.fillMaxWidth().clip(shape).background(fill).selectable(current, onClick = onClick)
        .then(if (bare) Modifier else Modifier.groupLine(GroupPosition(index, count), c.line, 20.dp)).heightIn(min = 58.dp).padding(start = if (bare) 14.dp else 20.dp, end = if (bare) 14.dp else 20.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        if (showArtwork) Artwork(chapter.imageUrl ?: fallbackArtUrl, 44.dp, fallbackUrl = fallbackArtUrl)
        AppStyledText(chapter.title, type.rowTitle, Modifier.weight(1f).padding(vertical = 8.dp), ink)
        chapter.url?.let { url ->
            val links = LocalUriHandler.current
            AppIconButton(UiSymbol.OpenLink, stringResource(R.string.chapter_link), { links.openSafely(url) })
        }
        AppStyledText(clockTime(chapter.startMs), type.numeric, color = if (current) ink else c.secondaryText, maxLines = 1)
    }
}
