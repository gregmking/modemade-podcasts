package com.gregmking.modemade.podcasts.core.design

import android.content.Context
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.design.oneui.OneUiNotices

/** What this skin adds to the libraries listed in Settings, with its license. */
internal val SkinLibraries: List<Pair<String, String>> = listOf("Figtree" to "SIL Open Font License 1.1", "Lucide" to "ISC and MIT licenses")

internal fun skinLicenseTitles(): List<String> = listOf("Figtree (SIL Open Font License 1.1)", "Lucide (ISC / MIT)")
internal fun skinLicenseText(context: Context, index: Int): String = when (index) {
    0 -> OneUiNotices.figtreeLicense(context)
    1 -> context.resources.openRawResource(R.raw.license_lucide_isc_mit).bufferedReader(Charsets.UTF_8).use { it.readText() }
    else -> ""
}
