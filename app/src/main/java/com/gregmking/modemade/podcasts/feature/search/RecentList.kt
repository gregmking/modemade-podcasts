package com.gregmking.modemade.podcasts.feature.search

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.api.UiHaptic
import com.gregmking.modemade.design.api.rememberUiHaptics

/** Before anything is typed: what was searched for lately, and the way in for a show that search doesn't find. */
internal fun LazyListScope.recentSearches(terms: List<String>, onSearch: (String) -> Unit, onRemove: (String) -> Unit, onAddress: () -> Unit) {
    if (terms.isNotEmpty()) item(key = "recent", contentType = "label") { PlatformRecentLabel(Modifier.animateItem()) }
    itemsIndexed(terms, key = { _, term -> "recent:$term" }, contentType = { _, _ -> "recent" }) { i, term ->
        val haptics = rememberUiHaptics()
        PlatformRecentRow(term, i, terms.size, { onSearch(term) }, { haptics(UiHaptic.Select); onRemove(term) }, Modifier.animateItem())
    }
    item(key = "address", contentType = "address") {
        PlatformAddressRow(stringResource(R.string.search_add_by_address), null, busy = false, onAddress, Modifier.animateItem())
    }
}
