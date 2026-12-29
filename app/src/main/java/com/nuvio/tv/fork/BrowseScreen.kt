package com.nuvio.tv.fork

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Fork beta.18: Movies / Series top-nav destinations from Noah's reference.
 * TMDB Discover (no provider filter) with icon genre chips, sort chips and a
 * poster grid with rating badges. Posters open Detail via tmdb: id, same as
 * the service pages.
 */
data class BrowseUiState(
    val mediaType: ForkMediaType = ForkMediaType.MOVIE,
    val genreId: Int? = null,
    val categoryId: String? = null,
    val collectionId: String? = null,
    val decadeStart: Int? = null,
    val sort: ForkSort = ForkSort.POPULAR,
    val items: List<ForkCatalogItem> = emptyList(),
    val page: Int = 0,
    val hasMore: Boolean = false,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null
) {
    val genres: List<ForkGenre>
        get() = if (mediaType == ForkMediaType.MOVIE) ForkMovieGenres else ForkTvGenres

    val categories: List<ForkCategory>
        get() = forkCategoriesFor(mediaType)

    val category: ForkCategory?
        get() = forkCategoryById(categoryId)

    fun genreName(id: Int?): String? = genres.firstOrNull { it.id == id }?.name
}

@HiltViewModel
class BrowseViewModel @Inject constructor(
    private val tmdbApi: TmdbApi
) : ViewModel() {
    private val _uiState = MutableStateFlow(BrowseUiState())
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    private var typeSet = false

    fun ensureType(mediaType: ForkMediaType) {
        // Beta.27: re-entering the tab with an empty/error state refetches
        // instead of staying stuck on the saved empty state forever.
        if (typeSet && _uiState.value.mediaType == mediaType) {
            val current = _uiState.value
            if (current.items.isEmpty() && !current.isLoading) {
                _uiState.update { it.copy(isLoading = true, error = null) }
                fetchPage(page = 1, append = false)
            }
            return
        }
        typeSet = true
        _uiState.update {
            it.copy(
                mediaType = mediaType, genreId = null, categoryId = null,
                collectionId = null, decadeStart = null,
                isLoading = true, error = null
            )
        }
        fetchPage(page = 1, append = false)
    }

    // Beta.23: home mood tile / featured collection opens Movies preset
    // to that theme/collection.
    fun applyPreset(categoryId: String?, collectionId: String?) {
        val collection = forkCollectionById(collectionId)
        typeSet = true
        _uiState.update {
            it.copy(
                mediaType = ForkMediaType.MOVIE,
                genreId = collection?.genreId
                    ?: categoryId?.removePrefix("genre_")?.toIntOrNull()
                        ?.takeIf { categoryId.startsWith("genre_") },
                categoryId = collection?.categoryId
                    ?: categoryId?.takeUnless {
                        it.startsWith("genre_") || it.startsWith("decade_")
                    },
                collectionId = collectionId,
                decadeStart = categoryId?.removePrefix("decade_")?.toIntOrNull()
                    ?.takeIf { categoryId.startsWith("decade_") },
                sort = collection?.sort ?: ForkSort.POPULAR,
                isLoading = true, error = null
            )
        }
        fetchPage(page = 1, append = false)
    }

    fun setGenre(genreId: Int?) {
        if (_uiState.value.genreId == genreId) return
        _uiState.update { it.copy(genreId = genreId, isLoading = true, error = null) }
        fetchPage(page = 1, append = false)
    }

    fun setCategory(categoryId: String?) {
        if (_uiState.value.categoryId == categoryId) return
        _uiState.update { it.copy(categoryId = categoryId, isLoading = true, error = null) }
        fetchPage(page = 1, append = false)
    }

    fun setSort(sort: ForkSort) {
        if (_uiState.value.sort == sort) return
        _uiState.update { it.copy(sort = sort, isLoading = true, error = null) }
        fetchPage(page = 1, append = false)
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.hasMore || state.isLoading || state.isLoadingMore) return
        fetchPage(page = state.page + 1, append = true)
    }

    fun retry() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        fetchPage(page = 1, append = false)
    }

    // Beta.24: index into the relax chain that last returned results,
    // reused for pagination so page 2 matches page 1's query.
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
                        "TMDB API key not configured in this build"
                    )
                }
                val category = state.category
                val collection = forkCollectionById(state.collectionId)
                val baseVoteFloor = when {
                    collection != null -> maxOf(collection.voteFloor, category?.voteFloor ?: 0)
                    state.sort == ForkSort.TOP_RATED ->
                        maxOf(200, category?.voteFloor ?: 0)
                    category != null -> category.voteFloor
                    else -> null
                }
                val today = forkToday()
                val todayStr = today.toString()
                val dateGte = state.decadeStart?.let { "$it-01-01" }
                val dateLte = minOf(
                    state.decadeStart?.let { "${it + 9}-12-31" } ?: todayStr,
                    todayStr
                )
                val keywords = category?.keywordsFor(state.mediaType)
                val genreAnd = listOfNotNull(
                    state.genreId?.toString(),
                    collection?.genreId?.toString(),
                    category?.genresFor(state.mediaType)
                ).distinct().joinToString(",").ifBlank { null }
                // Relax chain (beta.24): a category/collection must never
                // show empty when TMDB has matching titles. Progressively
                // drop the vote floor, the rating/runtime caps, the genre
                // AND, then the keywords, ending at plain popular.
                data class Attempt(
                    val voteFloor: Int?, val keywords: String?,
                    val genres: String?, val minRating: Double?,
                    val maxRuntime: Int?
                )
                val attempts = listOf(
                    Attempt(baseVoteFloor, keywords, genreAnd,
                        collection?.minRating, collection?.maxRuntimeMinutes),
                    Attempt(baseVoteFloor?.div(4)?.takeIf { it > 0 },
                        keywords, genreAnd, null, null),
                    Attempt(null, keywords, genreAnd, null, null),
                    Attempt(null, keywords, null, null, null),
                    Attempt(null, null, genreAnd, null, null),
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
                            releaseDateGte = dateGte,
                            releaseDateLte = dateLte,
                            voteAverageGte = a.minRating,
                            withKeywords = a.keywords,
                            withRuntimeLte = a.maxRuntime
                        )
                    } else {
                        tmdbApi.discoverTv(
                            apiKey = BuildConfig.TMDB_API_KEY,
                            language = "en-US",
                            page = page,
                            sortBy = state.sort.tvSortBy,
                            voteCountGte = a.voteFloor,
                            withGenres = a.genres,
                            firstAirDateGte = dateGte,
                            firstAirDateLte = dateLte,
                            withKeywords = a.keywords,
                            withType = category?.tvType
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
                    if (current.genreId != state.genreId ||
                        current.categoryId != state.categoryId ||
                        current.collectionId != state.collectionId ||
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
                            page = page,
                            hasMore = page < (body?.totalPages ?: page),
                            isLoading = false,
                            isLoadingMore = false,
                            error = null
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = e.message ?: "Couldn't load catalogue"
                    )
                }
            }
        }
    }
}

