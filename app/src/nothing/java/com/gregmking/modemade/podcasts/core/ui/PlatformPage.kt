package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.AppIconButton
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.design.api.UiSymbol
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.core.design.PageSide

/** Back on a line of its own with what else there is to press, then the page's name in the display face. It stays put. */
@Composable
internal fun PlatformPage(title: String, detail: String?, large: Boolean, onBack: () -> Unit, modifier: Modifier, actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit) {
    val type = Modemade.tokens.typography
    val quiet = Modemade.tokens.colors.secondaryText
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column((if (large) Modifier.widthIn(max = 720.dp) else Modifier).fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = PageSide, vertical = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                AppIconButton(UiSymbol.Back, stringResource(R.string.back), onBack, filled = true)
                if (large) Spacer(Modifier.weight(1f)) else Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    if (title.isNotEmpty()) AppStyledText(title, type.title, Modifier.semantics { heading() }, maxLines = 1)
                    detail?.let { AppStyledText(it, type.supporting, color = quiet, maxLines = 1) }
                }
                actions()
            }
            if (large) {
                AppStyledText(title, type.hero.copy(fontSize = 46.sp, lineHeight = 50.sp, letterSpacing = (-1.15).sp),
                    Modifier.padding(start = PageSide, end = PageSide, top = 8.dp).semantics { heading() })
                detail?.let { AppStyledText(it, type.body.copy(fontSize = 15.sp, lineHeight = 21.sp), Modifier.padding(start = PageSide, end = PageSide, top = 4.dp), quiet) }
                Spacer(Modifier.padding(top = 14.dp))
            }
            content()
        }
    }
}
