package com.gregmking.modemade.podcasts.feature.welcome

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.gregmking.modemade.design.material.MaterialWelcomeArt
import com.gregmking.modemade.podcasts.core.ui.AppIcons

@Composable
internal fun PlatformWelcomeArt(modifier: Modifier) = Box(modifier, Alignment.Center) {
    MaterialWelcomeArt { Icon(painterResource(AppIcons.Podcasts), null, Modifier.size(88.dp), MaterialTheme.colorScheme.onPrimaryContainer) }
}
