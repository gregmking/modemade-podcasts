package com.gregmking.modemade.podcasts.feature.transcript

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gregmking.modemade.podcasts.core.motion.Motion

/** One stretch of speech. What's being [said] sits in a bubble of the cover's color. Its weight stays, so its words don't wrap differently. */
@Composable
internal fun PlatformTranscriptLine(text: AnnotatedString, time: String?, searching: Boolean, said: Boolean, quiet: Boolean, press: Modifier, above: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (said) scheme.primaryContainer else scheme.primaryContainer.copy(alpha = 0f), Motion.color(), label = "line-fill")
    val ink by animateColorAsState(if (said) scheme.onPrimaryContainer else if (quiet) scheme.onSurfaceVariant else scheme.onSurface, Motion.color(), label = "line-ink")
    val room by animateDpAsState(if (said) 14.dp else 8.dp, Motion.component(), label = "line-room")
    Column(Modifier.padding(horizontal = 8.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(fill).then(press)
        .padding(horizontal = 16.dp, vertical = room.coerceAtLeast(0.dp))) {
        above()
        if (searching && time != null) Text(time, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, lineHeight = 29.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.1).sp), color = ink)
    }
}
