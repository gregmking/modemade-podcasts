package com.gregmking.modemade.podcasts.feature.transcript

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.motion.Motion

/** One stretch of speech in large words. What's being [said] is in ink, and the rest waits. */
@Composable
internal fun PlatformTranscriptLine(text: AnnotatedString, @Suppress("UNUSED_PARAMETER") time: String?, @Suppress("UNUSED_PARAMETER") searching: Boolean, @Suppress("UNUSED_PARAMETER") said: Boolean,
    quiet: Boolean, press: Modifier, above: @Composable ColumnScope.() -> Unit) {
    val colors = Modemade.tokens.colors
    val ink by animateColorAsState(if (quiet) colors.secondaryText else colors.onPage, Motion.color(), label = "line-ink")
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(16.dp)).then(press).padding(horizontal = 16.dp, vertical = 6.dp)) {
        above()
        BasicText(text, style = Modemade.tokens.typography.title.copy(fontSize = 20.sp, lineHeight = 28.sp, color = ink))
    }
}
