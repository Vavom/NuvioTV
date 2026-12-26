package com.nuvio.tv.fork

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.remote.api.TmdbApi
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Fork beta.23 home extras (Noah, 26 Dec):
 *  1. Live-match hero takeover — only a SCHEDULED event proven live with
 *     a real start time in progress replaces the movie hero. 24/7
 *     channels have no start time / aren't events, so they can never
 *     trigger it.
 *  2. Mood tiles (dark glass, beta.21 categories) in the scroll-down area.
 *  3. A dynamic featured-collection banner that rotates by date +
 *     time-of-day + weekend, backed by a real TMDB discover query.
 */

// ── Live hero takeover ──────────────────────────────────────────────────

/**
 * Takeover candidates from Live TV's proven-live list, best first:
 * football before other sports, then league priority (Premier League
 * first, as in Live TV), then most recently started. The scheduled-event
 * gate is strict: isEvent + isLive + a parsed start time at/before now
 * within 6h. Always-on channels fail every part of that.
 */
fun forkLiveHeroCandidates(
    liveNow: List<ForkLiveItem>,
    nowMillis: Long = System.currentTimeMillis()
): List<ForkLiveItem> = liveNow
    .filter { item ->
        val start = item.startEpochMillis
        item.isEvent && item.isLive && start != null &&
            start <= nowMillis && nowMillis - start <= 6 * 60 * 60 * 1000L
    }
    .sortedWith(
        compareBy<ForkLiveItem> { if (it.category == "Football") 0 else 1 }
            .thenBy { it.league?.let(::leagueOrder) ?: Int.MAX_VALUE }
            .thenByDescending { it.startEpochMillis ?: 0L }
    )

@Composable
fun ForkLiveHeroTakeover(
    item: ForkLiveItem,
    onWatch: () -> Unit,
    watchFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        // Full-bleed match artwork fading into the page / under the nav.
        val artwork = item.backgroundUrl ?: item.posterUrl
        if (artwork != null) {
            AsyncImage(
                model = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF14213D), Color(0xFF07090F))
                        )
                    )
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.45f),
                        0.35f to Color.Transparent,
                        0.72f to Color(0xFF07090F).copy(alpha = 0.82f),
                        1f to Color(0xFF07090F)
                    )
                )
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF07090F).copy(alpha = 0.78f), Color.Transparent)
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 48.dp, end = 48.dp, top = 84.dp)
                .fillMaxWidth(0.72f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Red LIVE badge.
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFE50914))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "LIVE",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.width(14.dp))
                if (item.league != null) {
                    ForkLeagueLogoOrIcon(
                        league = item.league,
                        fallbackIcon = Icons.Default.EmojiEvents,
                        logoHeight = 30.dp,
                        logoMaxWidth = 110.dp,
                        iconTint = Color.White,
                        darkInset = true
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    text = item.eyebrow,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = if (item.homeTeam != null && item.awayTeam != null) {
                    "${item.homeTeam} v ${item.awayTeam}"
                } else {
                    item.title
                },
                color = Color.White,
                fontSize = 46.sp,
                lineHeight = 50.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val scoreLine = listOfNotNull(item.scoreLabel, item.periodLabel)
                .joinToString("  ·  ")
            if (scoreLine.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = scoreLine,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ForkFocusableBox(
                    onClick = onWatch,
                    shape = RoundedCornerShape(999.dp),
                    backgroundColor = Color.White,
                    modifier = Modifier.focusRequester(watchFocusRequester)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFF07090F),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Watch Live",
                            color = Color(0xFF07090F),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                if (item.logoUrl != null) {
                    Spacer(Modifier.width(14.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        AsyncImage(
                            model = item.logoUrl,
                            contentDescription = item.sourceLabel,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(26.dp)
                        )
                    }
                }
            }
        }
    }
}

// ── Dynamic featured collections ────────────────────────────────────────

data class ForkCollection(
    val id: String,
    val title: String,
    val tagline: String,
    /** Beta.21 category id backing the query, when themed. */
    val categoryId: String? = null,
    val genreId: Int? = null,
    val sort: ForkSort = ForkSort.POPULAR,
    val voteFloor: Int = 100,
    val minRating: Double? = null,
    val maxRuntimeMinutes: Int? = null,
    /** Weekend-leaning collections get priority Sat/Sun. */
    val weekend: Boolean = false,
    val evening: Boolean = false
)

