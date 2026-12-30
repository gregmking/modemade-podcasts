package com.gregmking.modemade.podcasts.feature.discover

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.gregmking.modemade.podcasts.R
import java.util.Locale

/** What the country with the two-letter [code] is called, in the app's language. */
@Composable
internal fun countryName(code: String): String = Locale("", code).getDisplayCountry(LocalConfiguration.current.locales[0])

/** The same inside a sentence: "the United States". */
@Composable
internal fun countryInSentence(code: String): String = countryName(code).let { if (code in WithArticle) stringResource(R.string.the_country, it) else it }

private val WithArticle = setOf("AE", "BS", "CD", "CF", "CG", "DO", "FK", "GB", "GM", "KM", "KY", "MH", "MV", "NL", "PH", "SB", "SC", "TC", "US", "VG", "VI")