private val ForkBg = Color(0xFF07090F)
private val ForkSurface = Color(0xFF10141F)
private val ForkRaised = Color(0xFF171D2B)
private val ForkText = Color(0xFFF4F6FB)
private val ForkDim = Color(0xFF98A2B8)
private val ForkAccent = Color(0xFFE50914)

@Composable
fun BrowseScreen(
    mediaType: ForkMediaType,
    onNavigateToDetail: (String, String, String) -> Unit,
    presetCategoryId: String? = null,
    presetCollectionId: String? = null,
    onBack: (() -> Unit)? = null,
    viewModel: BrowseViewModel = hiltViewModel()
) {
    LaunchedEffect(mediaType, presetCategoryId, presetCollectionId) {
        if (presetCategoryId != null || presetCollectionId != null) {
            viewModel.applyPreset(presetCategoryId, presetCollectionId)
        } else {
            viewModel.ensureType(mediaType)
        }
    }
    if (onBack != null) {
        androidx.activity.compose.BackHandler { onBack() }
    }
    val state by viewModel.uiState.collectAsState()
    val isMovie = state.mediaType == ForkMediaType.MOVIE
    val gridState = rememberLazyGridState()

    LaunchedEffect(gridState, state.items.size) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= info.totalItemsCount - 12
        }.collect { nearEnd ->
            if (nearEnd) viewModel.loadMore()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ForkBg)
            .padding(top = 84.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isMovie) Icons.Default.Movie else Icons.Default.Tv,
                contentDescription = null,
                tint = ForkAccent,
                modifier = Modifier.size(30.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = forkCollectionById(state.collectionId)?.title
                    ?: state.decadeStart?.let { "${it}s Films" }
                    ?: state.category?.label?.takeIf { presetCategoryId != null }
                    ?: (if (isMovie) "Movies" else "Series"),
                color = ForkText,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(Modifier.height(16.dp))

        // Genre chips with icons.
        ForkPillRail(fadeColor = ForkBg) {
            item(key = "all") {
                BrowseChip(
                    label = "All",
                    icon = if (isMovie) Icons.Default.Movie else Icons.Default.Tv,
                    selected = state.genreId == null,
                    onClick = { viewModel.setGenre(null) }
                )
            }
            items(state.genres, key = { it.id }) { genre ->
                BrowseChip(
                    label = genre.name,
                    icon = forkGenreIcon(genre.name),
                    selected = state.genreId == genre.id,
                    onClick = { viewModel.setGenre(genre.id) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        // Curated theme categories (beta.21): Mind-Bending, Time Travel, …
        ForkPillRail(fadeColor = ForkBg) {
            item(key = "all-themes") {
                BrowseChip(
                    label = "All themes",
                    icon = Icons.Default.AutoAwesome,
                    selected = state.categoryId == null,
                    onClick = { viewModel.setCategory(null) }
                )
            }
            items(state.categories, key = { it.id }) { category ->
                BrowseChip(
                    label = category.label,
                    icon = forkCategoryIcon(category.iconKey),
                    selected = state.categoryId == category.id,
                    onClick = { viewModel.setCategory(category.id) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        ForkPillRail(fadeColor = ForkBg) {
            items(ForkSort.entries, key = { it.name }) { sort ->
                BrowseChip(
                    label = sort.label,
                    icon = forkSortIcon(sort),
                    selected = state.sort == sort,
                    onClick = { viewModel.setSort(sort) }
                )
            }
        }
        Spacer(Modifier.height(18.dp))

        when {
            state.isLoading && state.items.isEmpty() -> {
                ForkPosterSkeletonGrid()
            }
            state.error != null && state.items.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 48.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = state.error ?: "Couldn't load catalogue",
                        color = ForkText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(16.dp))
                    BrowseChip(
                        label = "Retry",
                        icon = Icons.Default.Refresh,
                        selected = true,
                        onClick = { viewModel.retry() }
                    )
                }
            }
            state.items.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Nothing here yet",
                        color = ForkDim,
                        fontSize = 17.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    BrowseChip(
                        label = "Retry",
                        icon = Icons.Default.Refresh,
                        selected = true,
                        onClick = { viewModel.retry() }
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    state = gridState,
                    contentPadding = PaddingValues(
                        start = 48.dp, end = 48.dp, bottom = 48.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.items, key = { it.tmdbId }) { item ->
                        BrowsePosterCard(
                            item = item,
                            genreName = state.genreName(item.genreIds.firstOrNull()),
                            onClick = {
                                onNavigateToDetail(
                                    "tmdb:${item.tmdbId}",
                                    if (isMovie) "movie" else "series",
                                    ""
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseChip(
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val contentColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) Color.Black else ForkText,
        animationSpec = androidx.compose.animation.core.tween(150),
        label = "browseChipContent"
    )
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        backgroundColor = if (selected) Color.White else ForkRaised,
        unfocusedBorderColor = Color(0xFF232B3D),
        focusedScale = 1.07f
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = label,
                color = contentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BrowsePosterCard(
    item: ForkCatalogItem,
    genreName: String?,
    onClick: () -> Unit
) {
    Column {
        ForkFocusableBox(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            backgroundColor = ForkRaised,
            unfocusedBorderColor = Color(0xFF232B3D),
            focusedScale = 1.06f,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
        ) {
            if (item.posterUrl != null) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(ForkRaised, ForkSurface)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = ForkDim,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            item.rating?.let { rating ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(
                            Color.Black.copy(alpha = 0.72f),
                            RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFF5C518),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = String.format("%.1f", rating),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            color = ForkText,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        val meta = listOfNotNull(item.year, genreName).joinToString(" · ")
        if (meta.isNotEmpty()) {
            Text(
                text = meta,
                color = ForkDim,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


/** Genre -> icon mapping (Noah: icons everywhere, no text-only chips). */
fun forkGenreIcon(genreName: String): ImageVector {
    val name = genreName.lowercase()
    return when {
        "action" in name -> Icons.Default.Bolt
        "adventure" in name -> Icons.Default.Explore
        "animation" in name -> Icons.Default.Animation
        "comedy" in name -> Icons.Default.SentimentVerySatisfied
        "crime" in name -> Icons.Default.LocalPolice
        "documentary" in name -> Icons.Default.Videocam
        "drama" in name -> Icons.Default.TheaterComedy
        "family" in name || "kids" in name -> Icons.Default.FamilyRestroom
        "fantasy" in name -> Icons.Default.AutoAwesome
        "history" in name -> Icons.Default.History
        "horror" in name -> Icons.Default.Nightlight
        "music" in name -> Icons.Default.MusicNote
        "mystery" in name -> Icons.Default.Search
        "romance" in name -> Icons.Default.Favorite
        "sci-fi" in name -> Icons.Default.RocketLaunch
        "thriller" in name -> Icons.Default.Visibility
        "war" in name -> Icons.Default.Shield
        "western" in name -> Icons.Default.Landscape
        "reality" in name -> Icons.Default.LiveTv
        "soap" in name -> Icons.Default.FavoriteBorder
        "talk" in name -> Icons.Default.Chat
        "news" in name || "politics" in name -> Icons.Default.Newspaper
        else -> Icons.Default.Movie
    }
}

/** Sort -> icon mapping (no text-only sort chips). */
fun forkSortIcon(sort: ForkSort): ImageVector = when (sort) {
    ForkSort.POPULAR -> Icons.Default.TrendingUp
    ForkSort.TOP_RATED -> Icons.Default.Star
    ForkSort.NEWEST -> Icons.Default.Schedule
    ForkSort.MOST_VOTED -> Icons.Default.HowToVote
}

/** Theme category -> icon mapping (beta.21, icons on every chip). */
fun forkCategoryIcon(iconKey: String): ImageVector = when (iconKey) {
    "mind_bending" -> Icons.Default.Psychology
    "time_travel" -> Icons.Default.HourglassEmpty
    "time_loop" -> Icons.Default.Loop
    "twist_ending" -> Icons.Default.Shuffle
    "heist" -> Icons.Default.LockOpen
    "revenge" -> Icons.Default.Whatshot
    "hitman" -> Icons.Default.MyLocation
    "spy" -> Icons.Default.VisibilityOff
    "gangster" -> Icons.Default.Groups
    "superhero" -> Icons.Default.Security
    "space" -> Icons.Default.RocketLaunch
    "cyberpunk" -> Icons.Default.Memory
    "dystopia" -> Icons.Default.Domain
    "post_apocalyptic" -> Icons.Default.Terrain
    "survival" -> Icons.Default.Forest
    "found_footage" -> Icons.Default.Videocam
    "horror_night" -> Icons.Default.Nightlight
    "courtroom" -> Icons.Default.Gavel
    "medical" -> Icons.Default.MedicalServices
    "prison" -> Icons.Default.Lock
    "true_story" -> Icons.Default.MenuBook
    "coming_of_age" -> Icons.Default.School
    "feel_good" -> Icons.Default.SentimentVerySatisfied
    "tearjerker" -> Icons.Default.WaterDrop
    "road_trip" -> Icons.Default.DirectionsCar
    "musical" -> Icons.Default.MusicNote
    "stand_up" -> Icons.Default.Mic
    "christmas" -> Icons.Default.AcUnit
    "limited_series" -> Icons.Default.PlaylistPlay
    "anthology" -> Icons.Default.AutoStories
    "sitcom" -> Icons.Default.SentimentSatisfiedAlt
    "procedural" -> Icons.Default.LocalPolice
    "reality_competition" -> Icons.Default.EmojiEvents
    "talk_show" -> Icons.Default.Chat
    "docuseries" -> Icons.Default.Videocam
    else -> Icons.Default.AutoAwesome
}
