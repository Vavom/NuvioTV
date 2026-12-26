package com.nuvio.tv.fork

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage

private enum class ForkFilter { GENRE, THEME, RATING, YEAR, SORT }

/**
 * Fork addition (Home A): full-screen page for one streaming service.
 * Branded header with logo + brand-colour glow, Movies|Series toggle,
 * top filter bar (genre / rating / decade / sort), poster grid.
 * Posters open the existing detail screen via its tmdb: id.
 */
@Composable
fun ServicePageScreen(
    onNavigateToDetail: (String, String, String) -> Unit,
    onBack: () -> Unit,
    viewModel: ServicePageViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val service = state.service
    var openFilter by remember { mutableStateOf<ForkFilter?>(null) }
    // Beta.22: Back closes an open filter option row first (back to the
    // filter bar) instead of leaving the screen; focus returns to the
    // filter chip that opened it.
    val filterFocusRequesters = remember {
        ForkFilter.entries.associateWith { FocusRequester() }
    }
    var restoreFilterFocus by remember { mutableStateOf<ForkFilter?>(null) }
    fun closeFilter() {
        restoreFilterFocus = openFilter
        openFilter = null
    }
    LaunchedEffect(openFilter, restoreFilterFocus) {
        val target = restoreFilterFocus
        if (openFilter == null && target != null) {
            kotlinx.coroutines.delay(60)
            runCatching { filterFocusRequesters[target]?.requestFocus() }
            restoreFilterFocus = null
        }
    }
    val gridState = rememberLazyGridState()
    val toggleFocusRequester = remember { FocusRequester() }

    BackHandler {
        if (openFilter != null) closeFilter() else onBack()
    }

    LaunchedEffect(Unit) {
        runCatching { toggleFocusRequester.requestFocus() }
    }

    LaunchedEffect(gridState, state.items.size, state.hasMore) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { lastVisible ->
                if (state.hasMore && lastVisible >= state.items.size - 12) {
                    viewModel.loadMore()
                }
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        service.brandColor.copy(alpha = 0.38f),
                        Color(0xFF07090F),
                        Color(0xFF07090F)
                    )
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ── Header ──────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 48.dp, end = 48.dp, top = 28.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ForkChip(label = "Back", icon = Icons.Default.ArrowBack, selected = false, onClick = onBack)
                Spacer(Modifier.width(20.dp))
                Box(
                    modifier = Modifier
                        .width(150.dp)
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(service.pillBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(service.logoRes),
                        contentDescription = service.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                Spacer(Modifier.width(18.dp))
                Column {
                    Text(
                        text = service.displayName,
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = state.totalResults?.let { "$it titles" } ?: "Loading catalogue…",
                        color = Color(0xFF98A2B8),
                        fontSize = 14.sp
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ForkMediaType.entries.forEach { mediaType ->
                        ForkChip(
                            label = mediaType.label,
                            icon = if (mediaType == ForkMediaType.MOVIE) Icons.Default.Movie else Icons.Default.Tv,
                            selected = state.mediaType == mediaType,
                            selectedColor = service.brandColor,
                            modifier = if (mediaType == ForkMediaType.MOVIE) {
                                Modifier.focusRequester(toggleFocusRequester)
                            } else {
                                Modifier
                            },
                            onClick = { viewModel.setMediaType(mediaType) }
                        )
                    }
                }
            }

            // ── Top filter bar (beta.22: single-row fading pill rail) ──
            ForkPillRail(
                modifier = Modifier.padding(top = 20.dp),
                spacing = 10.dp
            ) {
                item {
                    ForkChip(
                        icon = Icons.Default.Category,
                        trailingIcon = Icons.Default.ExpandMore,
                        label = "Genre: ${state.genreName(state.genreId) ?: "All"}",
                        selected = openFilter == ForkFilter.GENRE || state.genreId != null,
                        selectedColor = service.brandColor,
                        modifier = Modifier.focusRequester(filterFocusRequesters.getValue(ForkFilter.GENRE)),
                        onClick = {
                            openFilter = if (openFilter == ForkFilter.GENRE) null else ForkFilter.GENRE
                        }
                    )
                }
                item {
                    ForkChip(
                        icon = state.category?.let { forkCategoryIcon(it.iconKey) }
                            ?: Icons.Default.AutoAwesome,
                        trailingIcon = Icons.Default.ExpandMore,
                        label = "Theme: ${state.category?.label ?: "All"}",
                        selected = openFilter == ForkFilter.THEME || state.categoryId != null,
                        selectedColor = service.brandColor,
                        modifier = Modifier.focusRequester(filterFocusRequesters.getValue(ForkFilter.THEME)),
                        onClick = {
                            openFilter = if (openFilter == ForkFilter.THEME) null else ForkFilter.THEME
                        }
                    )
                }
                item {
                    ForkChip(
                        icon = Icons.Default.Star,
                        trailingIcon = Icons.Default.ExpandMore,
                        label = "Rating: ${state.minRating?.let { "$it+" } ?: "Any"}",
                        selected = openFilter == ForkFilter.RATING || state.minRating != null,
                        selectedColor = service.brandColor,
                        modifier = Modifier.focusRequester(filterFocusRequesters.getValue(ForkFilter.RATING)),
                        onClick = {
                            openFilter = if (openFilter == ForkFilter.RATING) null else ForkFilter.RATING
                        }
                    )
                }
                item {
                    ForkChip(
                        icon = Icons.Default.CalendarToday,
                        trailingIcon = Icons.Default.ExpandMore,
                        label = "Year: ${state.decadeStart?.let { "${it}s" } ?: "All"}",
                        selected = openFilter == ForkFilter.YEAR || state.decadeStart != null,
                        selectedColor = service.brandColor,
                        modifier = Modifier.focusRequester(filterFocusRequesters.getValue(ForkFilter.YEAR)),
                        onClick = {
                            openFilter = if (openFilter == ForkFilter.YEAR) null else ForkFilter.YEAR
                        }
                    )
                }
                item {
                    ForkChip(
                        icon = Icons.Default.Sort,
                        trailingIcon = Icons.Default.ExpandMore,
                        label = "Sort: ${state.sort.label}",
                        selected = openFilter == ForkFilter.SORT,
                        selectedColor = service.brandColor,
                        modifier = Modifier.focusRequester(filterFocusRequesters.getValue(ForkFilter.SORT)),
                        onClick = {
                            openFilter = if (openFilter == ForkFilter.SORT) null else ForkFilter.SORT
                        }
                    )
                }
            }

            // ── Filter options row ──────────────────────────────────────
            when (openFilter) {
                ForkFilter.GENRE -> FilterOptionsRow {
                    item {
                        ForkChip(
                            icon = Icons.Default.Apps,
                            label = "All genres",
                            selected = state.genreId == null,
                            selectedColor = service.brandColor,
                            onClick = { viewModel.setGenre(null); closeFilter() }
                        )
                    }
                    items(state.genres, key = { it.id }) { genre ->
                        ForkChip(
                            icon = forkGenreIcon(genre.name),
                            label = genre.name,
                            selected = state.genreId == genre.id,
                            selectedColor = service.brandColor,
                            onClick = { viewModel.setGenre(genre.id); closeFilter() }
                        )
                    }
                }
                ForkFilter.THEME -> FilterOptionsRow {
                    item {
                        ForkChip(
                            icon = Icons.Default.AutoAwesome,
                            label = "All themes",
                            selected = state.categoryId == null,
                            selectedColor = service.brandColor,
                            onClick = { viewModel.setCategory(null); closeFilter() }
                        )
                    }
                    items(state.categories, key = { it.id }) { category ->
                        ForkChip(
                            icon = forkCategoryIcon(category.iconKey),
                            label = category.label,
                            selected = state.categoryId == category.id,
                            selectedColor = service.brandColor,
                            onClick = { viewModel.setCategory(category.id); closeFilter() }
                        )
                    }
                }
                ForkFilter.RATING -> FilterOptionsRow {
                    items(listOf<Double?>(null, 6.0, 7.0, 7.5, 8.0)) { rating ->
                        ForkChip(
                            icon = Icons.Default.Star,
                            label = rating?.let { "$it+" } ?: "Any rating",
                            selected = state.minRating == rating,
                            selectedColor = service.brandColor,
                            onClick = { viewModel.setMinRating(rating); closeFilter() }
                        )
                    }
                }
                ForkFilter.YEAR -> FilterOptionsRow {
                    items(listOf<Int?>(null, 2020, 2010, 2000, 1990, 1980)) { decade ->
                        ForkChip(
                            icon = Icons.Default.CalendarToday,
                            label = decade?.let { "${it}s" } ?: "All years",
                            selected = state.decadeStart == decade,
                            selectedColor = service.brandColor,
                            onClick = { viewModel.setDecade(decade); closeFilter() }
                        )
                    }
                }
                ForkFilter.SORT -> FilterOptionsRow {
                    items(ForkSort.entries) { sort ->
                        ForkChip(
                            icon = forkSortIcon(sort),
                            label = sort.label,
                            selected = state.sort == sort,
                            selectedColor = service.brandColor,
                            onClick = { viewModel.setSort(sort); closeFilter() }
                        )
                    }
                }
                null -> Unit
            }

            // ── Poster grid / states ────────────────────────────────────
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    state.isLoading && state.items.isEmpty() -> {
                        ForkPosterSkeletonGrid(minPosterWidthDp = 132)
                    }
                    state.error != null && state.items.isEmpty() -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "Couldn't load the ${service.displayName} catalogue",
                                color = Color.White,
                                fontSize = 18.sp
                            )
                            Text(
                                text = state.error ?: "",
                                color = Color(0xFF98A2B8),
                                fontSize = 14.sp
                            )
                            ForkChip(
                                icon = Icons.Default.Refresh,
                                label = "Retry",
                                selected = true,
                                selectedColor = service.brandColor,
                                onClick = { viewModel.retry() }
                            )
                        }
                    }
                    state.items.isEmpty() -> {
                        Text(
                            text = "Nothing matches those filters",
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 18.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 132.dp),
                            state = gridState,
                            contentPadding = PaddingValues(
                                start = 48.dp, end = 48.dp, top = 20.dp, bottom = 48.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalArrangement = Arrangement.spacedBy(22.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.items, key = { "${state.mediaType}_${it.tmdbId}" }) { item ->
                                ForkPosterCard(
                                    item = item,
                                    genreName = item.genreIds.firstNotNullOfOrNull { state.genreName(it) },
                                    onClick = {
                                        onNavigateToDetail(
                                            "tmdb:${item.tmdbId}",
                                            if (state.mediaType == ForkMediaType.MOVIE) "movie" else "series",
                                            ""
                                        )
                                    }
                                )
                            }
                        }
                        if (state.isLoading || state.isLoadingMore) {
                            CircularProgressIndicator(
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 20.dp)
                                    .size(32.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterOptionsRow(content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    ForkPillRail(
        modifier = Modifier.padding(top = 12.dp),
        spacing = 8.dp,
        content = content
    )
}

@Composable
private fun ForkChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = Color.White,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        backgroundColor = if (selected) selectedColor else Color.White.copy(alpha = 0.10f),
        focusedScale = 1.07f,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(7.dp))
            }
            Text(
                text = label,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
            if (trailingIcon != null) {
                Spacer(Modifier.width(5.dp))
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ForkPosterCard(
    item: ForkCatalogItem,
    genreName: String?,
    onClick: () -> Unit
) {
    Column {
        ForkFocusableBox(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            backgroundColor = Color(0xFF171D2B),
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
                Text(
                    text = item.title,
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(12.dp)
                )
            }
            item.rating?.let { rating ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFC107),
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                        text = "%.1f".format(rating),
                        color = Color(0xFFFFC107),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val meta = listOfNotNull(item.year, genreName).joinToString(" • ")
        if (meta.isNotEmpty()) {
            Text(
                text = meta,
                color = Color(0xFF98A2B8),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
