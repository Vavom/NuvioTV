package com.nuvio.tv.fork

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

// Mockup theme (theme.css): dark navy, red accent, 14dp radius.
private object ForkLiveColors {
    val Bg = Color(0xFF07090F)
    val Surface = Color(0xFF10141F)
    val Raised = Color(0xFF171D2B)
    val Text = Color(0xFFF4F6FB)
    val Dim = Color(0xFF98A2B8)
    val Border = Color(0xFF232B3D)
    val Accent = Color(0xFFE50914)
}

/**
 * Fork (beta.16): sports-first Live TV home, matching Noah's mockup —
 * hero live match, sport pills, Live Now, Starting Soon, Channels.
 * Data is whatever the installed add-ons publish (see LiveTvViewModel);
 * scores/times are shown only when the add-on itself provides them.
 *
 * Root destination: back behaviour (open drawer / exit) is MainActivity's,
 * same as Home/Search/Library, so no BackHandler here.
 */
@Composable
fun LiveTvScreen(
    onWatch: (ForkLiveItem) -> Unit,
    onOpenAddons: () -> Unit,
    viewModel: LiveTvViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hero = state.hero
    val primaryFocusRequester = remember { FocusRequester() }
    var initialFocusDone by remember { mutableStateOf(false) }

    // Mockup autofocuses Watch Live. Do it once, when the hero (or the
    // empty-state action) first appears — never steal focus on refresh.
    LaunchedEffect(hero?.key, state.phase) {
        if (!initialFocusDone && (hero != null || state.phase != ForkLivePhase.LOADING)) {
            initialFocusDone = true
            runCatching { primaryFocusRequester.requestFocus() }
        }
    }

    // Live listings go stale; refresh quietly while the screen is open.
    LaunchedEffect(Unit) {
        while (true) {
            delay(AUTO_REFRESH_MS)
            viewModel.refresh()
        }
    }

    val liveNow = state.filteredLiveNow
    val startingSoon = state.filteredStartingSoon

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 270.dp),
        modifier = Modifier
            .fillMaxSize()
            .background(ForkLiveColors.Bg),
        contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 64.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── Hero ────────────────────────────────────────────────────────
        item(span = { GridItemSpan(maxLineSpan) }, key = "hero") {
            if (hero != null) {
                LiveHero(
                    item = hero,
                    watchFocusRequester = primaryFocusRequester,
                    onWatch = { onWatch(hero) },
                    onRefresh = viewModel::refresh
                )
            } else {
                LiveHeroShell(
                    state = state,
                    actionFocusRequester = primaryFocusRequester,
                    onOpenAddons = onOpenAddons,
                    onRefresh = viewModel::refresh
                )
            }
        }

        // ── Sport pills ─────────────────────────────────────────────────
        item(span = { GridItemSpan(maxLineSpan) }, key = "pills") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                items(state.categories, key = { it }) { category ->
                    LivePill(
                        label = category,
                        selected = state.selectedCategory == category,
                        onClick = { viewModel.selectCategory(category) }
                    )
                }
            }
        }

        state.partialError?.let { message ->
            item(span = { GridItemSpan(maxLineSpan) }, key = "partial-error") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(ForkLiveColors.Surface)
                        .border(1.dp, ForkLiveColors.Border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message,
                        color = ForkLiveColors.Dim,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    LivePill(label = "Retry", selected = false, onClick = viewModel::refresh)
                }
            }
        }

        // ── Live Now ────────────────────────────────────────────────────
        item(span = { GridItemSpan(maxLineSpan) }, key = "live-header") {
            SectionHeader(
                title = "Live Now",
                countLabel = if (liveNow.isNotEmpty()) {
                    "${liveNow.size} event${if (liveNow.size == 1) "" else "s"}"
                } else {
                    null
                },
                showSpinner = state.isRefreshing
            )
        }
        if (liveNow.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "live-empty") {
                EmptySectionCard(
                    text = when {
                        state.phase == ForkLivePhase.LOADING -> "Loading live events from your add-ons…"
                        state.selectedCategory != FORK_LIVE_ALL ->
                            "Nothing live in ${state.selectedCategory} right now — check Starting Soon below."
                        else -> "No live events from your add-ons right now."
                    },
                    showSpinner = state.phase == ForkLivePhase.LOADING
                )
            }
        } else {
            items(liveNow, key = { "live:${it.key}" }) { item ->
                LiveEventCard(item = item, onClick = { onWatch(item) })
            }
        }

        // ── Starting Soon ───────────────────────────────────────────────
        item(span = { GridItemSpan(maxLineSpan) }, key = "soon-header") {
            SectionHeader(title = "Starting Soon", countLabel = null, showSpinner = false)
        }
        if (startingSoon.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "soon-empty") {
                EmptySectionCard(
                    text = when {
                        state.phase == ForkLivePhase.LOADING -> "Loading upcoming events…"
                        state.selectedCategory != FORK_LIVE_ALL ->
                            "No upcoming ${state.selectedCategory} events from your add-ons."
                        else -> "No upcoming events from your add-ons. " +
                            "If an add-on publishes a fixtures or schedule catalogue, it will appear here."
                    },
                    showSpinner = state.phase == ForkLivePhase.LOADING
                )
            }
        } else {
            items(
                startingSoon,
                key = { "soon:${it.key}" },
                span = { GridItemSpan(if (maxLineSpan >= 4) maxLineSpan / 2 else maxLineSpan) }
            ) { item ->
                StartingSoonRow(item = item, onClick = { onWatch(item) })
            }
        }

        // ── Channels ────────────────────────────────────────────────────
        item(span = { GridItemSpan(maxLineSpan) }, key = "channels-header") {
            SectionHeader(
                title = "Channels",
                countLabel = if (state.channels.isNotEmpty()) "${state.channels.size}" else null,
                subtitle = if (state.sourceNames.isNotEmpty()) {
                    "From ${state.sourceNames.joinToString(", ")}"
                } else {
                    null
                },
                showSpinner = false
            )
        }
        if (state.channels.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "channels-empty") {
                EmptySectionCard(
                    text = when (state.phase) {
                        ForkLivePhase.LOADING -> "Loading channels from your add-ons…"
                        ForkLivePhase.NO_ADDONS ->
                            "No add-ons installed yet — live channels come from your Stremio add-ons."
                        ForkLivePhase.NO_LIVE_CATALOGS ->
                            "None of your add-ons publish a live channel or sports catalogue."
                        ForkLivePhase.READY ->
                            "No channels returned by your live catalogues."
                    },
                    showSpinner = state.phase == ForkLivePhase.LOADING
                )
            }
        } else {
            items(state.channels, key = { "channel:${it.key}" }) { item ->
                ChannelCard(item = item, onClick = { onWatch(item) })
            }
        }
    }
}

