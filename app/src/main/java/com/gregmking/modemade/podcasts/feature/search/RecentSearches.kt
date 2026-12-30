package com.gregmking.modemade.podcasts.feature.search

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The last few things searched for, newest first. They stay on the phone. */
@Singleton
class RecentSearches @Inject constructor(@ApplicationContext context: Context) {
    private val kept = context.getSharedPreferences("recent_queries", Context.MODE_PRIVATE)
    private val _terms = MutableStateFlow(kept.getString(Key, null).orEmpty().lines().filter(String::isNotBlank))
    val terms: StateFlow<List<String>> = _terms

    /** Remembers [text], unless it may be an address: a private feed's has a key in it. */
    fun add(text: String) {
        val term = text.trim().take(LongestTerm)
        if (term.isEmpty() || term.any { it in "/:.@" }) return
        save((listOf(term) + _terms.value).distinct().take(MostTerms))
    }

    fun remove(term: String) = save(_terms.value - term)

    private fun save(terms: List<String>) {
        _terms.value = terms
        kept.edit { if (terms.isEmpty()) remove(Key) else putString(Key, terms.joinToString("\n")) }
    }

    private companion object {
        const val Key = "queries"
        const val LongestTerm = 120
        const val MostTerms = 5
    }
}