val ForkCollections: List<ForkCollection> = listOf(
    ForkCollection("weekend_escapes", "Weekend Escapes", "Big, joyful adventures for a day off", genreId = 12, voteFloor = 300, weekend = true),
    ForkCollection("mind_benders", "Mind-Benders", "Films that rewire your brain", categoryId = "mind_bending", evening = true),
    ForkCollection("ninety_minute_thrillers", "90-Minute Thrillers", "All tension, no filler", genreId = 53, voteFloor = 200, maxRuntimeMinutes = 100, evening = true),
    ForkCollection("true_stories", "Based on True Stories", "Stranger than fiction", categoryId = "true_story"),
    ForkCollection("time_travel_essentials", "Time Travel Essentials", "Loops, paradoxes and second chances", categoryId = "time_travel"),
    ForkCollection("feel_good_friday", "Feel-Good Friday", "Guaranteed mood lifters", categoryId = "feel_good", weekend = true),
    ForkCollection("heist_night", "Heist Night", "One last job…", categoryId = "heist", evening = true),
    ForkCollection("space_odyssey", "Space Odyssey", "Out among the stars", categoryId = "space"),
    ForkCollection("tearjerker", "Tearjerkers", "Keep the tissues close", categoryId = "tearjerker", evening = true),
    ForkCollection("hidden_gems", "Hidden Gems", "Loved by critics, missed by everyone else", sort = ForkSort.TOP_RATED, voteFloor = 150, minRating = 7.5),
    ForkCollection("revenge", "Revenge Served Cold", "Payback, perfectly plotted", categoryId = "revenge", evening = true),
    ForkCollection("family_movie_night", "Family Movie Night", "Something for everyone on the sofa", genreId = 10751, voteFloor = 300, weekend = true),
    ForkCollection("twist_endings", "Twist Endings", "You will not see it coming", categoryId = "twist_ending", evening = true),
    ForkCollection("road_trips", "Road Trips", "Windows down, volume up", categoryId = "road_trip", weekend = true)
)

fun forkCollectionById(id: String?): ForkCollection? =
    ForkCollections.firstOrNull { it.id == id }

/**
 * Rotation: two slots a day (daytime / evening from 17:00), seeded by
 * epoch-day so it changes daily and differs morning vs evening.
 * Weekend slots prefer weekend-tagged collections, evening slots
 * evening-tagged. Never the same collection as the previous day's
 * same slot (bumped to the next in the pool if the seed repeats).
 */
fun forkCollectionForNow(now: LocalDateTime = LocalDateTime.now()): ForkCollection {
    val evening = now.hour >= 17
    val weekend = now.dayOfWeek == DayOfWeek.SATURDAY ||
        now.dayOfWeek == DayOfWeek.SUNDAY
    fun pick(epochDay: Long): ForkCollection {
        val pool = ForkCollections.filter {
            (!weekend || it.weekend || epochDay % 3L == 0L) &&
                (!evening || it.evening || epochDay % 3L == 1L)
        }.ifEmpty { ForkCollections }
        val seed = epochDay * 31L + (if (evening) 7L else 0L) +
            (if (weekend) 13L else 0L)
        val idx = ((seed * 2654435761L) ushr 16).mod(pool.size.toLong()).toInt()
        return pool[idx]
    }
    val today = now.toLocalDate().toEpochDay()
    val chosen = pick(today)
    return if (chosen.id == pick(today - 1).id) {
        ForkCollections[(ForkCollections.indexOf(chosen) + 1) % ForkCollections.size]
    } else {
        chosen
    }
}

/** Today's featured collection followed by the next in rotation (side cards). */
fun forkCollectionRotation(now: LocalDateTime = LocalDateTime.now()): List<ForkCollection> {
    val first = forkCollectionForNow(now)
    val start = ForkCollections.indexOf(first)
    return List(3) { ForkCollections[(start + it) % ForkCollections.size] }
}

data class ForkCollectionArt(val backdropUrl: String?, val totalResults: Int?)

data class ForkPickedItem(
    val tmdbId: Int, val title: String, val posterUrl: String?,
    val backdropUrl: String?, val year: String?, val rating: Double?
)

