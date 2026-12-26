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
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Beta.24: varied grouping sections interspersed through the home scroll
 * (Noah: "loads of different UI elements to group films together", not
 * just lists). All real TMDB data, released-only, lazy-loaded when the
 * section first composes.
 */
@HiltViewModel
class ForkHomeSectionsViewModel @Inject constructor(
    private val tmdbApi: TmdbApi
) : ViewModel() {
    private val _rows = MutableStateFlow<Map<String, List<ForkPickedItem>>>(emptyMap())
    val rows: StateFlow<Map<String, List<ForkPickedItem>>> = _rows.asStateFlow()
    private val requested = mutableSetOf<String>()

    fun load(key: String) {
        if (!requested.add(key)) return
        if (BuildConfig.TMDB_API_KEY.isBlank()) return
        viewModelScope.launch {
            runCatching {
                val today = forkToday()
                val service = forkSpotlightService()
                val response = when (key) {
                    "top10" -> tmdbApi.discoverMovies(
                        apiKey = BuildConfig.TMDB_API_KEY, language = "en-US",
                        page = 1, sortBy = "popularity.desc",
                        releaseDateGte = today.minusDays(45).toString(),
                        releaseDateLte = today.toString(), voteCountGte = 50
                    )
                    "under2h" -> tmdbApi.discoverMovies(
                        apiKey = BuildConfig.TMDB_API_KEY, language = "en-US",
                        page = 1, sortBy = "vote_average.desc",
                        releaseDateLte = today.toString(),
                        voteCountGte = 500, voteAverageGte = 7.5,
                        withRuntimeLte = 120
                    )
                    "gems" -> tmdbApi.discoverMovies(
                        apiKey = BuildConfig.TMDB_API_KEY, language = "en-US",
                        page = 1, sortBy = "vote_average.desc",
                        releaseDateLte = today.toString(),
                        voteCountGte = 150, voteAverageGte = 7.8
                    )
                    "spotlight" -> tmdbApi.discoverMovies(
                        apiKey = BuildConfig.TMDB_API_KEY, language = "en-US",
                        page = 1, sortBy = "popularity.desc",
                        releaseDateLte = today.toString(),
                        watchRegion = service.watchRegion,
                        withWatchProviders = service.tmdbProviderId,
                        withWatchMonetizationTypes = "flatrate|free|ads"
                    )
                    else -> return@runCatching
                }
                var results = response.body()?.results.orEmpty()
                if (results.size < 5 && key == "top10") {
                    results = tmdbApi.discoverMovies(
                        apiKey = BuildConfig.TMDB_API_KEY, language = "en-US",
                        page = 1, sortBy = "popularity.desc",
                        releaseDateLte = today.toString()
                    ).body()?.results.orEmpty()
                }
                _rows.value = _rows.value + (key to results
                    .filter { forkIsReleasedOrUnknown(it.releaseDate, today) }
                    .take(if (key == "top10") 10 else 18)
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
                    })
            }
        }
    }
}

/** Rotating service of the day for the spotlight banner. */
fun forkSpotlightService(): StreamingService {
    val day = LocalDate.now().toEpochDay()
    return ForkStreamingServices[(day % ForkStreamingServices.size).toInt()]
}

@Composable
private fun SectionTitle(title: String, subtitle: String? = null) {
    Text(
        text = title, color = Color.White, fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 48.dp)
    )
    if (subtitle != null) {
        Text(
            text = subtitle, color = Color(0xFF98A2B8), fontSize = 13.sp,
            modifier = Modifier.padding(start = 48.dp, top = 2.dp)
        )
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun PosterCard(
    item: ForkPickedItem,
    width: Int = 150,
    onClick: () -> Unit
) {
    Column(modifier = Modifier.width(width.dp)) {
        ForkFocusableBox(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            backgroundColor = Color(0xFF10141F),
            focusedScale = 1.05f,
            modifier = Modifier.fillMaxWidth().height((width * 3 / 2).dp)
        ) {
            item.posterUrl?.let { url ->
                AsyncImage(
                    model = url, contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            item.rating?.let { rating ->
                Text(
                    text = "★ %.1f".format(rating),
                    color = Color(0xFF07090F), fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFFFC24B))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title, color = Color.White, fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        item.year?.let {
            Text(text = it, color = Color(0xFF98A2B8), fontSize = 12.sp)
        }
    }
}

@Composable
fun ForkTop10Row(
    onItemClick: (ForkPickedItem) -> Unit,
    viewModel: ForkHomeSectionsViewModel = hiltViewModel()
) {
    LaunchedEffect(Unit) { viewModel.load("top10") }
    val items = viewModel.rows.collectAsState().value["top10"].orEmpty()
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Top 10 Today", "Most popular new releases right now")
        ForkPillRail(spacing = 18.dp, verticalPadding = 6.dp) {
            items(items, key = { it.tmdbId }) { item ->
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${items.indexOf(item) + 1}",
                        color = Color.Transparent,
                        fontSize = 92.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = androidx.compose.ui.text.TextStyle(
                            drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 3f
                            ),
                            color = Color(0xFFE50914)
                        ),
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    PosterCard(item, width = 132) { onItemClick(item) }
                }
            }
        }
    }
}

@Composable
fun ForkPosterGroupingRow(
    rowKey: String,
    title: String,
    subtitle: String,
    onItemClick: (ForkPickedItem) -> Unit,
    viewModel: ForkHomeSectionsViewModel = hiltViewModel()
) {
    LaunchedEffect(rowKey) { viewModel.load(rowKey) }
    val items = viewModel.rows.collectAsState().value[rowKey].orEmpty()
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(title, subtitle)
        ForkPillRail(spacing = 16.dp, verticalPadding = 6.dp) {
            items(items, key = { it.tmdbId }) { item ->
                PosterCard(item) { onItemClick(item) }
            }
        }
    }
}

