package com.nuvio.tv.fork

/**
 * Fork beta.21: curated theme categories beyond standard genres
 * (Noah: "more movie categories, e.g. time fuck movies" — Mind-Bending /
 * Time Travel / Time Loop lead the list).
 *
 * Every keyword/genre/type ID below was verified against TMDB keyword
 * pages on 26 Dec 2026 (research file:
 * ~/workspace/nuvio-fork-design/category-keywords.json). TMDB semantics:
 * pipe = OR, comma = AND. Categories with no verified mapping
 * (Contained/One-Location Thriller) were dropped rather than guessed.
 * War/Western are already standard genres, so they are not duplicated
 * as themes. [voteFloor] keeps broad keywords (Revenge, Survival,
 * True Story…) from surfacing obscure keyword-spam titles.
 */
data class ForkCategory(
    val id: String,
    val label: String,
    val iconKey: String,
    val movieKeywords: String? = null,
    val tvKeywords: String? = null,
    val movieGenres: String? = null,
    val tvGenres: String? = null,
    /** TMDB discover/tv with_type (0 Documentary, 2 Miniseries, 3 Reality, 5 Talk Show). */
    val tvType: String? = null,
    val voteFloor: Int = 50
) {
    val appliesToMovie: Boolean
        get() = movieKeywords != null || movieGenres != null
    val appliesToTv: Boolean
        get() = tvKeywords != null || tvGenres != null || tvType != null

    fun keywordsFor(mediaType: ForkMediaType): String? =
        if (mediaType == ForkMediaType.MOVIE) movieKeywords else tvKeywords

    fun genresFor(mediaType: ForkMediaType): String? =
        if (mediaType == ForkMediaType.MOVIE) movieGenres else tvGenres
}

val ForkCategories: List<ForkCategory> = listOf(
    ForkCategory("mind_bending", "Mind-Bending", "mind_bending", movieKeywords = "157171|175629|3307", tvKeywords = "157171|175629|3307", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 100),
    ForkCategory("time_travel", "Time Travel", "time_travel", movieKeywords = "4379", tvKeywords = "4379", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("time_loop", "Time Loop", "time_loop", movieKeywords = "10854", tvKeywords = "10854", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 20),
    ForkCategory("twist_ending", "Twist Ending", "twist_ending", movieKeywords = "326438|275311", tvKeywords = "326438|275311", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("heist", "Heist", "heist", movieKeywords = "10051|191845", tvKeywords = "10051|191845", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("revenge", "Revenge", "revenge", movieKeywords = "9748|232766", tvKeywords = "9748|232766", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 100),
    ForkCategory("hitman", "Hitman", "hitman", movieKeywords = "2708", tvKeywords = "2708", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("spy", "Spy", "spy", movieKeywords = "470|5265", tvKeywords = "470|5265", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("gangster", "Gangster / Mafia", "gangster", movieKeywords = "3149|10391|10291", tvKeywords = "3149|10391|10291", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("superhero", "Superhero", "superhero", movieKeywords = "9715", tvKeywords = "9715", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 100),
    ForkCategory("space", "Space", "space", movieKeywords = "3801|191132|252634", tvKeywords = "3801|191132|252634", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("cyberpunk", "Cyberpunk", "cyberpunk", movieKeywords = "12190", tvKeywords = "12190", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("dystopia", "Dystopia", "dystopia", movieKeywords = "4565", tvKeywords = "4565", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 100),
    ForkCategory("post_apocalyptic", "Post-Apocalyptic", "post_apocalyptic", movieKeywords = "4458", tvKeywords = "4458", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("survival", "Survival", "survival", movieKeywords = "10349", tvKeywords = "10349", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 200),
    ForkCategory("found_footage", "Found Footage", "found_footage", movieKeywords = "163053", tvKeywords = null, movieGenres = null, tvGenres = null, tvType = null, voteFloor = 30),
    ForkCategory("horror_night", "Horror Night", "horror_night", movieKeywords = "3335", tvKeywords = null, movieGenres = "27", tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("courtroom", "Courtroom / Legal", "courtroom", movieKeywords = "214780|33519", tvKeywords = "214780|33519", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("medical", "Medical", "medical", movieKeywords = "258786|13005", tvKeywords = "258786|13005", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("prison", "Prison", "prison", movieKeywords = "378", tvKeywords = "378", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 100),
    ForkCategory("true_story", "True Story", "true_story", movieKeywords = "9672", tvKeywords = "9672", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 200),
    ForkCategory("coming_of_age", "Coming of Age", "coming_of_age", movieKeywords = "10683", tvKeywords = "10683", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 100),
    ForkCategory("feel_good", "Feel-Good", "feel_good", movieKeywords = "275276|304995|329716", tvKeywords = "275276|304995|329716", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("tearjerker", "Tearjerker", "tearjerker", movieKeywords = "156924", tvKeywords = "156924", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 30),
    ForkCategory("road_trip", "Road Trip", "road_trip", movieKeywords = "7312|240484", tvKeywords = "7312|240484", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("musical", "Musical", "musical", movieKeywords = "4344", tvKeywords = null, movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("stand_up", "Stand-Up", "stand_up", movieKeywords = "9716", tvKeywords = null, movieGenres = null, tvGenres = null, tvType = null, voteFloor = 20),
    ForkCategory("christmas", "Christmas", "christmas", movieKeywords = "207317", tvKeywords = "207317", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("limited_series", "Limited Series", "limited_series", movieKeywords = null, tvKeywords = null, movieGenres = null, tvGenres = null, tvType = "2", voteFloor = 50),
    ForkCategory("anthology", "Anthology", "anthology", movieKeywords = null, tvKeywords = "9706", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("sitcom", "Sitcom", "sitcom", movieKeywords = null, tvKeywords = "193171", movieGenres = null, tvGenres = "35", tvType = null, voteFloor = 100),
    ForkCategory("procedural", "Procedural", "procedural", movieKeywords = null, tvKeywords = "268067|207694", movieGenres = null, tvGenres = null, tvType = null, voteFloor = 50),
    ForkCategory("reality_competition", "Reality Competition", "reality_competition", movieKeywords = null, tvKeywords = "250845", movieGenres = null, tvGenres = "10764", tvType = "3", voteFloor = 20),
    ForkCategory("talk_show", "Talk Shows", "talk_show", movieKeywords = null, tvKeywords = null, movieGenres = null, tvGenres = "10767", tvType = "5", voteFloor = 20),
    ForkCategory("docuseries", "Docuseries", "docuseries", movieKeywords = null, tvKeywords = null, movieGenres = null, tvGenres = "99", tvType = "0", voteFloor = 20),
)

fun forkCategoriesFor(mediaType: ForkMediaType): List<ForkCategory> =
    ForkCategories.filter {
        if (mediaType == ForkMediaType.MOVIE) it.appliesToMovie else it.appliesToTv
    }

fun forkCategoryById(id: String?): ForkCategory? =
    ForkCategories.firstOrNull { it.id == id }