@HiltViewModel
class HomeExtrasViewModel @Inject constructor(
    private val tmdbApi: TmdbApi
) : ViewModel() {
    private val _backdropUrl = MutableStateFlow<String?>(null)
    val backdropUrl: StateFlow<String?> = _backdropUrl.asStateFlow()
    private val _collectionArt =
        MutableStateFlow<Map<String, ForkCollectionArt>>(emptyMap())
    val collectionArt: StateFlow<Map<String, ForkCollectionArt>> =
        _collectionArt.asStateFlow()
    private val _picked = MutableStateFlow<List<ForkPickedItem>>(emptyList())
    val picked: StateFlow<List<ForkPickedItem>> = _picked.asStateFlow()
    private val loadedArtFor = mutableSetOf<String>()
    private var pickedLoaded = false
    private val _pickedBasis = MutableStateFlow<String?>(null)
    val pickedBasis: StateFlow<String?> = _pickedBasis.asStateFlow()

    fun loadEditorial(
        collections: List<ForkCollection>,
        genreSignals: List<String> = emptyList(),
        excludeTitles: Set<String> = emptySet()
    ) {
        collections.forEach { loadCollectionArtwork(it) }
        if (pickedLoaded && genreSignals.isEmpty()) return
        if (pickedLoaded && _pickedBasis.value?.startsWith("Based on") == true) return
        pickedLoaded = true
        viewModelScope.launch {
            runCatching {
                if (BuildConfig.TMDB_API_KEY.isBlank()) return@runCatching
                // Beta.24 personalisation: weight by the genres Noah
                // actually watches (Continue Watching signals passed in),
                // exclude in-progress titles, fall back to top-rated.
                val topGenreIds = genreSignals
                    .mapNotNull { name ->
                        ForkMovieGenres.firstOrNull {
                            it.name.equals(name.trim(), ignoreCase = true) ||
                                (name.contains("Science Fiction", true) &&
                                    it.name == "Sci-Fi")
                        }?.id
                    }
                    .groupingBy { it }.eachCount().entries
                    .sortedByDescending { it.value }
                    .take(3).map { it.key }
                suspend fun query(genres: String?, rating: Double, votes: Int) =
                    tmdbApi.discoverMovies(
                        apiKey = BuildConfig.TMDB_API_KEY,
                        language = "en-US",
                        page = 1,
                        sortBy = "vote_average.desc",
                        voteCountGte = votes,
                        withGenres = genres,
                        releaseDateLte = forkToday().toString(),
                        voteAverageGte = rating
                    ).body()?.results.orEmpty()
                var results = if (topGenreIds.isNotEmpty()) {
                    query(topGenreIds.joinToString("|"), 7.0, 300)
                } else {
                    emptyList()
                }
                val personalised = results.size >= 6
                if (!personalised) {
                    results = query(null, 7.5, 1000)
                }
                _pickedBasis.value = if (personalised) {
                    val names = topGenreIds.mapNotNull { id ->
                        ForkMovieGenres.firstOrNull { it.id == id }?.name
                    }
                    "Based on what you watch · ${names.joinToString(", ")}"
                } else {
                    "Top rated on TMDB"
                }
                _picked.value = results
                    .filter { forkIsReleasedOrUnknown(it.releaseDate, forkToday()) }
                    .filter {
                        (it.title ?: it.name ?: "").lowercase().trim() !in
                            excludeTitles
                    }
                    .take(18)
                    .map {
                        ForkPickedItem(
                            tmdbId = it.id,
                            title = it.title ?: it.name ?: "Untitled",
                            posterUrl = it.posterPath?.let { p ->
                                "https://image.tmdb.org/t/p/w500$p"
                            },
                            backdropUrl = it.backdropPath?.let { b ->
                                "https://image.tmdb.org/t/p/w780$b"
                            },
                            year = it.releaseDate?.take(4),
                            rating = it.voteAverage?.takeIf { r -> r > 0 }
                        )
                    }
            }
        }
    }

    fun loadCollectionArtwork(collection: ForkCollection) {
        if (!loadedArtFor.add(collection.id)) return
        viewModelScope.launch {
            runCatching {
                if (BuildConfig.TMDB_API_KEY.isBlank()) return@runCatching
                val category = forkCategoryById(collection.categoryId)
                val response = tmdbApi.discoverMovies(
                    apiKey = BuildConfig.TMDB_API_KEY,
                    language = "en-US",
                    page = 1,
                    sortBy = collection.sort.movieSortBy,
                    voteCountGte = collection.voteFloor,
                    withGenres = listOfNotNull(
                        collection.genreId?.toString(),
                        category?.movieGenres
                    ).joinToString(",").ifBlank { null },
                    releaseDateLte = forkToday().toString(),
                    voteAverageGte = collection.minRating,
                    withKeywords = category?.movieKeywords,
                    withRuntimeLte = collection.maxRuntimeMinutes
                )
                val backdrop = response.body()?.results
                    ?.firstOrNull { it.backdropPath != null }?.backdropPath
                val url = backdrop?.let { "https://image.tmdb.org/t/p/w1280$it" }
                if (url != null) _backdropUrl.value = url
                _collectionArt.value = _collectionArt.value + (
                    collection.id to ForkCollectionArt(
                        backdropUrl = url,
                        totalResults = response.body()?.totalResults
                    )
                )
            }
        }
    }
}

