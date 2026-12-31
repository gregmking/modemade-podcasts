package com.gregmking.modemade.podcasts.core.design

import android.content.Context
import com.gregmking.modemade.design.material.MaterialNotices

/** What this skin adds to the libraries listed in Settings, with its license. */
internal val SkinLibraries: List<Pair<String, String>> = listOf(
    "Material 3" to "Apache License 2.0", "Google Sans Flex" to "SIL Open Font License 1.1",
)

internal fun skinLicenseTitles(): List<String> = listOf("SIL Open Font License 1.1 (Google Sans Flex)")
internal fun skinLicenseText(context: Context, index: Int): String = if (index == 0) MaterialNotices.googleSansFlexLicense(context) else ""
