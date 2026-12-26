package com.nuvio.tv.fork

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.BuildConfig
import com.nuvio.tv.data.remote.api.TmdbApi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ForkMediaType(val label: String) {
    MOVIE("Movies"),
    SERIES("Series")
}

enum class ForkSort(val label: String, val movieSortBy: String, val tvSortBy: String) {
    POPULAR("Popular", "popularity.desc", "popularity.desc"),
    TOP_RATED("Top rated", "vote_average.desc", "vote_average.desc"),
    NEWEST("Newest", "primary_release_date.desc", "first_air_date.desc"),
    MOST_VOTED("Most voted", "vote_count.desc", "vote_count.desc")
}

data class ForkGenre(val id: Int, val name: String)

val ForkMovieGenres = listOf(
    ForkGenre(28, "Action"), ForkGenre(12, "Adventure"), ForkGenre(16, "Animation"),
    ForkGenre(35, "Comedy"), ForkGenre(80, "Crime"), ForkGenre(99, "Documentary"),
    ForkGenre(18, "Drama"), ForkGenre(10751, "Family"), ForkGenre(14, "Fantasy"),
    ForkGenre(36, "History"), ForkGenre(27, "Horror"), ForkGenre(10402, "Music"),
    ForkGenre(9648, "Mystery"), ForkGenre(10749, "Romance"), ForkGenre(878, "Sci-Fi"),
    ForkGenre(53, "Thriller"), ForkGenre(10752, "War"), ForkGenre(37, "Western")
)

val ForkTvGenres = listOf(
    ForkGenre(10759, "Action & Adventure"), ForkGenre(16, "Animation"),
    ForkGenre(35, "Comedy"), ForkGenre(80, "Crime"), ForkGenre(99, "Documentary"),
    ForkGenre(18, "Drama"), ForkGenre(10751, "Family"), ForkGenre(10762, "Kids"),
    ForkGenre(9648, "Mystery"), ForkGenre(10764, "Reality"),
    ForkGenre(10765, "Sci-Fi & Fantasy"), ForkGenre(10766, "Soap"),
    ForkGenre(10767, "Talk"), ForkGenre(10768, "War & Politics"), ForkGenre(37, "Western")
)

/**
 * Fork beta.19: released titles only. Noah reported the Newest sort
 * surfacing upcoming, unreleased films/series. Every fork TMDB Discover
 * query caps release/first-air date at today (device local date), and
 * results are re-filtered client-side as a belt-and-braces guard.
 */
internal fun forkToday(): java.time.LocalDate = java.time.LocalDate.now()

/** True when [date] (yyyy-MM-dd) is today or earlier; null/blank/unparseable kept. */
internal fun forkIsReleasedOrUnknown(
    date: String?,
    today: java.time.LocalDate
): Boolean {
    val trimmed = date?.trim().orEmpty()
    if (trimmed.isEmpty()) return true
    val parsed = runCatching {
        java.time.LocalDate.parse(trimmed.take(10))
    }.getOrNull() ?: return true
    return !parsed.isAfter(today)
}

data class ForkCatalogItem(
    val tmdbId: Int,
    val title: String,
    val posterUrl: String?,
    val year: String?,
    val rating: Double?,
    val genreIds: List<Int>
)

data class ServicePageUiState(
    val service: StreamingService,
    val mediaType: ForkMediaType = ForkMediaType.MOVIE,
    val genreId: Int? = null,
    val categoryId: String? = null,
    val minRating: Double? = null,
    val decadeStart: Int? = null,
    val sort: ForkSort = ForkSort.POPULAR,
    val items: List<ForkCatalogItem> = emptyList(),
    val totalResults: Int? = null,
    val page: Int = 0,
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null
) {
    val genres: List<ForkGenre>
        get() = if (mediaType == ForkMediaType.MOVIE) ForkMovieGenres else ForkTvGenres

    fun genreName(id: Int?): String? = genres.firstOrNull { it.id == id }?.name

    val categories: List<ForkCategory>
        get() = forkCategoriesFor(mediaType)

    val category: ForkCategory?
        get() = forkCategoryById(categoryId)
}