// ── Scroll-down sections ────────────────────────────────────────────────

private val ForkMoodCategoryIds = listOf(
    "time_loop", "mind_bending", "heist", "feel_good", "tearjerker",
    "true_story", "time_travel", "twist_ending", "revenge", "space",
    "survival", "horror_night", "superhero", "road_trip"
)

// Dark glass tints (deep, desaturated — not flat bright blocks).
private val ForkMoodTints = listOf(
    Color(0xFF1B2A4A), Color(0xFF2A1B4A), Color(0xFF123332), Color(0xFF3A2A12),
    Color(0xFF3A1626), Color(0xFF16283A), Color(0xFF241A3A), Color(0xFF12301E)
)

@Composable
fun ForkMoodTilesRow(onCategoryClick: (String) -> Unit) {
    val categories = ForkMoodCategoryIds.mapNotNull(::forkCategoryById)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "What are you in the mood for?",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 48.dp, bottom = 12.dp)
        )
        ForkPillRail(spacing = 14.dp, verticalPadding = 6.dp) {
            items(categories, key = { it.id }) { category ->
                val tint = ForkMoodTints[
                    (category.id.hashCode() and Int.MAX_VALUE) % ForkMoodTints.size
                ]
                ForkFocusableBox(
                    onClick = { onCategoryClick(category.id) },
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = tint,
                    focusedScale = 1.05f,
                    modifier = Modifier
                        .width(216.dp)
                        .height(104.dp)
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.10f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.35f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Icon(
                            imageVector = forkCategoryIcon(category.iconKey),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = category.label,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ForkCollectionBanner(
    collection: ForkCollection,
    onClick: () -> Unit,
    viewModel: HomeExtrasViewModel = hiltViewModel()
) {
    LaunchedEffect(collection.id) { viewModel.loadCollectionArtwork(collection) }
    val backdropUrl by viewModel.backdropUrl.collectAsState()
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Featured collection",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 48.dp, bottom = 12.dp)
        )
        ForkFocusableBox(
            onClick = onClick,
            shape = RoundedCornerShape(18.dp),
            backgroundColor = Color(0xFF10141F),
            focusedScale = 1.02f,
            modifier = Modifier
                .padding(horizontal = 48.dp)
                .fillMaxWidth()
                .height(190.dp)
        ) {
            if (backdropUrl != null) {
                AsyncImage(
                    model = backdropUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF07090F).copy(alpha = 0.92f),
                                Color(0xFF07090F).copy(alpha = 0.45f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 32.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFFFFC24B),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "CHANGES DAILY",
                        color = Color(0xFFFFC24B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = collection.title,
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = collection.tagline,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 16.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Explore",
                        color = Color(0xFF07090F),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Default.ArrowForward,
                        contentDescription = null,
                        tint = Color(0xFF07090F),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

// ── Editorial Collections (Noah's picked scroll-down variant, panel B) ──

private data class ForkMood(
    val label: String,
    val iconKey: String,
    /** "cat:<categoryId>", "genre:<tmdbGenreId>" or "all". */
    val target: String
)

private val ForkMoods = listOf(
    ForkMood("All Moods", "all", "all"),
    ForkMood("Adventurous", "space", "genre:12"),
    ForkMood("Romantic", "feel_good", "genre:10749"),
    ForkMood("Thrilling", "horror_night", "genre:53"),
    ForkMood("Calm", "road_trip", "cat:feel_good"),
    ForkMood("Funny", "stand_up", "genre:35"),
    ForkMood("Inspiring", "true_story", "cat:true_story"),
    ForkMood("Mind-Bending", "mind_bending", "cat:mind_bending"),
    ForkMood("Time Loop", "time_loop", "cat:time_loop"),
    ForkMood("Heist", "heist", "cat:heist"),
    ForkMood("Tearjerker", "tearjerker", "cat:tearjerker"),
    ForkMood("Feel-Good", "feel_good", "cat:feel_good")
)

@Composable
fun ForkEditorialCollections(
    onOpenCollection: (String) -> Unit,
    onMoodClick: (String) -> Unit,
    onPickedClick: (ForkPickedItem) -> Unit,
    genreSignals: List<String> = emptyList(),
    excludeTitles: Set<String> = emptySet(),
    viewModel: HomeExtrasViewModel = hiltViewModel()
) {
    val collections = remember { forkCollectionRotation() }
    LaunchedEffect(collections.map { it.id }, genreSignals) {
        viewModel.loadEditorial(collections, genreSignals, excludeTitles)
    }
    val pickedBasis by viewModel.pickedBasis.collectAsState()
    val art by viewModel.collectionArt.collectAsState()
    val picked by viewModel.picked.collectAsState()
    val featured = collections.first()
    val side = collections.drop(1)

    Column(modifier = Modifier.fillMaxWidth()) {
        // Big editorial banner (2/3) + two stacked side cards (1/3).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp)
                .height(340.dp)
        ) {
            ForkFocusableBox(
                onClick = { onOpenCollection(featured.id) },
                shape = RoundedCornerShape(18.dp),
                backgroundColor = Color(0xFF10141F),
                focusedScale = 1.015f,
                modifier = Modifier
                    .weight(2f)
                    .fillMaxSize()
            ) {
                art[featured.id]?.backdropUrl?.let { url ->
                    AsyncImage(
                        model = url,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFF07090F).copy(alpha = 0.88f),
                                    Color(0xFF07090F).copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = 36.dp)
                        .fillMaxWidth(0.62f)
                ) {
                    Text(
                        text = "EDITORIAL COLLECTION" +
                            (art[featured.id]?.totalResults?.let {
                                "  ·  $it FILMS"
                            } ?: ""),
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = featured.title,
                        color = Color.White,
                        fontSize = 44.sp,
                        lineHeight = 48.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Serif
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = featured.tagline,
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 16.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White)
                            .padding(horizontal = 20.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Explore Collection",
                            color = Color(0xFF07090F),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.Default.ArrowForward,
                            contentDescription = null,
                            tint = Color(0xFF07090F),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Spacer(Modifier.height(22.dp))
                    // Carousel dots: featured + side collections.
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        collections.forEachIndexed { index, _ ->
                            Box(
                                Modifier
                                    .size(if (index == 0) 18.dp else 7.dp, 7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (index == 0) Color.White
                                        else Color.White.copy(alpha = 0.4f)
                                    )
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                side.forEach { collection ->
                    ForkFocusableBox(
                        onClick = { onOpenCollection(collection.id) },
                        shape = RoundedCornerShape(18.dp),
                        backgroundColor = Color(0xFF10141F),
                        focusedScale = 1.03f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        art[collection.id]?.backdropUrl?.let { url ->
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color(0xFF07090F).copy(alpha = 0.55f),
                                            Color(0xFF07090F).copy(alpha = 0.92f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(horizontal = 22.dp)
                                .fillMaxWidth(0.68f)
                        ) {
                            Text(
                                text = collection.title,
                                color = Color.White,
                                fontSize = 24.sp,
                                lineHeight = 28.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily =
                                    androidx.compose.ui.text.font.FontFamily.Serif,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = collection.tagline,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            art[collection.id]?.totalResults?.let { count ->
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "$count titles",
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 13.sp
                                )
                            }
                        }
                        Icon(
                            Icons.Default.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                                .size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // Mood pill rail (single row, edge fades).
        ForkPillRail(spacing = 10.dp, verticalPadding = 6.dp) {
            items(ForkMoods, key = { it.label }) { mood ->
                ForkFocusableBox(
                    onClick = { onMoodClick(mood.target) },
                    shape = RoundedCornerShape(999.dp),
                    backgroundColor = Color.White.copy(alpha = 0.08f),
                    focusedScale = 1.06f
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = 18.dp, vertical = 11.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (mood.iconKey == "all") {
                                Icons.Default.AutoAwesome
                            } else {
                                forkCategoryIcon(mood.iconKey)
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = mood.label,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (picked.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Picked For You",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 48.dp)
            )
            pickedBasis?.let { basis ->
                Text(
                    text = basis,
                    color = Color(0xFF98A2B8),
                    fontSize = 13.sp,
                    modifier = Modifier.padding(
                        start = 48.dp, top = 2.dp, bottom = 12.dp
                    )
                )
            }
            ForkPillRail(spacing = 16.dp, verticalPadding = 6.dp) {
                items(picked, key = { it.tmdbId }) { item ->
                    Column(modifier = Modifier.width(264.dp)) {
                        ForkFocusableBox(
                            onClick = { onPickedClick(item) },
                            shape = RoundedCornerShape(14.dp),
                            backgroundColor = Color(0xFF10141F),
                            focusedScale = 1.04f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(148.dp)
                        ) {
                            (item.backdropUrl ?: item.posterUrl)?.let { url ->
                                AsyncImage(
                                    model = url,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            item.rating?.let { rating ->
                                Text(
                                    text = "★ %.1f".format(rating),
                                    color = Color(0xFF07090F),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFFFC24B))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = item.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        item.year?.let { year ->
                            Text(
                                text = year,
                                color = Color(0xFF98A2B8),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
