package com.gregmking.modemade.podcasts.feature.transcript

import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.ButtonKind
import com.gregmking.modemade.design.api.Modemade
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.transcription.TranscriptionStatus
import com.gregmking.modemade.podcasts.transcription.TranscriptionWorker
import java.text.NumberFormat

/** How transcribing is going: what it's doing, a bar, and Stop. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TranscribingProgress(status: TranscriptionStatus.Running, onStop: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Unpacking has no measure of how far along it is.
        val measured = status.stage != TranscriptionWorker.Stage.Unpack
        val label = stringResource(status.stage.label)
        Text(
            if (measured) stringResource(R.string.transcribing_progress, label, NumberFormat.getPercentInstance().format(status.fraction)) else label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val shown by animateFloatAsState(status.fraction, MaterialTheme.motionScheme.defaultEffectsSpec(), label = "transcribe-progress")
        if (measured) LinearProgressIndicator(progress = { shown }, modifier = Modifier.fillMaxWidth(), color = Modemade.tokens.colors.accent)
        else LinearProgressIndicator(Modifier.fillMaxWidth(), color = Modemade.tokens.colors.accent)
        AppButton(stringResource(R.string.stop), onStop, kind = ButtonKind.Text)
    }
}