private const val AUTO_REFRESH_MS = 5 * 60_000L

// ── Hero ────────────────────────────────────────────────────────────────────

@Composable
private fun LiveHero(
    item: ForkLiveItem,
    watchFocusRequester: FocusRequester,
    onWatch: () -> Unit,
    onRefresh: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(ForkLiveColors.Raised)
            .border(1.dp, ForkLiveColors.Border, RoundedCornerShape(18.dp))
    ) {
        val backdrop = item.backgroundUrl ?: item.posterUrl
        if (backdrop != null) {
            AsyncImage(
                model = backdrop,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.35f),
                            Color.Transparent,
                            ForkLiveColors.Bg.copy(alpha = 0.92f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 36.dp, end = 36.dp, bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveBadge(label = "Live")
                Spacer(Modifier.width(12.dp))
                Text(
                    text = listOf(item.eyebrow, item.addonName)
                        .filter { it.isNotBlank() }
                        .distinct()
                        .joinToString(" · ")
                        .uppercase(),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.logoUrl != null) {
                    Spacer(Modifier.weight(1f))
                    AsyncImage(
                        model = item.logoUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .height(44.dp)
                            .width(120.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = versusTitle(item, baseSize = 40),
                color = ForkLiveColors.Text,
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 44.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            item.description?.let { description ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = description,
                    color = ForkLiveColors.Dim,
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ForkFocusableBox(
                    onClick = onWatch,
                    shape = RoundedCornerShape(999.dp),
                    backgroundColor = ForkLiveColors.Accent,
                    focusedScale = 1.06f,
                    modifier = Modifier.focusRequester(watchFocusRequester)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Watch live",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                ForkFocusableBox(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(999.dp),
                    backgroundColor = Color.White.copy(alpha = 0.14f),
                    focusedScale = 1.06f,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Refresh",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/** Hero shell for loading / no add-ons / no live catalogues / error — same shape, honest copy. */
@Composable
private fun LiveHeroShell(
    state: LiveTvUiState,
    actionFocusRequester: FocusRequester,
    onOpenAddons: () -> Unit,
    onRefresh: () -> Unit
) {
    val loadError = state.error
    val (headline, copy) = when {
        state.phase == ForkLivePhase.LOADING ->
            "Finding live sport…" to "Checking your add-ons for live channels and events."
        state.phase == ForkLivePhase.NO_ADDONS ->
            "Live TV, sports first" to
                "No add-ons installed yet. Install a live TV or sports add-on and its " +
                "channels and events will show up here."
        state.phase == ForkLivePhase.NO_LIVE_CATALOGS ->
            "No live catalogues found" to
                "None of your installed add-ons publish a live channel or sports catalogue. " +
                "Add one and it will appear here automatically."
        loadError != null ->
            "Couldn't load live TV" to loadError
        else ->
            "Nothing live right now" to
                "Your live catalogues loaded but returned no channels or events. " +
                "Try refreshing in a bit."
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1B1220), ForkLiveColors.Raised, ForkLiveColors.Surface)
                )
            )
            .border(1.dp, ForkLiveColors.Border, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 36.dp, end = 36.dp, bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveBadge(label = "Live TV")
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "SPORTS FIRST",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                if (state.phase == ForkLivePhase.LOADING) {
                    Spacer(Modifier.width(14.dp))
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = headline,
                color = ForkLiveColors.Text,
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 44.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = copy,
                color = ForkLiveColors.Dim,
                fontSize = 15.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (state.phase != ForkLivePhase.LOADING) {
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val needsAddons = state.phase == ForkLivePhase.NO_ADDONS ||
                        state.phase == ForkLivePhase.NO_LIVE_CATALOGS
                    ForkFocusableBox(
                        onClick = if (needsAddons) onOpenAddons else onRefresh,
                        shape = RoundedCornerShape(999.dp),
                        backgroundColor = ForkLiveColors.Accent,
                        focusedScale = 1.06f,
                        modifier = Modifier.focusRequester(actionFocusRequester)
                    ) {
                        Text(
                            text = if (needsAddons) "Open add-on manager" else "Retry",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 13.dp)
                        )
                    }
                    if (needsAddons) {
                        ForkFocusableBox(
                            onClick = onRefresh,
                            shape = RoundedCornerShape(999.dp),
                            backgroundColor = Color.White.copy(alpha = 0.14f),
                            focusedScale = 1.06f,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.35f)
                        ) {
                            Text(
                                text = "Refresh",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 13.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Cards & rows ────────────────────────────────────────────────────────────

private val LiveCardPalettes = listOf(
    Color(0xFF14213D) to Color(0xFF0B1220),
    Color(0xFF2A1218) to Color(0xFF140A10),
    Color(0xFF0F2A24) to Color(0xFF081511),
    Color(0xFF241A3D) to Color(0xFF100B20),
    Color(0xFF33240E) to Color(0xFF171106),
    Color(0xFF12303A) to Color(0xFF08161B)
)

@Composable
private fun LiveEventCard(item: ForkLiveItem, onClick: () -> Unit) {
    val palette = LiveCardPalettes[
        (item.title.hashCode() and Int.MAX_VALUE) % LiveCardPalettes.size
    ]
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        backgroundColor = ForkLiveColors.Surface,
        focusedScale = 1.05f,
        unfocusedBorderColor = ForkLiveColors.Border,
        modifier = Modifier
            .fillMaxWidth()
            .height(172.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(colors = listOf(palette.first, palette.second)))
        ) {
            if (item.backgroundUrl != null) {
                AsyncImage(
                    model = item.backgroundUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.35f)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.eyebrow.uppercase(),
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    LiveBadge(label = "Live", small = true)
                }
                Spacer(Modifier.height(14.dp))
                if (item.homeTeam != null && item.awayTeam != null) {
                    Text(
                        text = item.homeTeam,
                        color = ForkLiveColors.Text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "vs",
                        color = ForkLiveColors.Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = item.awayTeam,
                        color = ForkLiveColors.Text.copy(alpha = 0.92f),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = item.title,
                        color = ForkLiveColors.Text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 24.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    item.description?.let { description ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = description,
                            color = ForkLiveColors.Dim,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.logoUrl != null) {
                        AsyncImage(
                            model = item.logoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(22.dp)
                                .width(56.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = listOf(item.catalogName, item.addonName)
                            .filter { it.isNotBlank() }
                            .distinct()
                            .joinToString(" · "),
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StartingSoonRow(item: ForkLiveItem, onClick: () -> Unit) {
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        backgroundColor = ForkLiveColors.Surface,
        focusedScale = 1.03f,
        unfocusedBorderColor = ForkLiveColors.Border,
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.eyebrow.uppercase(),
                    color = ForkLiveColors.Dim,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = item.title,
                    color = ForkLiveColors.Text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = listOfNotNull(
                        item.timeLabel?.let { "Starts $it" },
                        item.catalogName.takeIf { it.isNotBlank() },
                        item.addonName
                    ).distinct().joinToString(" · "),
                    color = ForkLiveColors.Dim,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(16.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 18.dp, vertical = 9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = ForkLiveColors.Text,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Watch",
                        color = ForkLiveColors.Text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelCard(item: ForkLiveItem, onClick: () -> Unit) {
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        backgroundColor = ForkLiveColors.Surface,
        focusedScale = 1.05f,
        unfocusedBorderColor = ForkLiveColors.Border,
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ForkLiveColors.Raised),
                    contentAlignment = Alignment.Center
                ) {
                    val logo = item.logoUrl ?: item.posterUrl
                    if (logo != null) {
                        AsyncImage(
                            model = logo,
                            contentDescription = item.title,
                            contentScale = if (item.logoUrl != null) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(if (item.logoUrl != null) 5.dp else 0.dp)
                        )
                    } else {
                        Text(
                            text = item.title.trim().firstOrNull()?.uppercase() ?: "TV",
                            color = ForkLiveColors.Text,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = item.title,
                    color = ForkLiveColors.Text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                LiveBadge(label = "Live", small = true)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = item.description ?: listOf(item.catalogName, item.addonName)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" · "),
                color = ForkLiveColors.Dim,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ── Small pieces ────────────────────────────────────────────────────────────

@Composable
private fun LiveBadge(label: String, small: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "livePulse")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ForkLiveColors.Accent)
            .padding(horizontal = if (small) 7.dp else 10.dp, vertical = if (small) 3.dp else 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (small) 6.dp else 8.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(Color.White)
        )
        Spacer(Modifier.width(if (small) 5.dp else 7.dp))
        Text(
            text = label.uppercase(),
            color = Color.White,
            fontSize = if (small) 10.sp else 12.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
private fun LivePill(label: String, selected: Boolean, onClick: () -> Unit) {
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        backgroundColor = if (selected) ForkLiveColors.Accent else ForkLiveColors.Surface,
        focusedScale = 1.06f,
        unfocusedBorderColor = if (selected) ForkLiveColors.Accent else ForkLiveColors.Border
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else ForkLiveColors.Dim,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun SectionHeader(
    title: String,
    countLabel: String?,
    subtitle: String? = null,
    showSpinner: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = ForkLiveColors.Text,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold
        )
        if (countLabel != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = countLabel,
                color = Color(0xFFF87171),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (subtitle != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = subtitle,
                color = ForkLiveColors.Dim,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showSpinner) {
            Spacer(Modifier.width(14.dp))
            CircularProgressIndicator(
                color = ForkLiveColors.Dim,
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp
            )
        }
    }
}

@Composable
private fun EmptySectionCard(text: String, showSpinner: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ForkLiveColors.Surface)
            .border(1.dp, ForkLiveColors.Border, RoundedCornerShape(14.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showSpinner) {
            CircularProgressIndicator(
                color = ForkLiveColors.Dim,
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp
            )
            Spacer(Modifier.width(14.dp))
        }
        Text(
            text = text,
            color = ForkLiveColors.Dim,
            fontSize = 14.sp,
            lineHeight = 19.sp
        )
    }
}

private fun versusTitle(item: ForkLiveItem, baseSize: Int) = buildAnnotatedString {
    if (item.homeTeam != null && item.awayTeam != null) {
        append(item.homeTeam)
        withStyle(
            SpanStyle(
                color = ForkLiveColors.Accent,
                fontSize = (baseSize * 0.55f).sp,
                fontWeight = FontWeight.ExtraBold
            )
        ) {
            append("  vs  ")
        }
        append(item.awayTeam)
    } else {
        append(item.title)
    }
}
