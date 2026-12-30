package com.gregmking.modemade.podcasts.data.search

import androidx.annotation.StringRes
import com.gregmking.modemade.podcasts.R

/** A narrower subject inside a category, with a chart of its own. */
enum class PodcastTopic(val number: Int, @param:StringRes val label: Int) {
    Books(1482, R.string.topic_books),
    Design(1402, R.string.topic_design),
    FashionBeauty(1459, R.string.topic_fashion_beauty),
    Food(1306, R.string.topic_food),
    PerformingArts(1405, R.string.topic_performing_arts),
    VisualArts(1406, R.string.topic_visual_arts),
    Careers(1410, R.string.topic_careers),
    Entrepreneurship(1493, R.string.topic_entrepreneurship),
    Investing(1412, R.string.topic_investing),
    Management(1491, R.string.topic_management),
    Marketing(1492, R.string.topic_marketing),
    NonProfit(1494, R.string.topic_non_profit),
    ComedyInterviews(1496, R.string.topic_comedy_interviews),
    Improv(1495, R.string.topic_improv),
    StandUp(1497, R.string.topic_stand_up),
    Courses(1501, R.string.topic_courses),
    HowTo(1499, R.string.topic_how_to),
    LanguageLearning(1498, R.string.topic_language_learning),
    SelfImprovement(1500, R.string.topic_self_improvement),
    ComedyFiction(1486, R.string.topic_comedy_fiction),
    Drama(1484, R.string.topic_drama),
    ScienceFiction(1485, R.string.topic_science_fiction),
    AlternativeHealth(1513, R.string.topic_alternative_health),
    Fitness(1514, R.string.topic_fitness),
    Medicine(1518, R.string.topic_medicine),
    MentalHealth(1517, R.string.topic_mental_health),
    Nutrition(1515, R.string.topic_nutrition),
    Sexuality(1516, R.string.topic_sexuality),
    EducationForKids(1519, R.string.topic_education_for_kids),
    Parenting(1521, R.string.topic_parenting),
    PetsAnimals(1522, R.string.topic_pets_animals),
    StoriesForKids(1520, R.string.topic_stories_for_kids),
    AnimationManga(1510, R.string.topic_animation_manga),
    Automotive(1503, R.string.topic_automotive),
    Aviation(1504, R.string.topic_aviation),
    Crafts(1506, R.string.topic_crafts),
    Games(1507, R.string.topic_games),
    Hobbies(1505, R.string.topic_hobbies),
    HomeGarden(1508, R.string.topic_home_garden),
    VideoGames(1509, R.string.topic_video_games),
    MusicCommentary(1523, R.string.topic_music_commentary),
    MusicHistory(1524, R.string.topic_music_history),
    MusicInterviews(1525, R.string.topic_music_interviews),
    BusinessNews(1490, R.string.topic_business_news),
    DailyNews(1526, R.string.topic_daily_news),
    EntertainmentNews(1531, R.string.topic_entertainment_news),
    NewsCommentary(1530, R.string.topic_news_commentary),
    Politics(1527, R.string.topic_politics),
    SportsNews(1529, R.string.topic_sports_news),
    TechNews(1528, R.string.topic_tech_news),
    Buddhism(1438, R.string.topic_buddhism),
    Christianity(1439, R.string.topic_christianity),
    Hinduism(1463, R.string.topic_hinduism),
    Islam(1440, R.string.topic_islam),
    Judaism(1441, R.string.topic_judaism),
    Religion(1532, R.string.topic_religion),
    Spirituality(1444, R.string.topic_spirituality),
    Astronomy(1538, R.string.topic_astronomy),
    Chemistry(1539, R.string.topic_chemistry),
    EarthSciences(1540, R.string.topic_earth_sciences),
    LifeSciences(1541, R.string.topic_life_sciences),
    Mathematics(1536, R.string.topic_mathematics),
    NaturalSciences(1534, R.string.topic_natural_sciences),
    Nature(1537, R.string.topic_nature),
    Physics(1542, R.string.topic_physics),
    SocialSciences(1535, R.string.topic_social_sciences),
    Documentary(1543, R.string.topic_documentary),
    PersonalJournals(1302, R.string.topic_personal_journals),
    Philosophy(1443, R.string.topic_philosophy),
    PlacesTravel(1320, R.string.topic_places_travel),
    Relationships(1544, R.string.topic_relationships),
    Baseball(1549, R.string.topic_baseball),
    Basketball(1548, R.string.topic_basketball),
    Cricket(1554, R.string.topic_cricket),
    FantasySports(1560, R.string.topic_fantasy_sports),
    Football(1547, R.string.topic_football),
    Golf(1553, R.string.topic_golf),
    Hockey(1550, R.string.topic_hockey),
    Rugby(1552, R.string.topic_rugby),
    Running(1551, R.string.topic_running),
    Soccer(1546, R.string.topic_soccer),
    Swimming(1558, R.string.topic_swimming),
    Tennis(1556, R.string.topic_tennis),
    Volleyball(1557, R.string.topic_volleyball),
    Wilderness(1559, R.string.topic_wilderness),
    Wrestling(1555, R.string.topic_wrestling),
    AfterShows(1562, R.string.topic_after_shows),
    FilmHistory(1564, R.string.topic_film_history),
    FilmInterviews(1565, R.string.topic_film_interviews),
    FilmReviews(1563, R.string.topic_film_reviews),
    TVReviews(1561, R.string.topic_tv_reviews),
}

/**
 * The categories every podcast directory shares, in the order they are listed. [number] is Apple's, for its charts.
 * A feed names one by [title]; Podcast Index splits some of those names in two, so it is known by [indexNames] as well.
 */
