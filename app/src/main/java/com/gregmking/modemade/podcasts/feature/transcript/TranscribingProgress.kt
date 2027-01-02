package com.gregmking.modemade.podcasts.feature.transcript

import com.gregmking.modemade.design.api.Modemade
import com.gregmking.modemade.podcasts.core.ui.Text
import com.gregmking.modemade.design.api.AppProgressLine
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.ButtonKind
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.transcription.TranscriptionStatus
import com.gregmking.modemade.podcasts.transcription.TranscriptionWorker
import java.text.NumberFormat

/** How transcribing is going: what it's doing, how far along it is, and Stop. */
@Composable
internal fun TranscribingProgress(status: TranscriptionStatus.Running, onStop: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Unpacking has no measure of how far along it is.
        val measured = status.stage != TranscriptionWorker.Stage.Unpack
        val label = stringResource(status.stage.label)
        Text(
            if (measured) stringResource(R.string.transcribing_progress, label, NumberFormat.getPercentInstance().format(status.fraction)) else label,
            style = Modemade.tokens.typography.label,
            color = Modemade.tokens.colors.secondaryText,
        )
        AppProgressLine(if (measured) ({ status.fraction }) else null)
        AppButton(stringResource(R.string.stop), onStop, kind = ButtonKind.Text)
    }
}
