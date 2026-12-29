package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.gregmking.modemade.podcasts.core.ui.SkinToggleAction
import com.gregmking.modemade.design.api.AppButton
import com.gregmking.modemade.design.api.ButtonKind

/** Search actions keep the same callbacks; only the selected compile-time skin differs. */
@Composable
internal fun DiscoveryRecentQuery(term: String, onClick: () -> Unit) {
    AppButton(term, onClick, kind = ButtonKind.Secondary)
}

@Composable
internal fun DiscoveryCategory(name: String, selected: Boolean, onClick: () -> Unit) {
    SkinToggleAction(name, selected, { onClick() }, choice = true)
}
