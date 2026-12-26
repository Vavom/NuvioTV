package com.nuvio.tv.fork

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsBaseball
import androidx.compose.material.icons.filled.SportsBasketball
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsFootball
import androidx.compose.material.icons.filled.SportsGolf
import androidx.compose.material.icons.filled.SportsHockey
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material.icons.filled.SportsMotorsports
import androidx.compose.material.icons.filled.SportsRugby
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.filled.SportsVolleyball
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// Reference theme: near-black navy page, red LIVE accent, white selected pills.
private object ForkLiveColors {
    val Bg = Color(0xFF07090F)
    val Surface = Color(0xFF121826)
    val Raised = Color(0xFF1B2130)
    val Text = Color(0xFFF4F6FB)
    val Dim = Color(0xFF98A2B8)
    val Border = Color(0xFF232B3D)
    val Accent = Color(0xFFE50914)
    val Amber = Color(0xFFFFC24B)
}

private val PagePadding = 48.dp

/**
 * Fork (beta.18): Live TV restyled to Noah's reference — full-bleed hero
 * artwork fading under the transparent top nav and into the page, red LIVE
 * badge, parsed score/clock pill + channel-logo pill, white Watch Live and
 * glass Favourite buttons, icon sport pills (selected = white), Live Now
 * cards with thumbnail/team rows/scores, Starting Soon artwork cards and a
 * logo-forward Channels grid.
 *
 * Data is whatever the installed add-ons publish (see LiveTvViewModel):
 * scores, minutes, crests and channel logos appear only when the add-on
 * itself provides them — otherwise initial avatars, category icons and
 * catalogue names stand in. Nothing is fabricated.
 *
 * The hero assumes the parent scaffold no longer pads the Live route by the
 * 68dp top-nav height, so artwork runs to the very top of the screen.
 * Root destination: back behaviour is MainActivity's, same as Home.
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

    // Reference autofocuses Watch Live. Do it once, when the hero (or the
    // empty-state action) first appears — never steal focus on refresh.
    LaunchedEffect(hero?.key, state.phase) {
        if (!initialFocusDone && (hero != null || state.phase != ForkLivePhase.LOADING)) {
            initialFocusDone = true
            runCatching { primaryFocusRequester.requestFocus() }
        }
    }

    // Beta.22 drill-in: clicking a sport with leagues swaps the sport
    // pill row for that sport's league row; Back (or the ‹ Sports pill)
    // swaps back to the sport row instead of leaving Live TV.
    var drilledIntoLeagues by remember { mutableStateOf(false) }
    val showLeagueRow = drilledIntoLeagues &&
        state.selectedCategory != FORK_LIVE_ALL && state.leagues.isNotEmpty()
    val sportFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val leagueAllFocusRequester = remember { FocusRequester() }
    var restoreSportFocus by remember { mutableStateOf<String?>(null) }

    fun exitLeagueRow() {
        restoreSportFocus = state.selectedCategory
        drilledIntoLeagues = false
    }
    BackHandler(enabled = showLeagueRow) { exitLeagueRow() }
    // Sport with no leagues: stay on the sport row, just filtered.
    LaunchedEffect(state.selectedCategory, state.leagues) {
        if (drilledIntoLeagues && state.selectedCategory != FORK_LIVE_ALL &&
            state.leagues.isEmpty()
        ) {
            drilledIntoLeagues = false
        }
    }
    LaunchedEffect(showLeagueRow) {
        if (showLeagueRow) {
            delay(80)
            runCatching { leagueAllFocusRequester.requestFocus() }
        }
    }
    LaunchedEffect(showLeagueRow, restoreSportFocus) {
        val target = restoreSportFocus
        if (!showLeagueRow && target != null) {
            delay(80)
            runCatching { sportFocusRequesters[target]?.requestFocus() }
            restoreSportFocus = null
        }
    }

    // Live listings go stale; refresh quietly while the screen is open.
    LaunchedEffect(Unit) {
        while (true) {
            delay(AUTO_REFRESH_MS)
            viewModel.refresh()
        }
    }

    val configuration = LocalConfiguration.current
    val heroHeight = (configuration.screenHeightDp * 0.66f)
        .roundToInt().coerceIn(380, 600).dp
    val rowCardWidth = (configuration.screenWidthDp - 96).coerceIn(280, 400).dp
    val channelColumns = ((configuration.screenWidthDp - 96 + 16) / 292).coerceIn(2, 6)

    val liveNow = state.filteredLiveNow
    val startingSoon = state.filteredStartingSoon
    val channels = state.filteredChannels

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ForkLiveColors.Bg),
        contentPadding = PaddingValues(bottom = 64.dp)
    ) {
        // ── Full-bleed hero ─────────────────────────────────────────────
        item(key = "hero") {
            if (hero != null) {
                LiveHero(
                    item = hero,
                    height = heroHeight,
                    isFavourite = state.isFavourite(hero),
                    watchFocusRequester = primaryFocusRequester,
                    onWatch = { onWatch(hero) },
                    onToggleFavourite = { viewModel.toggleFavourite(hero) },
                    onRefresh = viewModel::refresh
                )
            } else {
                LiveHeroShell(
                    state = state,
                    height = heroHeight,
                    actionFocusRequester = primaryFocusRequester,
                    onOpenAddons = onOpenAddons,
                    onRefresh = viewModel::refresh
                )
            }
        }

        // ── Sport pills ⇄ league pills drill-in (beta.22) ─────────────
        // One single-row fading rail; clicking a sport with leagues swaps
        // it for the league row, Back / ‹ Sports swaps back.
        item(key = "pills") {
            AnimatedContent(
                targetState = showLeagueRow,
                transitionSpec = {
                    if (targetState) {
                        (slideInHorizontally(tween(220)) { it / 3 } + fadeIn(tween(180)))
                            .togetherWith(
                                slideOutHorizontally(tween(220)) { -it / 3 } + fadeOut(tween(140))
                            )
                    } else {
                        (slideInHorizontally(tween(220)) { -it / 3 } + fadeIn(tween(180)))
                            .togetherWith(
                                slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(140))
                            )
                    }
                },
                label = "livePillDrillIn"
            ) { leagueRow ->
                if (leagueRow) {
                    ForkPillRail(
                        modifier = Modifier.padding(top = 12.dp),
                        spacing = 10.dp,
                        verticalPadding = 8.dp,
                        fadeColor = ForkLiveColors.Bg
                    ) {
                        item(key = "league-back") {
                            LivePill(
                                label = "Sports",
                                icon = Icons.Default.ArrowBack,
                                selected = false,
                                onClick = { exitLeagueRow() }
                            )
                        }
                        item(key = "league-all") {
                            LivePill(
                                label = "All ${state.selectedCategory}",
                                icon = categoryIcon(state.selectedCategory),
                                selected = state.selectedLeague == FORK_LIVE_ALL,
                                modifier = Modifier.focusRequester(leagueAllFocusRequester),
                                onClick = { viewModel.selectLeague(FORK_LIVE_ALL) }
                            )
                        }
                        items(state.leagues, key = { "league:$it" }) { league ->
                            LivePill(
                                label = league,
                                icon = Icons.Default.EmojiEvents,
                                league = league,
                                selected = state.selectedLeague == league,
                                onClick = { viewModel.selectLeague(league) }
                            )
                        }
                    }
                } else {
                    ForkPillRail(
                        modifier = Modifier.padding(top = 12.dp),
                        spacing = 10.dp,
                        verticalPadding = 8.dp,
                        fadeColor = ForkLiveColors.Bg
                    ) {
                        items(state.categories, key = { it }) { category ->
                            LivePill(
                                label = category,
                                icon = categoryIcon(category),
                                selected = state.selectedCategory == category,
                                modifier = Modifier.focusRequester(
                                    sportFocusRequesters.getOrPut(category) { FocusRequester() }
                                ),
                                onClick = {
                                    viewModel.selectCategory(category)
                                    // Drill in only if this sport actually
                                    // has leagues; checked once state lands.
                                    if (category != FORK_LIVE_ALL) {
                                        drilledIntoLeagues = true
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        state.partialError?.let { message ->
            item(key = "partial-error") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PagePadding, vertical = 8.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(ForkLiveColors.Surface)
                        .border(1.dp, ForkLiveColors.Border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = ForkLiveColors.Amber,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = message,
                        color = ForkLiveColors.Dim,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    LivePill(
                        label = "Retry",
                        icon = Icons.Default.Refresh,
                        selected = false,
                        onClick = viewModel::refresh
                    )
                }
            }
        }

        // ── Live Now ────────────────────────────────────────────────────
        item(key = "live-header") {
            SectionHeader(
                title = "Live Now",
                icon = Icons.Default.Bolt,
                countLabel = if (liveNow.isNotEmpty()) {
                    "${liveNow.size} event${if (liveNow.size == 1) "" else "s"}"
                } else {
                    null
                },
                showSpinner = state.isRefreshing
            )
        }
        if (liveNow.isEmpty()) {
            item(key = "live-empty") {
                EmptySectionCard(
                    text = when {
                        state.phase == ForkLivePhase.LOADING ->
                            "Loading live events from your add-ons…"
                        state.selectedCategory != FORK_LIVE_ALL ->
                            "Nothing live in ${state.selectedCategory} right now — " +
                                "check Starting Soon and Channels below."
                        else -> "No live events from your add-ons right now."
                    },
                    icon = Icons.Default.LiveTv,
                    showSpinner = state.phase == ForkLivePhase.LOADING
                )
            }
        } else {
            item(key = "live-row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(
                        start = PagePadding, end = PagePadding, top = 10.dp, bottom = 12.dp
                    )
                ) {
                    items(liveNow, key = { "live:${it.key}" }) { item ->
                        LiveEventCard(
                            item = item,
                            isFavourite = state.isFavourite(item),
                            width = rowCardWidth,
                            onClick = { onWatch(item) }
                        )
                    }
                }
            }
        }

        // ── Starting Soon ───────────────────────────────────────────────
        item(key = "soon-header") {
            SectionHeader(
                title = "Starting Soon",
                icon = Icons.Default.Schedule,
                countLabel = if (startingSoon.isNotEmpty()) {
                    "${startingSoon.size} event${if (startingSoon.size == 1) "" else "s"}"
                } else {
                    null
                },
                showSpinner = false
            )
        }
        if (startingSoon.isEmpty()) {
            item(key = "soon-empty") {
                EmptySectionCard(
                    text = when {
                        state.phase == ForkLivePhase.LOADING -> "Loading upcoming events…"
                        state.selectedCategory != FORK_LIVE_ALL ->
                            "No upcoming ${state.selectedCategory} events from your add-ons."
                        else -> "No upcoming events from your add-ons. " +
                            "If an add-on publishes a fixtures or schedule catalogue, it will appear here."
                    },
                    icon = Icons.Default.Schedule,
                    showSpinner = state.phase == ForkLivePhase.LOADING
                )
            }
        } else {
            item(key = "soon-row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(
                        start = PagePadding, end = PagePadding, top = 10.dp, bottom = 12.dp
                    )
                ) {
                    items(startingSoon, key = { "soon:${it.key}" }) { item ->
                        StartingSoonCard(
                            item = item,
                            isFavourite = state.isFavourite(item),
                            width = rowCardWidth,
                            onClick = { onWatch(item) }
                        )
                    }
                }
            }
        }

        // ── More Events (no live evidence, no future start: never badged LIVE) ──
        if (state.filteredOtherEvents.isNotEmpty()) {
            item(key = "other-header") {
                SectionHeader(
                    title = "More Events",
                    icon = Icons.Default.EmojiEvents,
                    countLabel = "${state.filteredOtherEvents.size} event" +
                        if (state.filteredOtherEvents.size == 1) "" else "s",
                    showSpinner = false
                )
            }
            item(key = "other-row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(
                        start = PagePadding, end = PagePadding, top = 10.dp, bottom = 12.dp
                    )
                ) {
                    items(state.filteredOtherEvents, key = { "other:${it.key}" }) { item ->
                        StartingSoonCard(
                            item = item,
                            isFavourite = state.isFavourite(item),
                            width = rowCardWidth,
                            onClick = { onWatch(item) }
                        )
                    }
                }
            }
        }

        // ── Channels ────────────────────────────────────────────────────
        item(key = "channels-header") {
            SectionHeader(
                title = "Channels",
                icon = Icons.Default.Tv,
                countLabel = if (channels.isNotEmpty()) "${channels.size}" else null,
                subtitle = if (state.sourceNames.isNotEmpty()) {
                    "From ${state.sourceNames.joinToString(", ")}"
                } else {
                    null
                },
                showSpinner = false
            )
        }
        if (channels.isEmpty()) {
            item(key = "channels-empty") {
                EmptySectionCard(
                    text = when {
                        state.channels.isNotEmpty() && state.selectedCategory != FORK_LIVE_ALL ->
                            "No ${state.selectedCategory} channels from your add-ons."
                        state.phase == ForkLivePhase.LOADING -> "Loading channels from your add-ons…"
                        state.phase == ForkLivePhase.NO_ADDONS ->
                            "No add-ons installed yet — live channels come from your Stremio add-ons."
                        state.phase == ForkLivePhase.NO_LIVE_CATALOGS ->
                            "None of your add-ons publish a live channel or sports catalogue."
                        else -> "No channels returned by your live catalogues."
                    },
                    icon = Icons.Default.Tv,
                    showSpinner = state.phase == ForkLivePhase.LOADING
                )
            }
        } else {
            items(
                channels.chunked(channelColumns),
                key = { row -> "channels:${row.first().key}" }
            ) { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = PagePadding, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    row.forEach { item ->
                        ChannelCard(
                            item = item,
                            isFavourite = state.isFavourite(item),
                            onClick = { onWatch(item) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(channelColumns - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private const val AUTO_REFRESH_MS = 5 * 60_000L

// ── Hero ────────────────────────────────────────────────────────────────────

@Composable
private fun LiveHero(
    item: ForkLiveItem,
    height: androidx.compose.ui.unit.Dp,
    isFavourite: Boolean,
    watchFocusRequester: FocusRequester,
    onWatch: () -> Unit,
    onToggleFavourite: () -> Unit,
    onRefresh: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(ForkLiveColors.Raised)
    ) {
        val backdrop = item.backgroundUrl ?: item.posterUrl
        // Crossfade artwork when the featured live item changes.
        Crossfade(
            targetState = backdrop,
            animationSpec = tween(durationMillis = 450),
            label = "liveHeroBackdrop",
            modifier = Modifier.fillMaxSize()
        ) { backdropUrl ->
        if (backdropUrl != null) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // No artwork from the add-on: palette gradient + category icon
            // watermark + the channel logo large, so it still reads as a hero.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(heroGradient(item.title))
            )
            Icon(
                imageVector = categoryIcon(item.category ?: FORK_LIVE_ALL),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.10f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 72.dp)
                    .size(260.dp)
            )
            if (item.logoUrl != null) {
                AsyncImage(
                    model = item.logoUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 96.dp)
                        .height(110.dp)
                        .widthIn(max = 300.dp)
                )
            }
        }
        }
        HeroScrims()

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(if (maxWidth > 720.dp) 0.70f else 1f)
                .padding(start = PagePadding, end = PagePadding, bottom = 34.dp)
        ) {
            if (!item.isEvent || item.isLive) {
                LiveBadge(label = "Live")
                Spacer(Modifier.height(14.dp))
            }
            // League/category line, with its icon (and a rule, like the reference).
            Row(verticalAlignment = Alignment.CenterVertically) {
                ForkLeagueLogoOrIcon(
                    league = item.league,
                    fallbackIcon = categoryIcon(item.category ?: FORK_LIVE_ALL),
                    logoHeight = 26.dp,
                    logoMaxWidth = 96.dp,
                    iconTint = Color.White.copy(alpha = 0.92f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = item.eyebrow.ifBlank { item.addonName },
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(14.dp))
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.35f))
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = item.title,
                color = Color.White,
                fontSize = 48.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 52.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (item.scoreLabel == null && item.periodLabel == null) {
                item.description?.let { description ->
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = description,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            // Score pill only when parsed from real data; channel pill always
            // (logo image when the add-on provides one, name + icon otherwise).
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.scoreLabel != null || item.periodLabel != null) {
                    ScorePill(scoreLabel = item.scoreLabel, periodLabel = item.periodLabel)
                }
                ChannelPill(item = item)
            }
            Spacer(Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ForkFocusableBox(
                    onClick = onWatch,
                    shape = RoundedCornerShape(999.dp),
                    backgroundColor = Color.White,
                    focusedScale = 1.05f,
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor = ForkLiveColors.Accent,
                    modifier = Modifier.focusRequester(watchFocusRequester)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFF07090F),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Watch Live",
                            color = Color(0xFF07090F),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                ForkFocusableBox(
                    onClick = onToggleFavourite,
                    shape = RoundedCornerShape(999.dp),
                    backgroundColor = if (isFavourite) {
                        ForkLiveColors.Amber.copy(alpha = 0.18f)
                    } else {
                        Color.White.copy(alpha = 0.10f)
                    },
                    focusedScale = 1.05f,
                    unfocusedBorderColor = if (isFavourite) {
                        ForkLiveColors.Amber.copy(alpha = 0.75f)
                    } else {
                        Color.White.copy(alpha = 0.45f)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isFavourite) Icons.Default.Star else Icons.Default.Add,
                            contentDescription = null,
                            tint = if (isFavourite) ForkLiveColors.Amber else Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isFavourite) "Favourited" else "Favourite channel",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                ForkFocusableBox(
                    onClick = onRefresh,
                    shape = CircleShape,
                    backgroundColor = Color.White.copy(alpha = 0.10f),
                    focusedScale = 1.08f,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh live listings",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Top scrim into the nav, left scrim behind the copy, bottom fade into the page. */
