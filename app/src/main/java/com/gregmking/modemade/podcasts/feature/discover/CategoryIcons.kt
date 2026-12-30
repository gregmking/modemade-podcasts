package com.gregmking.modemade.podcasts.feature.discover

import androidx.annotation.DrawableRes
import com.gregmking.modemade.podcasts.R
import com.gregmking.modemade.podcasts.data.search.PodcastCategory

/** A picture of what a category is about. Each skin has its own under the same names. */
@get:DrawableRes
internal val PodcastCategory.icon: Int
    get() = when (this) {
        PodcastCategory.Arts -> R.drawable.ic_category_arts
        PodcastCategory.Business -> R.drawable.ic_category_business
        PodcastCategory.Comedy -> R.drawable.ic_category_comedy
        PodcastCategory.Education -> R.drawable.ic_category_education
        PodcastCategory.Fiction -> R.drawable.ic_category_fiction
        PodcastCategory.Government -> R.drawable.ic_category_government
        PodcastCategory.HealthFitness -> R.drawable.ic_category_health_fitness
        PodcastCategory.History -> R.drawable.ic_category_history
        PodcastCategory.KidsFamily -> R.drawable.ic_category_kids_family
        PodcastCategory.Leisure -> R.drawable.ic_category_leisure
        PodcastCategory.Music -> R.drawable.ic_category_music
        PodcastCategory.News -> R.drawable.ic_category_news
        PodcastCategory.ReligionSpirituality -> R.drawable.ic_category_religion_spirituality
        PodcastCategory.Science -> R.drawable.ic_category_science
        PodcastCategory.SocietyCulture -> R.drawable.ic_category_society_culture
        PodcastCategory.Sports -> R.drawable.ic_category_sports
        PodcastCategory.TVFilm -> R.drawable.ic_category_tv_film
        PodcastCategory.Technology -> R.drawable.ic_category_technology
        PodcastCategory.TrueCrime -> R.drawable.ic_category_true_crime
    }
