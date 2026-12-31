package com.gregmking.modemade.podcasts.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.gregmking.modemade.common.matchRanges
import com.gregmking.modemade.common.searchKey

/** The words of a query, for [highlight]. */
fun queryWords(query: String): List<String> = searchKey(query).split(Regex("\\s+")).filter { it.isNotEmpty() }.distinct()

/** Bolds each place in [text] that one of the query's [words] matches, wherever [matchRanges] finds it. */
fun highlight(text: String, words: List<String>, color: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    for (range in matchRanges(text, words)) addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color), range.first, range.last + 1)
}