/**
 * Fork addition (Home A): per-service catalogue backed by TMDB Discover
 * with the watch-provider filter, plus genre / rating / decade / sort
 * filters from the top filter bar. Ratings shown are TMDB vote averages.
 */
@HiltViewModel
class ServicePageViewModel @Inject constructor(
    private val tmdbApi: TmdbApi,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val service = streamingServiceByKey(savedStateHandle.get<String>("serviceKey"))
    private val _uiState = MutableStateFlow(ServicePageUiState(service = service))
    val uiState: StateFlow<ServicePageUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        loadFirstPage()
    }

    fun setMediaType(mediaType: ForkMediaType) {
        if (_uiState.value.mediaType == mediaType) return
        _uiState.update { state ->
            val validGenres = if (mediaType == ForkMediaType.MOVIE) ForkMovieGenres else ForkTvGenres
            state.copy(
                mediaType = mediaType,
                genreId = state.genreId?.takeIf { id -> validGenres.any { it.id == id } },
                categoryId = state.categoryId?.takeIf { id ->
                    forkCategoriesFor(mediaType).any { it.id == id }
                }
            )
        }
        loadFirstPage()
    }

    fun setGenre(genreId: Int?) {
        if (_uiState.value.genreId == genreId) return
        _uiState.update { it.copy(genreId = genreId) }
        loadFirstPage()
    }

    fun setCategory(categoryId: String?) {
        if (_uiState.value.categoryId == categoryId) return
        _uiState.update { it.copy(categoryId = categoryId) }
        loadFirstPage()
    }

    fun setMinRating(minRating: Double?) {
        if (_uiState.value.minRating == minRating) return
        _uiState.update { it.copy(minRating = minRating) }
        loadFirstPage()
    }

    fun setDecade(decadeStart: Int?) {
        if (_uiState.value.decadeStart == decadeStart) return
        _uiState.update { it.copy(decadeStart = decadeStart) }
        loadFirstPage()
    }

    fun setSort(sort: ForkSort) {
        if (_uiState.value.sort == sort) return
        _uiState.update { it.copy(sort = sort) }
        loadFirstPage()
    }

    fun retry() = loadFirstPage()

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        fetchPage(page = state.page + 1, append = true)
    }

    private fun loadFirstPage() {
        _uiState.update {
            it.copy(isLoading = true, isLoadingMore = false, error = null, page = 0, hasMore = false)
        }
        fetchPage(page = 1, append = false)
    }

    private var relaxLevel = 0

    private fun fetchPage(page: Int, append: Boolean) {
        loadJob?.cancel()
        if (append) {
            _uiState.update { it.copy(isLoadingMore = true) }
        } else {
            relaxLevel = 0
        }
        val state = _uiState.value
        loadJob = viewModelScope.launch {
            try {
                if (BuildConfig.TMDB_API_KEY.isBlank()) {
                    throw IllegalStateException(
                        "TMDB API key not configured in this build " +
                            "(add the TMDB_API_KEY repo secret and rebuild)"
                    )
                }
                val decade = state.decadeStart
                val dateGte = decade?.let { "$it-01-01" }
                val today = forkToday()
                val todayStr = today.toString()
                val dateLte = minOf(decade?.let { "${it + 9}-12-31" } ?: todayStr, todayStr)
                val category = state.category
                val baseVoteFloor = when {
                    state.sort == ForkSort.TOP_RATED ->
                        maxOf(200, category?.voteFloor ?: 0)
                    category != null -> minOf(category.voteFloor, 50)
                    state.minRating != null -> 100
                    else -> null
                }
                val keywords = category?.keywordsFor(state.mediaType)
                val genreAnd = listOfNotNull(
                    state.genreId?.toString(),
                    category?.genresFor(state.mediaType)
                ).distinct().joinToString(",").ifBlank { null }
                // Beta.24 relax chain: never show an empty theme when the
                // provider catalogue has matching titles.
                data class Attempt(
                    val voteFloor: Int?, val keywords: String?,
                    val genres: String?, val minRating: Double?,
                    val monetization: String?
                )
                val attempts = listOf(
                    Attempt(baseVoteFloor, keywords, genreAnd,
                        state.minRating, "flatrate|free|ads"),
                    Attempt(null, keywords, genreAnd, null, "flatrate|free|ads"),
                    Attempt(null, keywords, null, null, "flatrate|free|ads"),
                    Attempt(null, null, genreAnd, null, "flatrate|free|ads"),
                    Attempt(null, null, null, null, null)
                ).distinct()
                var body: com.nuvio.tv.data.remote.api.TmdbDiscoverResponse? = null
                var newItems: List<ForkCatalogItem> = emptyList()
                val startLevel = if (append) relaxLevel else 0
                for (level in startLevel until attempts.size) {
                    val a = attempts[level]
                    val response = if (state.mediaType == ForkMediaType.MOVIE) {
                        tmdbApi.discoverMovies(
                            apiKey = BuildConfig.TMDB_API_KEY,
                            language = "en-US",
                            page = page,
                            sortBy = state.sort.movieSortBy,
                            voteCountGte = a.voteFloor,
                            withGenres = a.genres,
                            withKeywords = a.keywords,
                            releaseDateGte = dateGte,
                            releaseDateLte = dateLte,
                            voteAverageGte = a.minRating,
                            watchRegion = service.watchRegion,
                            withWatchProviders = service.tmdbProviderId,
                            withWatchMonetizationTypes = a.monetization
                        )
                    } else {
                        tmdbApi.discoverTv(
                            apiKey = BuildConfig.TMDB_API_KEY,
                            language = "en-US",
                            page = page,
                            sortBy = state.sort.tvSortBy,
                            voteCountGte = a.voteFloor,
                            withGenres = a.genres,
                            withKeywords = a.keywords,
                            withType = category?.tvType,
                            firstAirDateGte = dateGte,
                            firstAirDateLte = dateLte,
                            voteAverageGte = a.minRating,
                            watchRegion = service.watchRegion,
                            withWatchProviders = service.tmdbProviderId,
                            withWatchMonetizationTypes = a.monetization
                        )
                    }
                    if (!response.isSuccessful) {
                        throw IllegalStateException("TMDB returned ${response.code()}")
                    }
                    body = response.body()
                    newItems = body?.results.orEmpty()
                        .filter { result ->
                            forkIsReleasedOrUnknown(
                                result.releaseDate ?: result.firstAirDate, today
                            )
                        }
                        .map { result ->
                            ForkCatalogItem(
                                tmdbId = result.id,
                                title = result.title ?: result.name ?: "Untitled",
                                posterUrl = result.posterPath?.let {
                                    "https://image.tmdb.org/t/p/w500$it"
                                },
                                year = (result.releaseDate
                                    ?: result.firstAirDate)?.take(4),
                                rating = result.voteAverage?.takeIf { it > 0 },
                                genreIds = result.genreIds.orEmpty()
                            )
                        }
                    relaxLevel = level
                    if (newItems.isNotEmpty() || append) break
                }
                _uiState.update { current ->
                    // Ignore stale responses if filters changed mid-flight.
                    if (current.mediaType != state.mediaType ||
                        current.genreId != state.genreId ||
                        current.categoryId != state.categoryId ||
                        current.minRating != state.minRating ||
                        current.decadeStart != state.decadeStart ||
                        current.sort != state.sort
                    ) {
                        current
                    } else {
                        current.copy(
                            items = if (append) {
                                (current.items + newItems).distinctBy { it.tmdbId }
                            } else {
                                newItems
                            },
                            totalResults = body?.totalResults,
                            page = page,
                            hasMore = page < (body?.totalPages ?: page),
                            isLoading = false,
                            isLoadingMore = false,
                            error = null
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = e.message ?: "Could not load this catalogue"
                    )
                }
            }
        }
    }
}
