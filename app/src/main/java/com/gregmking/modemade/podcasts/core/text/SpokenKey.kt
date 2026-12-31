package com.gregmking.modemade.podcasts.core.text

import com.gregmking.modemade.common.searchKey

private val NotWords = Regex("[^\\p{L}\\p{N}]+")

/** A name as it's said: no case, accents or punctuation, and no leading "the". */
fun spokenKey(name: String): String = NotWords.replace(searchKey(name), " ").trim().removePrefix("the ")