@Composable
private fun HeroScrims() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.28f to Color.Transparent,
                        0.52f to Color.Transparent,
                        1f to ForkLiveColors.Bg
                    )
                )
            )
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to Color.Black.copy(alpha = 0.62f),
                        0.55f to Color.Black.copy(alpha = 0.18f),
                        0.85f to Color.Transparent
                    )
                )
            )
    )
}

/** Hero shell for loading / no add-ons / no live catalogues / error — same full-bleed shape, honest copy. */
@Composable
private fun LiveHeroShell(
    state: LiveTvUiState,
    height: androidx.compose.ui.unit.Dp,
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
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF2A1218), Color(0xFF14213D), ForkLiveColors.Bg)
                )
            )
    ) {
        Icon(
            imageVector = Icons.Default.LiveTv,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.09f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 72.dp)
                .size(280.dp)
        )
        HeroScrims()
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(if (maxWidth > 720.dp) 0.70f else 1f)
                .padding(start = PagePadding, end = PagePadding, bottom = 34.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveBadge(label = "Live TV")
                Spacer(Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "Sports first",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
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
                color = Color.White,
                fontSize = 48.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 52.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = copy,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 15.sp,
                lineHeight = 20.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (state.phase != ForkLivePhase.LOADING) {
                Spacer(Modifier.height(22.dp))
                val needsAddons = state.phase == ForkLivePhase.NO_ADDONS ||
                    state.phase == ForkLivePhase.NO_LIVE_CATALOGS
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ForkFocusableBox(
                        onClick = if (needsAddons) onOpenAddons else onRefresh,
                        shape = RoundedCornerShape(999.dp),
                        backgroundColor = Color.White,
                        focusedScale = 1.05f,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = ForkLiveColors.Accent,
                        modifier = Modifier.focusRequester(actionFocusRequester)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 26.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (needsAddons) {
                                    Icons.Default.Extension
                                } else {
                                    Icons.Default.Refresh
                                },
                                contentDescription = null,
                                tint = Color(0xFF07090F),
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (needsAddons) "Open add-on manager" else "Retry",
                                color = Color(0xFF07090F),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    if (needsAddons) {
                        ForkFocusableBox(
                            onClick = onRefresh,
                            shape = RoundedCornerShape(999.dp),
                            backgroundColor = Color.White.copy(alpha = 0.10f),
                            focusedScale = 1.05f,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.45f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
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
    }
}

/** "2 – 1 · 67'" glass pill. Only composed when score and/or clock were parsed. */
@Composable
private fun ScorePill(scoreLabel: String?, periodLabel: String?) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (scoreLabel != null) {
            Text(
                text = scoreLabel,
                color = Color.White,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            if (periodLabel != null) {
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "·",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = periodLabel,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (periodLabel != null) {
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = periodLabel,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

/**
 * Channel pill next to the score: the item's logo image (poster as fallback
 * when it isn't already the hero backdrop) inside a dark pill, or the
 * catalogue/add-on name with a TV icon when no image exists.
 */
@Composable
private fun ChannelPill(item: ForkLiveItem) {
    val logo = item.logoUrl ?: item.posterUrl?.takeIf { item.backgroundUrl != null }
    Row(
        modifier = Modifier
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (logo != null) {
            AsyncImage(
                model = logo,
                contentDescription = item.sourceLabel,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(34.dp)
                    .widthIn(max = 150.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Default.Tv,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(21.dp)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = item.sourceLabel.ifBlank { item.addonName },
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 230.dp)
            )
        }
    }
}

// ── Cards ───────────────────────────────────────────────────────────────────

private val LiveCardPalettes = listOf(
    Color(0xFF14213D) to Color(0xFF0B1220),
    Color(0xFF2A1218) to Color(0xFF140A10),
    Color(0xFF0F2A24) to Color(0xFF081511),
    Color(0xFF241A3D) to Color(0xFF100B20),
    Color(0xFF33240E) to Color(0xFF171106),
    Color(0xFF12303A) to Color(0xFF08161B)
)

private fun heroGradient(seed: String): Brush {
    val palette = LiveCardPalettes[(seed.hashCode() and Int.MAX_VALUE) % LiveCardPalettes.size]
    return Brush.linearGradient(colors = listOf(palette.first, palette.second))
}

/** Artwork thumbnail: backdrop/poster when provided, else gradient + icon + logo. */
@Composable
private fun CardThumbnail(
    item: ForkLiveItem,
    modifier: Modifier = Modifier
) {
    val artwork = item.backgroundUrl ?: item.posterUrl
    Box(
        modifier = modifier.background(heroGradient(item.title)),
        contentAlignment = Alignment.Center
    ) {
        if (artwork != null) {
            AsyncImage(
                model = artwork,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Black.copy(alpha = 0.28f),
                                0.45f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.45f)
                            )
                        )
                    )
            )
        } else {
            Icon(
                imageVector = categoryIcon(item.category ?: FORK_LIVE_ALL),
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.size(72.dp)
            )
            if (item.logoUrl != null) {
                AsyncImage(
                    model = item.logoUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(54.dp)
                        .widthIn(max = 190.dp)
                        .padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveEventCard(
    item: ForkLiveItem,
    isFavourite: Boolean,
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        backgroundColor = ForkLiveColors.Surface,
        focusedScale = 1.04f,
        unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
        focusedBorderColor = Color.White,
        modifier = Modifier
            .width(width)
            .height(252.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.fillMaxWidth().height(128.dp)) {
                CardThumbnail(item = item, modifier = Modifier.fillMaxSize())
                LiveBadge(
                    label = "Live",
                    small = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                )
                // Match clock top-right, only when parsed from real data.
                item.periodLabel?.let { period ->
                    GlassChip(
                        text = period,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    )
                }
                if (item.league != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        ForkLeagueLogoOrIcon(
                            league = item.league,
                            fallbackIcon = Icons.Default.EmojiEvents,
                            logoHeight = 20.dp,
                            logoMaxWidth = 80.dp
                        )
                    }
                } else {
                    item.category?.let { category ->
                        GlassChip(
                            text = category,
                            icon = categoryIcon(category),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (item.homeTeam != null && item.awayTeam != null) {
                    TeamRow(name = item.homeTeam, score = item.homeScore, logoUrl = item.logoUrl)
                    Spacer(Modifier.height(8.dp))
                    TeamRow(name = item.awayTeam, score = item.awayScore, logoUrl = item.logoUrl)
                } else {
                    Text(
                        text = item.title,
                        color = ForkLiveColors.Text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 22.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = item.description ?: item.eyebrow,
                        color = ForkLiveColors.Dim,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color.White.copy(alpha = 0.10f))
                )
                Spacer(Modifier.height(10.dp))
                CardFooter(item = item, isFavourite = isFavourite)
            }
        }
    }
}

@Composable
private fun TeamRow(name: String, score: Int?, logoUrl: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().height(30.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Crest: the item logo when the add-on provides one (the only crest
        // data available), else an initial-in-circle avatar.
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(ForkLiveColors.Raised)
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (logoUrl != null) {
                AsyncImage(
                    model = logoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(3.dp)
                )
            } else {
                Text(
                    text = name.trim().firstOrNull()?.uppercase() ?: "?",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        Spacer(Modifier.width(11.dp))
        Text(
            text = name,
            color = ForkLiveColors.Text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (score != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = score.toString(),
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

/** Footer: red-dot LIVE left (+ favourite star), channel logo/name right. */
@Composable
private fun CardFooter(item: ForkLiveItem, isFavourite: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().height(22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(ForkLiveColors.Accent)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = "LIVE",
            color = Color(0xFFF87171),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp
        )
        if (isFavourite) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = "Favourite",
                tint = ForkLiveColors.Amber,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.weight(1f))
        if (item.logoUrl != null) {
            AsyncImage(
                model = item.logoUrl,
                contentDescription = item.sourceLabel,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(20.dp)
                    .widthIn(max = 96.dp)
            )
        } else {
            Icon(
                imageVector = Icons.Default.Tv,
                contentDescription = null,
                tint = ForkLiveColors.Dim,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = item.sourceLabel,
                color = ForkLiveColors.Dim,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 190.dp)
            )
        }
    }
}

@Composable
private fun StartingSoonCard(
    item: ForkLiveItem,
    isFavourite: Boolean,
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        backgroundColor = ForkLiveColors.Surface,
        focusedScale = 1.04f,
        unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
        focusedBorderColor = Color.White,
        modifier = Modifier
            .width(width)
            .height(216.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CardThumbnail(item = item, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.Black.copy(alpha = 0.35f),
                                0.42f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.90f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Kickoff time chip only when the add-on actually gave a time.
                item.timeLabel?.let { time ->
                    GlassChip(text = time, icon = Icons.Default.Schedule)
                }
                item.category?.let { category ->
                    GlassChip(text = category, icon = categoryIcon(category))
                }
                if (item.league != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        ForkLeagueLogoOrIcon(
                            league = item.league,
                            fallbackIcon = Icons.Default.EmojiEvents,
                            logoHeight = 18.dp,
                            logoMaxWidth = 72.dp
                        )
                    }
                }
            }
            if (isFavourite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Favourite",
                        tint = ForkLiveColors.Amber,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 23.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = listOfNotNull(
                    item.category,
                    item.catalogName.takeIf { it.isNotBlank() }
                ).distinct().joinToString(" · ").ifBlank { item.description.orEmpty() }
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.logoUrl != null) {
                        AsyncImage(
                            model = item.logoUrl,
                            contentDescription = item.sourceLabel,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(18.dp)
                                .widthIn(max = 90.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Tv,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = item.sourceLabel,
                            color = Color.White.copy(alpha = 0.75f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 220.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/** Logo-forward channel card: big centred logo on a raised surface, name below. */
@Composable
private fun ChannelCard(
    item: ForkLiveItem,
    isFavourite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        backgroundColor = ForkLiveColors.Surface,
        focusedScale = 1.05f,
        unfocusedBorderColor = Color.White.copy(alpha = 0.08f),
        focusedBorderColor = Color.White,
        modifier = modifier.height(184.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(ForkLiveColors.Raised, ForkLiveColors.Surface)
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        item.logoUrl != null -> AsyncImage(
                            model = item.logoUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(72.dp)
                                .widthIn(max = 200.dp)
                                .padding(horizontal = 8.dp)
                        )
                        item.posterUrl != null -> AsyncImage(
                            model = item.posterUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                        )
                        item.backgroundUrl != null -> AsyncImage(
                            model = item.backgroundUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                        )
                        else -> Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(ForkLiveColors.Border),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = categoryIcon(item.category ?: FORK_LIVE_ALL),
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = item.title.trim().firstOrNull()?.uppercase() ?: "TV",
                                color = Color.White,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = item.title,
                    color = ForkLiveColors.Text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val source = item.sourceLabel.takeIf {
                    it.isNotBlank() && !it.equals(item.title, ignoreCase = true)
                }
                if (source != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = source,
                        color = ForkLiveColors.Dim,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            LiveBadge(
                label = "Live",
                small = true,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            )
            if (isFavourite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .border(1.dp, ForkLiveColors.Amber.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = "Favourite",
                        tint = ForkLiveColors.Amber,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

// ── Small pieces ────────────────────────────────────────────────────────────

@Composable
private fun LiveBadge(
    label: String,
    small: Boolean = false,
    modifier: Modifier = Modifier
) {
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
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(ForkLiveColors.Accent)
            .padding(horizontal = if (small) 8.dp else 11.dp, vertical = if (small) 4.dp else 6.dp),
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
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp
        )
    }
}

/** Dark glass chip used for period/time/category overlays on artwork. */
@Composable
private fun GlassChip(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Category pill with icon/logo; selected = white background, dark text (reference). */
@Composable
private fun LivePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    league: String? = null,
    modifier: Modifier = Modifier
) {
    val contentColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) Color(0xFF07090F) else ForkLiveColors.Text,
        animationSpec = androidx.compose.animation.core.tween(150),
        label = "livePillContent"
    )
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
        backgroundColor = if (selected) Color.White else ForkLiveColors.Raised,
        focusedScale = 1.06f,
        unfocusedBorderColor = if (selected) Color.White else Color.White.copy(alpha = 0.10f),
        // A white ring would vanish on the selected white pill: focus shows red there.
        focusedBorderColor = if (selected) ForkLiveColors.Accent else Color.White
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (league != null) {
                ForkLeagueLogoOrIcon(
                    league = league,
                    fallbackIcon = icon,
                    logoHeight = 24.dp,
                    logoMaxWidth = 76.dp,
                    iconTint = contentColor,
                    darkInset = true
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(9.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: ImageVector,
    countLabel: String?,
    subtitle: String? = null,
    showSpinner: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = PagePadding, end = PagePadding, top = 20.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ForkLiveColors.Accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = title,
            color = ForkLiveColors.Text,
            fontSize = 23.sp,
            fontWeight = FontWeight.ExtraBold
        )
        if (countLabel != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = countLabel,
                color = Color(0xFFF87171),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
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
        if (subtitle != null) {
            Spacer(Modifier.width(16.dp))
            Text(
                text = subtitle,
                color = ForkLiveColors.Dim,
                fontSize = 13.sp,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun EmptySectionCard(text: String, icon: ImageVector, showSpinner: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PagePadding, vertical = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ForkLiveColors.Surface)
            .border(1.dp, ForkLiveColors.Border, RoundedCornerShape(16.dp))
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(ForkLiveColors.Raised),
            contentAlignment = Alignment.Center
        ) {
            if (showSpinner) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Text(
            text = text,
            color = ForkLiveColors.Dim,
            fontSize = 14.sp,
            lineHeight = 19.sp
        )
    }
}

/**
 * Icon for every pill/category. Exact labels from the ViewModel first, then
 * keyword fallbacks for whatever other categories add-ons publish, so no
 * pill is ever text-only. All names verified against material-icons-extended
 * 1.7.8 (the in-tree dependency). Note: Material has no boxing-glove icon,
 * so Boxing/MMA uses SportsMma.
 */
private fun categoryIcon(label: String): ImageVector = when (label) {
    FORK_LIVE_ALL -> Icons.Default.Apps
    "Football" -> Icons.Default.SportsSoccer
    "NBA", "Basketball" -> Icons.Default.SportsBasketball
    "Tennis" -> Icons.Default.SportsTennis
    "F1", "Motorsport" -> Icons.Default.SportsMotorsports
    "Boxing", "MMA" -> Icons.Default.SportsMma
    "Cricket" -> Icons.Default.SportsCricket
    "Rugby" -> Icons.Default.SportsRugby
    "Golf" -> Icons.Default.SportsGolf
    "NFL" -> Icons.Default.SportsFootball
    "Baseball" -> Icons.Default.SportsBaseball
    "Hockey" -> Icons.Default.SportsHockey
    "Darts" -> Icons.Default.TrackChanges
    "Snooker" -> Icons.Default.Circle
    "Cycling" -> Icons.Default.DirectionsBike
    "Athletics" -> Icons.Default.DirectionsRun
    "Volleyball" -> Icons.Default.SportsVolleyball
    "News" -> Icons.Default.Newspaper
    "Kids" -> Icons.Default.SentimentVerySatisfied
    "Movies" -> Icons.Default.Movie
    "Documentary" -> Icons.Default.Videocam
    "Music" -> Icons.Default.MusicNote
    "Comedy" -> Icons.Default.TheaterComedy
    "Drama" -> Icons.Default.Theaters
    "Entertainment" -> Icons.Default.AutoAwesome
    else -> {
        val lower = label.lowercase()
        when {
            "news" in lower -> Icons.Default.Newspaper
            "kid" in lower || "child" in lower || "cartoon" in lower ->
                Icons.Default.SentimentVerySatisfied
            "movie" in lower || "film" in lower || "cinema" in lower -> Icons.Default.Movie
            "music" in lower -> Icons.Default.MusicNote
            "document" in lower -> Icons.Default.Videocam
            "comedy" in lower -> Icons.Default.TheaterComedy
            "drama" in lower -> Icons.Default.Theaters
            "sport" in lower -> Icons.Default.EmojiEvents
            "food" in lower || "cook" in lower -> Icons.Default.Restaurant
            "travel" in lower -> Icons.Default.Flight
            "business" in lower || "finance" in lower -> Icons.Default.TrendingUp
            "science" in lower -> Icons.Default.Science
            "nature" in lower || "animal" in lower || "pet" in lower -> Icons.Default.Pets
            "health" in lower || "wellness" in lower -> Icons.Default.Spa
            "fitness" in lower -> Icons.Default.FitnessCenter
            "swim" in lower -> Icons.Default.Pool
            "game" in lower || "esport" in lower -> Icons.Default.SportsEsports
            "education" in lower -> Icons.Default.School
            "family" in lower -> Icons.Default.FamilyRestroom
            "relig" in lower || "world" in lower -> Icons.Default.Public
            "entertainment" in lower || "lifestyle" in lower -> Icons.Default.AutoAwesome
            "info" in lower -> Icons.Default.Info
            else -> Icons.Default.LiveTv
        }
    }
}