enum class PodcastCategory(
    val number: Int,
    val title: String,
    @param:StringRes val label: Int,
    private val indexNames: List<String>,
    val topics: List<PodcastTopic>,
) {
    Arts(
        1301, "Arts", R.string.category_arts, listOf("Arts"),
        listOf(PodcastTopic.Books, PodcastTopic.Design, PodcastTopic.FashionBeauty, PodcastTopic.Food, PodcastTopic.PerformingArts, PodcastTopic.VisualArts),
    ),
    Business(
        1321, "Business", R.string.category_business, listOf("Business"),
        listOf(PodcastTopic.Careers, PodcastTopic.Entrepreneurship, PodcastTopic.Investing, PodcastTopic.Management, PodcastTopic.Marketing, PodcastTopic.NonProfit),
    ),
    Comedy(1303, "Comedy", R.string.category_comedy, listOf("Comedy"), listOf(PodcastTopic.ComedyInterviews, PodcastTopic.Improv, PodcastTopic.StandUp)),
    Education(
        1304, "Education", R.string.category_education, listOf("Education"),
        listOf(PodcastTopic.Courses, PodcastTopic.HowTo, PodcastTopic.LanguageLearning, PodcastTopic.SelfImprovement),
    ),
    Fiction(
        1483, "Fiction", R.string.category_fiction, listOf("Fiction"),
        listOf(PodcastTopic.ComedyFiction, PodcastTopic.Drama, PodcastTopic.ScienceFiction),
    ),
    Government(1511, "Government", R.string.category_government, listOf("Government"), emptyList()),
    HealthFitness(
        1512, "Health & Fitness", R.string.category_health_fitness, listOf("Health", "Fitness"),
        listOf(PodcastTopic.AlternativeHealth, PodcastTopic.Fitness, PodcastTopic.Medicine, PodcastTopic.MentalHealth, PodcastTopic.Nutrition, PodcastTopic.Sexuality),
    ),
    History(1487, "History", R.string.category_history, listOf("History"), emptyList()),
    KidsFamily(
        1305, "Kids & Family", R.string.category_kids_family, listOf("Kids", "Family"),
        listOf(PodcastTopic.EducationForKids, PodcastTopic.Parenting, PodcastTopic.PetsAnimals, PodcastTopic.StoriesForKids),
    ),
    Leisure(
        1502, "Leisure", R.string.category_leisure, listOf("Leisure"),
        listOf(PodcastTopic.AnimationManga, PodcastTopic.Automotive, PodcastTopic.Aviation, PodcastTopic.Crafts, PodcastTopic.Games, PodcastTopic.Hobbies, PodcastTopic.HomeGarden, PodcastTopic.VideoGames),
    ),
    Music(
        1310, "Music", R.string.category_music, listOf("Music"),
        listOf(PodcastTopic.MusicCommentary, PodcastTopic.MusicHistory, PodcastTopic.MusicInterviews),
    ),
    News(
        1489, "News", R.string.category_news, listOf("News"),
        listOf(PodcastTopic.BusinessNews, PodcastTopic.DailyNews, PodcastTopic.EntertainmentNews, PodcastTopic.NewsCommentary, PodcastTopic.Politics, PodcastTopic.SportsNews, PodcastTopic.TechNews),
    ),
    ReligionSpirituality(
        1314, "Religion & Spirituality", R.string.category_religion_spirituality, listOf("Religion", "Spirituality"),
        listOf(PodcastTopic.Buddhism, PodcastTopic.Christianity, PodcastTopic.Hinduism, PodcastTopic.Islam, PodcastTopic.Judaism, PodcastTopic.Religion, PodcastTopic.Spirituality),
    ),
    Science(
        1533, "Science", R.string.category_science, listOf("Science"),
        listOf(PodcastTopic.Astronomy, PodcastTopic.Chemistry, PodcastTopic.EarthSciences, PodcastTopic.LifeSciences, PodcastTopic.Mathematics, PodcastTopic.NaturalSciences, PodcastTopic.Nature, PodcastTopic.Physics, PodcastTopic.SocialSciences),
    ),
    SocietyCulture(
        1324, "Society & Culture", R.string.category_society_culture, listOf("Society", "Culture"),
        listOf(PodcastTopic.Documentary, PodcastTopic.PersonalJournals, PodcastTopic.Philosophy, PodcastTopic.PlacesTravel, PodcastTopic.Relationships),
    ),
    Sports(
        1545, "Sports", R.string.category_sports, listOf("Sports"),
        listOf(PodcastTopic.Baseball, PodcastTopic.Basketball, PodcastTopic.Cricket, PodcastTopic.FantasySports, PodcastTopic.Football, PodcastTopic.Golf, PodcastTopic.Hockey, PodcastTopic.Rugby, PodcastTopic.Running, PodcastTopic.Soccer, PodcastTopic.Swimming, PodcastTopic.Tennis, PodcastTopic.Volleyball, PodcastTopic.Wilderness, PodcastTopic.Wrestling),
    ),
    TVFilm(
        1309, "TV & Film", R.string.category_tv_film, listOf("TV", "Film"),
        listOf(PodcastTopic.AfterShows, PodcastTopic.FilmHistory, PodcastTopic.FilmInterviews, PodcastTopic.FilmReviews, PodcastTopic.TVReviews),
    ),
    Technology(1318, "Technology", R.string.category_technology, listOf("Technology"), emptyList()),
    TrueCrime(1488, "True Crime", R.string.category_true_crime, listOf("True Crime"), emptyList()),
    ;

    companion object {
        private val byName = entries.flatMap { category -> (category.indexNames + category.title).map { it.lowercase() to category } }.toMap()

        /** The category a feed or directory calls [name], or null for one that isn't on the list. */
        fun named(name: String): PodcastCategory? = byName[name.trim().lowercase()]
    }
}
