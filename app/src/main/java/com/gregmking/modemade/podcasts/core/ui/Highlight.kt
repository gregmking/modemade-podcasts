package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import com.gregmking.modemade.common.matchRanges
import com.gregmking.modemade.common.searchKey
import com.gregmking.modemade.design.api.matchStyle

/** The words of a query, for [highlight]. */
fun queryWords(query: String): List<String> = searchKey(query).split(Regex("\\s+")).filter { it.isNotEmpty() }.distinct()

/** Marks each place in [text] that one of the query's [words] matches, wherever [matchRanges] finds it, with a tint of the [accent]. */
fun highlight(text: String, words: List<String>, accent: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    for (range in matchRanges(text, words)) addStyle(matchStyle(accent), range.first, range.last + 1)
}
