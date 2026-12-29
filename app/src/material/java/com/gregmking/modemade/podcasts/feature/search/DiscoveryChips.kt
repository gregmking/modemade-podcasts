package com.gregmking.modemade.podcasts.feature.search

import com.gregmking.modemade.podcasts.core.ui.FilterChip
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*

/** Search actions keep the same callbacks; only the selected compile-time skin differs. */
@Composable
internal fun DiscoveryRecentQuery(term: String, onClick: () -> Unit) {
    AssistChip(onClick, { Text(term) })
}

@Composable
internal fun DiscoveryCategory(name: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected, onClick, { Text(name) })
}