private val ForkDecades = listOf(
    2020 to "2020s", 2010 to "2010s", 2000 to "2000s",
    1990 to "90s", 1980 to "80s", 1970 to "70s"
)
private val ForkDecadeTints = listOf(
    Color(0xFF123332), Color(0xFF1B2A4A), Color(0xFF2A1B4A),
    Color(0xFF3A2A12), Color(0xFF3A1626), Color(0xFF16283A)
)

@Composable
fun ForkDecadeRail(onDecadeClick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Browse by Decade")
        ForkPillRail(spacing = 14.dp, verticalPadding = 6.dp) {
            items(ForkDecades, key = { it.first }) { (decade, label) ->
                ForkFocusableBox(
                    onClick = { onDecadeClick(decade) },
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = ForkDecadeTints[
                        (decade / 10) % ForkDecadeTints.size
                    ],
                    focusedScale = 1.05f,
                    modifier = Modifier.width(190.dp).height(104.dp)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        Icon(
                            Icons.Default.Schedule, contentDescription = null,
                            tint = Color.White, modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = label, color = Color.White,
                            fontSize = 22.sp, fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ForkGenreTiles(onGenreClick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SectionTitle("Genres")
        ForkPillRail(spacing = 14.dp, verticalPadding = 6.dp) {
            items(ForkMovieGenres, key = { it.id }) { genre ->
                ForkFocusableBox(
                    onClick = { onGenreClick(genre.id) },
                    shape = RoundedCornerShape(16.dp),
                    backgroundColor = Color(0xFF141A28),
                    focusedScale = 1.05f,
                    modifier = Modifier.width(176.dp).height(92.dp)
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Icon(
                            forkGenreIcon(genre.name), contentDescription = null,
                            tint = Color(0xFFE50914),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = genre.name, color = Color.White,
                            fontSize = 16.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ForkServiceSpotlight(
    onServiceClick: (String) -> Unit,
    onItemClick: (ForkPickedItem) -> Unit,
    viewModel: ForkHomeSectionsViewModel = hiltViewModel()
) {
    val service = remember { forkSpotlightService() }
    LaunchedEffect(Unit) { viewModel.load("spotlight") }
    val items = viewModel.rows.collectAsState().value["spotlight"].orEmpty()
    Column(Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp)
                .height(150.dp).clip(RoundedCornerShape(18.dp))
                .background(service.brandColor.copy(alpha = 0.22f))
        ) {
            items.firstOrNull()?.backdropUrl?.let { url ->
                AsyncImage(
                    model = url, contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF07090F).copy(alpha = 0.92f),
                            Color(0xFF07090F).copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                )
            )
            Row(
                modifier = Modifier.align(Alignment.CenterStart)
                    .padding(horizontal = 32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.width(168.dp).height(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(service.pillBackground),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = painterResource(service.logoRes),
                        contentDescription = service.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(12.dp)
                    )
                }
                Spacer(Modifier.width(24.dp))
                Column {
                    Text(
                        text = "SERVICE SPOTLIGHT",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp, fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Best on ${service.displayName}",
                        color = Color.White, fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(10.dp))
                    ForkFocusableBox(
                        onClick = { onServiceClick(service.key) },
                        shape = RoundedCornerShape(999.dp),
                        backgroundColor = Color.White,
                        focusedScale = 1.06f
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = 18.dp, vertical = 9.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Browse ${service.displayName}",
                                color = Color(0xFF07090F), fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Default.ArrowForward,
                                contentDescription = null,
                                tint = Color(0xFF07090F),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
        if (items.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            ForkPillRail(spacing = 16.dp, verticalPadding = 6.dp) {
                items(items, key = { it.tmdbId }) { item ->
                    PosterCard(item) { onItemClick(item) }
                }
            }
        }
    }
}

/** Live now + starting soon mini strip; only renders with real data. */
@Composable
fun ForkLiveStrip(
    onWatchLive: (ForkLiveItem) -> Unit,
    viewModel: LiveTvViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val live = state.liveNow.take(8)
    val soon = state.startingSoon.take(8)
    if (live.isEmpty() && soon.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.LiveTv, contentDescription = null,
                tint = Color(0xFFE50914), modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (live.isNotEmpty()) "Live Sport" else "Coming Up Live",
                color = Color.White, fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(12.dp))
        ForkPillRail(spacing = 16.dp, verticalPadding = 6.dp) {
            items(live + soon, key = { it.id + it.title }) { item ->
                Column(modifier = Modifier.width(280.dp)) {
                    ForkFocusableBox(
                        onClick = { onWatchLive(item) },
                        shape = RoundedCornerShape(14.dp),
                        backgroundColor = Color(0xFF10141F),
                        focusedScale = 1.04f,
                        modifier = Modifier.fillMaxWidth().height(150.dp)
                    ) {
                        (item.backgroundUrl ?: item.posterUrl)?.let { url ->
                            AsyncImage(
                                model = url, contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (item.isLive) {
                            Row(
                                modifier = Modifier.align(Alignment.TopStart)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFE50914))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(7.dp).clip(CircleShape)
                                        .background(Color.White)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "LIVE", color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        item.logoUrl?.let { url ->
                            AsyncImage(
                                model = url, contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.align(Alignment.BottomEnd)
                                    .padding(10.dp).height(28.dp)
                                    .width(72.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.title, color = Color.White,
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    val meta = listOfNotNull(
                        item.league, item.category,
                        item.scoreLabel, item.periodLabel ?: item.timeLabel
                    ).joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta, color = Color(0xFF98A2B8),
                            fontSize = 12.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
