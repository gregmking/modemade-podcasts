package com.gregmking.modemade.podcasts.core.design

import android.content.Context
import com.gregmking.modemade.design.nothing.NothingNotices

/** What this skin adds to the libraries listed in Settings, with its license. */
internal val SkinLibraries: List<Pair<String, String>> = listOf("Geist" to "SIL Open Font License 1.1", "Lucide" to "ISC / MIT")

internal fun skinLicenseTitles(): List<String> = listOf(
    "Geist (SIL Open Font License 1.1)",
    "Geist (original SIL Open Font License 1.1)",
    "Lucide (ISC / MIT)",
)
internal fun skinLicenseText(context: Context, index: Int): String = when (index) {
    0 -> NothingNotices.geistLicense(context)
    1 -> NothingNotices.geistLegacyLicense(context)
    2 -> NothingNotices.lucideLicense(context)
    else -> ""
}
