package com.gregmking.modemade.podcasts.feature.transcript

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.podcasts.core.motion.Motion
import com.gregmking.modemade.design.api.AppStyledText
import com.gregmking.modemade.design.api.Modemade

/** One stretch of speech beside the time it starts. What's being [said] is in ink, with a red tick in the margin. */
@Composable
internal fun PlatformTranscriptLine(text: AnnotatedString, time: String?, searching: Boolean, said: Boolean, quiet: Boolean, press: Modifier, above: @Composable ColumnScope.() -> Unit) {
    val type = Modemade.tokens.typography
    val colors = Modemade.tokens.colors
    val ink by animateColorAsState(if (quiet) colors.secondaryText else colors.onPage, Motion.color(), label = "line-ink")
    val now = colors.now
    Row(Modifier.fillMaxWidth().then(press).drawBehind {
        if (said) {
            val tick = Size(16.dp.toPx(), 3.dp.toPx())
            drawRect(now, Offset(if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - tick.width, 17.5.dp.toPx()), tick)
        }
    }.padding(horizontal = 24.dp, vertical = 6.dp)) {
        if (time != null) AppStyledText(time, type.numeric.copy(fontSize = 13.sp, lineHeight = 26.sp), Modifier.widthIn(min = 58.dp).padding(end = 8.dp),
            if (said) colors.onPage else colors.secondaryText, maxLines = 1)
        Column(Modifier.weight(1f)) {
            above()
            BasicText(text, style = type.body.copy(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = if (said) FontWeight.SemiBold else FontWeight.Normal, color = ink))
        }
    }
}
