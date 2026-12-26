package com.nuvio.tv.ui.screens.home

import com.nuvio.tv.domain.model.catalogRowLegacyKey
import com.nuvio.tv.ui.theme.NuvioTheme

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.compose.ui.ExperimentalComposeUiApi
import coil3.imageLoader
import coil3.request.ImageRequest
import com.nuvio.tv.domain.model.ContinueWatchingCardStyle
import com.nuvio.tv.domain.model.FocusedPosterTrailerPlaybackTarget
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.isPlaceholder
import com.nuvio.tv.ui.util.StableList
import com.nuvio.tv.ui.util.StableMap
import com.nuvio.tv.ui.util.StableRef
import com.nuvio.tv.ui.util.dpadVerticalFastScroll
import com.nuvio.tv.ui.util.recompositionHighlighter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

@OptIn(
    ExperimentalFoundationApi::class,
    ExperimentalTvMaterial3Api::class,
    ExperimentalComposeUiApi::class,
    kotlinx.coroutines.FlowPreview::class
)
@Composable
internal fun ModernHomeRowsList(
    isVerticalRowsScrollingState: State<Boolean>,
    carouselRows: StableList<HeroCarouselRow>,
    verticalRowListState: LazyListState,
    focusedItemByRow: StableRef<MutableMap<String, Int>>,
    rowListStates: StableRef<MutableMap<String, LazyListState>>,
    loadMoreRequestedTotals: StableRef<MutableMap<String, Int>>,
    focusState: HomeScreenFocusState,
    activeRowKey: State<String?>,
    activeItemIndex: State<Int>,
    isFastScrolling: State<Boolean>,
    onFastScrollingChanged: (Boolean) -> Unit,
    contentFocusRequester: FocusRequester,
    rowsViewportHeight: Dp,
    catalogBottomPadding: Dp,
    verticalRowBringIntoViewSpec: BringIntoViewSpec,
    onRowItemFocusedInternal: (String, Int, Boolean) -> Unit,
    onNavigateToDetail: (String, String, String) -> Unit,
    onNavigateToFolderDetail: (String, String) -> Unit,
    // Fork beta.23 scroll-down extras.
    onOpenMoodCategory: (String) -> Unit = {},
    onOpenCollection: (String) -> Unit = {},
    onOpenService: (String) -> Unit = {},
    onWatchLiveEvent: (com.nuvio.tv.fork.ForkLiveItem) -> Unit = {},
    onLoadMoreCatalog: (String, String, String) -> Unit,
    onContinueWatchingClick: (ContinueWatchingItem) -> Unit,
    onContinueWatchingOptions: (ContinueWatchingItem) -> Unit,
    onRequestLazyCatalogLoad: (String) -> Unit,
    onBackdropInteraction: () -> Unit,
    onExpandedCatalogFocusKeyChange: (String?) -> Unit,
    isCatalogItemWatched: (MetaPreview) -> Boolean,
    onCatalogItemLongPress: (MetaPreview, String) -> Unit,
    onItemFocus: (MetaPreview) -> Unit,
    onPreloadAdjacentItem: (MetaPreview) -> Unit,
    enrichedCardArtStore: EnrichedCardArtStore,
    targetFocusStore: TargetFocusStore,
    onRapidHorizontalNavChange: (Boolean) -> Unit,
    trailerPreviewUrls: StableMap<String, String>,
    trailerPreviewAudioUrls: StableMap<String, String>,
    useLandscapePosters: Boolean,
    alwaysShowLandscapeClearlogo: Boolean = false,
    showLabels: Boolean,
    posterCardCornerRadius: Dp,
    focusedPosterBackdropTrailerMuted: Boolean,
    effectiveExpandEnabled: Boolean,
    effectiveAutoplayEnabled: Boolean,
    trailerPlaybackTarget: FocusedPosterTrailerPlaybackTarget,
    expandedCatalogFocusKey: State<String?>,
    expandedTrailerPreviewUrl: () -> String?,
    expandedTrailerPreviewAudioUrl: () -> String?,
    portraitCatalogCardWidth: Dp,
    portraitCatalogCardHeight: Dp,
    landscapeCatalogCardWidth: Dp,
    landscapeCatalogCardHeight: Dp,
    continueWatchingCardWidth: Dp,
    continueWatchingCardHeight: Dp,
    blurUnwatchedEpisodes: Boolean,
    useEpisodeThumbnails: Boolean,
    continueWatchingCardStyle: ContinueWatchingCardStyle,
    continueWatchingCornerRadius: Dp,
    pendingRowFocusKey: State<String?>,
    pendingRowFocusIndex: State<Int?>,
    pendingRowFocusNonce: State<Int>,
    onPendingRowFocusCleared: () -> Unit,
    onActiveRowKeyChange: (String?) -> Unit,
    onActiveItemIndexChange: (Int) -> Unit,
    lastHeroNavigationAtMs: State<Long>,
    onLastHeroNavigationAtMsChange: (Long) -> Unit,
    onHeroFocusSettleDelayChange: (Long) -> Unit,
    lastFocusedContinueWatchingIndex: State<Int>,
    onLastFocusedContinueWatchingIndexChange: (Int) -> Unit,
    focusedCatalogSelection: State<FocusedCatalogSelection?>,
    onFocusedCatalogSelectionChange: (FocusedCatalogSelection?) -> Unit,
    focusedHeroMediaNonce: State<Int>,
    onFocusedHeroMediaNonceChange: (Int) -> Unit,
    onExpansionInteractionNonceChange: (Int) -> Unit,
    blockLeftOnFirstExpandedItem: Boolean = false,
    modifier: Modifier = Modifier
) {
    // Unwrap StableRef wrappers for internal use (not passed to child composables)
    val focusedItemByRowMap = focusedItemByRow.value
    val rowListStatesMap = rowListStates.value
    val loadMoreRequestedTotalsMap = loadMoreRequestedTotals.value

    val latestOnActiveRowKeyChange = rememberUpdatedState(onActiveRowKeyChange)
    val latestOnActiveItemIndexChange = rememberUpdatedState(onActiveItemIndexChange)

    val rowFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    val stableItemFocusRequestersByRow = remember { mutableMapOf<String, StableRef<MutableMap<Int, FocusRequester>>>() }

    val density = LocalDensity.current
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val verticalPrefetchImageLoader = context.imageLoader
    val latestCarouselRowsForImagePrefetch = rememberUpdatedState(carouselRows)

    LaunchedEffect(
        verticalPrefetchImageLoader,
        verticalRowListState,
        density,
        useLandscapePosters,
        alwaysShowLandscapeClearlogo,
        portraitCatalogCardWidth,
        portraitCatalogCardHeight,
        landscapeCatalogCardWidth,
        landscapeCatalogCardHeight
    ) {
        val prefetchAheadRows = 1
        val prefetchItemsPerRow = 1
        snapshotFlow {
            verticalRowListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        }
            .distinctUntilChanged()
            .debounce(240L) // VERTICAL_PREFETCH_DEBOUNCE_MS
            .collect { lastVisibleRowIndex ->
                withContext(Dispatchers.IO) {
                    for (rowOffset in 1..prefetchAheadRows) {
                        val row = latestCarouselRowsForImagePrefetch.value.list
                            .getOrNull(lastVisibleRowIndex + rowOffset) ?: continue
                        for (i in 0 until minOf(prefetchItemsPerRow, row.items.list.size)) {
                            val item = row.items.list[i]
                            val url = item.imageUrl ?: continue
                            val metrics = item.catalogCardRequestMetrics(
                                useLandscapePosters = useLandscapePosters,
                                portraitCardWidth = portraitCatalogCardWidth,
                                portraitCardHeight = portraitCatalogCardHeight,
                                landscapeCardWidth = landscapeCatalogCardWidth,
                                landscapeCardHeight = landscapeCatalogCardHeight
                            )
                            val wPx = with(density) { metrics.width.roundToPx() }
                            val hPx = with(density) { metrics.height.roundToPx() }
                            if (wPx <= 0 || hPx <= 0) continue
                            val landscapeCustomPoster = useLandscapePosters && !alwaysShowLandscapeClearlogo &&
                                !item.metaPreview?.landscapePoster.isNullOrBlank()
                            val cacheKey = cardImageMemoryCacheKey(url, wPx, hPx, item.cardImageFallbackUrl(landscapeCustomPoster))
                            if (verticalPrefetchImageLoader.memoryCache?.get(cacheKey) != null) continue
                            verticalPrefetchImageLoader.enqueue(
                                ImageRequest.Builder(context)
                                    .data(url)
                                    .memoryCacheKey(cacheKey)
                                    .size(width = wPx, height = hPx)
                                    .scale(coil3.size.Scale.FILL)
                                    .build()
                            )
                        }
                    }
                }
            }
    }

    val latestOnRequestLazyCatalogLoad = rememberUpdatedState(onRequestLazyCatalogLoad)
    val latestCarouselRowsForLazy = rememberUpdatedState(carouselRows)
    LaunchedEffect(verticalRowListState) {
        val prefetchAheadForLazy = 2
        snapshotFlow {
            val info = verticalRowListState.layoutInfo
            val firstVisible = info.visibleItemsInfo.firstOrNull()?.index ?: -1
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            firstVisible to lastVisible
        }.collectLatest { (firstVisible, lastVisible) ->
            if (lastVisible < 0) return@collectLatest
            // Debounce: restarts on every new emission during rapid scroll.
            // Only fires when visible indices stabilize for 240ms.
            delay(240)
            val rows = latestCarouselRowsForLazy.value
            for (idx in firstVisible.coerceAtLeast(0)..(lastVisible + prefetchAheadForLazy)) {
                val row = rows.list.getOrNull(idx) ?: continue
                if (row.isLoading && row.items.list.firstOrNull()?.imageUrl.isPlaceholder()) {
                    val legacyKey = catalogRowLegacyKey(
                        row.addonId ?: continue,
                        row.apiType ?: continue,
                        row.catalogId ?: continue
                    )
                    latestOnRequestLazyCatalogLoad.value(legacyKey)
                }
            }
        }
    }

    val focusRestorerRequester = remember(activeRowKey) {
        {
            activeRowKey.value?.let { rowFocusRequesters[it] } ?: FocusRequester.Default
        }
    }

    val defaultBringIntoViewSpec = LocalBringIntoViewSpec.current

    // Only run the shared shimmer while a row on screen actually draws it.
    // Observing layoutInfo inside snapshotFlow (instead of derivedStateOf in composition)
    // avoids invalidating ModernHomeRowsList on every vertical scroll frame, and keeping a
    // permanent MutableFloatState sink avoids recomposing rows/cards when shimmer toggles.
    val needsPlaceholderShimmer = remember { mutableStateOf(false) }
    val sharedPlaceholderShimmerOffsetState = remember { mutableFloatStateOf(-1f) }
    LaunchedEffect(verticalRowListState) {
        snapshotFlow {
            val rows = latestCarouselRowsForLazy.value.list
            verticalRowListState.layoutInfo.visibleItemsInfo.any { visibleRow ->
                rows.getOrNull(visibleRow.index)?.showsPlaceholderShimmer() == true
            }
        }
            .distinctUntilChanged()
            .collect { needsPlaceholderShimmer.value = it }
    }
    SharedPlaceholderShimmerDriver(
        enabledState = needsPlaceholderShimmer,
        targetOffset = sharedPlaceholderShimmerOffsetState
    )
    val lastRapidNavRowKeyRef = remember { arrayOfNulls<String>(1) }
    val rowFadeDistancePx = with(LocalDensity.current) { 160.dp.toPx() }

    // Fork beta.23: mood tiles + dynamic collection banner slot in after
    // New This Week (else after Continue Watching/Upcoming, else first).
    val forkExtrasAfterIndex = remember(carouselRows) {
        val keys = carouselRows.list.map { it.key }
        when {
            "fork_new_this_week" in keys -> keys.indexOf("fork_new_this_week")
            MODERN_UPCOMING_ROW_KEY in keys -> keys.indexOf(MODERN_UPCOMING_ROW_KEY)
            MODERN_CONTINUE_WATCHING_ROW_KEY in keys ->
                keys.indexOf(MODERN_CONTINUE_WATCHING_ROW_KEY)
            else -> 0
        }
    }

    // Beta.24: Picked For You signals from Continue Watching genres/titles.
    val forkGenreSignals = remember(carouselRows) {
        carouselRows.list
            .firstOrNull { it.key == MODERN_CONTINUE_WATCHING_ROW_KEY }
            ?.items?.list?.flatMap { it.heroPreview.genres.list }
            .orEmpty()
    }
    val forkExcludeTitles = remember(carouselRows) {
        carouselRows.list
            .firstOrNull { it.key == MODERN_CONTINUE_WATCHING_ROW_KEY }
            ?.items?.list?.map { it.title.lowercase().trim() }?.toSet()
            .orEmpty()
    }

    CompositionLocalProvider(
        LocalBringIntoViewSpec provides verticalRowBringIntoViewSpec,
        LocalFastScrollActive provides isFastScrolling,
        LocalVerticalRowsScrolling provides isVerticalRowsScrollingState
    ) {
        LazyColumn(
            state = verticalRowListState,
            modifier = modifier
                .fillMaxWidth()
                .recompositionHighlighter()
                .height(rowsViewportHeight)
                .padding(bottom = catalogBottomPadding)
                .clipToBounds()
                .focusRequester(contentFocusRequester)
                .focusProperties {
                    onEnter = {
                        focusRestorerRequester().takeIf { it != FocusRequester.Default }?.requestFocus()
                    }
                }
                .onPreviewKeyEvent { event ->
                    val firstRowKey = carouselRows.list.firstOrNull()?.key
                    val lastRowKey = carouselRows.list.lastOrNull()?.key
                    if (event.type == KeyEventType.KeyDown &&
                        event.key == Key.DirectionUp &&
                        effectiveExpandEnabled &&
                        expandedCatalogFocusKey.value != null &&
                        activeRowKey.value == firstRowKey
                    ) return@onPreviewKeyEvent true
                    if (event.type == KeyEventType.KeyDown &&
                        event.key == Key.DirectionDown &&
                        effectiveExpandEnabled &&
                        expandedCatalogFocusKey.value != null &&
                        activeRowKey.value == lastRowKey
                    ) return@onPreviewKeyEvent true
                    val blockKey = if (layoutDirection == LayoutDirection.Rtl)
                        Key.DirectionRight else Key.DirectionLeft
                    if (blockLeftOnFirstExpandedItem &&
                        event.type == KeyEventType.KeyDown &&
                        event.key == blockKey &&
                        effectiveExpandEnabled &&
                        expandedCatalogFocusKey.value != null &&
                        activeItemIndex.value == 0
                    ) return@onPreviewKeyEvent true
                    false
                }
                .dpadVerticalFastScroll(
                    scrollableState = verticalRowListState,
                    onFastScrollingChanged = onFastScrollingChanged,
                    shouldHaltForward = {
                        val info = verticalRowListState.layoutInfo
                        val lastIdx = carouselRows.list.size - 1
                        val lastVisible = info.visibleItemsInfo.lastOrNull { it.index == lastIdx }
                        lastIdx >= 0 && lastVisible != null &&
                            lastVisible.offset + lastVisible.size <= info.viewportEndOffset
                    },
                    resolveVerticalLanding = { sign ->
                        val layoutInfo = verticalRowListState.layoutInfo
                        val visibleItems = layoutInfo.visibleItemsInfo
                        val lastIdx = carouselRows.list.size - 1
                        val viewportEnd = layoutInfo.viewportEndOffset
                        val lastRowAtBottom = lastIdx >= 0 &&
                            visibleItems.lastOrNull { it.index == lastIdx }?.let {
                                it.offset + it.size <= viewportEnd
                            } == true
                        val upwardTopRow: LazyListItemInfo? = if (sign < 0) {
                            visibleItems.firstOrNull()?.takeIf {
                                it.offset > -it.size / 2
                            }
                        } else null
                        val targetRowIndex = when {
                            lastRowAtBottom -> lastIdx
                            upwardTopRow != null -> upwardTopRow.index
                            else ->
                                visibleItems.firstOrNull { it.offset >= 0 }?.index
                                    ?: visibleItems.firstOrNull()?.index
                                    ?: verticalRowListState.firstVisibleItemIndex
                        }
                        val targetRow = carouselRows.list.getOrNull(targetRowIndex)
                        if (targetRow == null) null
                        else {
                            val savedIdx = (focusedItemByRowMap[targetRow.key] ?: 0)
                                .coerceIn(0, (targetRow.items.list.size - 1).coerceAtLeast(0))
                            latestOnActiveRowKeyChange.value(targetRow.key)
                            latestOnActiveItemIndexChange.value(savedIdx)

                            val targetItemKey = targetRow.items.list.getOrNull(savedIdx)?.key
                                ?: "${targetRow.key}_$savedIdx"
                            targetItemKey
                        }
                    },
                ),
            contentPadding = PaddingValues(bottom = rowsViewportHeight),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.xl)
        ) {
            carouselRows.list.forEachIndexed { rowIndex, row ->
              item(
                key = "${row.key}_$rowIndex",
                contentType = when {
                    row.key == MODERN_CONTINUE_WATCHING_ROW_KEY || row.key == MODERN_UPCOMING_ROW_KEY -> "modern_cw_row"
                    row.items.list.firstOrNull()?.payload is ModernPayload.CollectionFolder -> "modern_collection_row"
                    else -> "modern_catalog_row"
                }
              ) {
                val stableOnContinueWatchingOptions = remember(onContinueWatchingOptions) {
                    { item: ContinueWatchingItem -> onContinueWatchingOptions(item) }
                }
                val stableOnRowItemFocused = remember {
                    { rowKey: String, index: Int, isContinueWatchingRow: Boolean ->
                        val rowBecameActive = activeRowKey.value != rowKey
                        val itemChanged = activeItemIndex.value != index
                        
                        if (rowBecameActive || itemChanged) {
                            val now = System.currentTimeMillis()
                            val prevNavAtMs = lastHeroNavigationAtMs.value
                            val timeSinceLastHeroNav = now - prevNavAtMs
                            val isSameRowRapid = prevNavAtMs != 0L &&
                                timeSinceLastHeroNav in 1..300L &&
                                lastRapidNavRowKeyRef[0] == rowKey
                            lastRapidNavRowKeyRef[0] = rowKey
                            onHeroFocusSettleDelayChange(
                                if (prevNavAtMs != 0L &&
                                    timeSinceLastHeroNav in 1 until 130L // MODERN_HERO_RAPID_NAV_THRESHOLD_MS
                                ) 400L // MODERN_HERO_RAPID_NAV_SETTLE_MS
                                else 450L // MODERN_HERO_FOCUS_DEBOUNCE_MS
                            )
                            onLastHeroNavigationAtMsChange(now)
                            onRapidHorizontalNavChange(isSameRowRapid)
                            onActiveRowKeyChange(rowKey)
                            onActiveItemIndexChange(index)
                        }

                        // Always keep the focusedItemByRow map in sync for ALL rows
                        if (focusedItemByRowMap[rowKey] != index) {
                            focusedItemByRowMap[rowKey] = index
                        }

                        if (isContinueWatchingRow) {
                            if (lastFocusedContinueWatchingIndex.value != index) {
                                onLastFocusedContinueWatchingIndexChange(index)
                            }
                            if (focusedCatalogSelection.value != null) {
                                onFocusedCatalogSelectionChange(null)
                            }
                        }
                        onRowItemFocusedInternal(rowKey, index, isContinueWatchingRow)
                    }
                }
                val isActiveRowLambda = remember(row.key) {
                    { row.key == activeRowKey.value }
                }
                val stableOnCatalogSelectionFocused = remember {
                    { selection: FocusedCatalogSelection ->
                        val isCollectionFolder = selection.payload is ModernPayload.CollectionFolder
                        if (focusedCatalogSelection.value != selection || isCollectionFolder) {
                            onFocusedCatalogSelectionChange(selection)
                            if (isCollectionFolder) {
                                onFocusedHeroMediaNonceChange(focusedHeroMediaNonce.value + 1)
                            }
                        }
                    }
                }
                val rowBottomPx = remember { mutableFloatStateOf(Float.MAX_VALUE) }
                Box(
                    modifier = Modifier
                        .onPlaced { rowBottomPx.floatValue = it.positionInParent().y + it.size.height }
                        .graphicsLayer {
                            val visible = (rowBottomPx.floatValue / rowFadeDistancePx).coerceIn(0f, 1f)
                            alpha = visible * visible
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                ) {
                    ModernRowSection(
                        row = row,
                        isActiveRow = isActiveRowLambda,
                        rowFocusRequester = rowFocusRequesters.getOrPut(row.key) { FocusRequester() },
                        rowTitleBottom = 14.dp, // rowTitleBottom
                        defaultBringIntoViewSpec = defaultBringIntoViewSpec,
                        focusStateCatalogRowScrollIndex = focusState.catalogRowScrollStates[row.key] ?: 0,
                        focusStateCatalogRowScrollAnchor = focusState.catalogRowScrollAnchors[row.key],
                        focusedItemByRow = focusedItemByRow,
                        rowListStates = rowListStates,
                        loadMoreRequestedTotals = loadMoreRequestedTotals,
                        pendingRowFocusKey = pendingRowFocusKey,
                        pendingRowFocusIndex = pendingRowFocusIndex,
                        pendingRowFocusNonce = pendingRowFocusNonce,
                        onPendingRowFocusCleared = onPendingRowFocusCleared,
                        onRowItemFocused = stableOnRowItemFocused,
                        useLandscapePosters = useLandscapePosters,
                        alwaysShowLandscapeClearlogo = alwaysShowLandscapeClearlogo,
                        showLabels = showLabels,
                        posterCardCornerRadius = posterCardCornerRadius,
                        focusedPosterBackdropTrailerMuted = focusedPosterBackdropTrailerMuted,
                        effectiveExpandEnabled = effectiveExpandEnabled,
                        effectiveAutoplayEnabled = effectiveAutoplayEnabled,
                        trailerPlaybackTarget = trailerPlaybackTarget,
                        expandedCatalogFocusKey = expandedCatalogFocusKey,
                        expandedTrailerPreviewUrl = expandedTrailerPreviewUrl,
                        expandedTrailerPreviewAudioUrl = expandedTrailerPreviewAudioUrl,
                        portraitCatalogCardWidth = portraitCatalogCardWidth,
                        portraitCatalogCardHeight = portraitCatalogCardHeight,
                        landscapeCatalogCardWidth = landscapeCatalogCardWidth,
                        landscapeCatalogCardHeight = landscapeCatalogCardHeight,
                        continueWatchingCardWidth = continueWatchingCardWidth,
                        continueWatchingCardHeight = continueWatchingCardHeight,
                        blurUnwatchedEpisodes = blurUnwatchedEpisodes,
                        useEpisodeThumbnails = useEpisodeThumbnails,
                        continueWatchingCardStyle = continueWatchingCardStyle,
                        continueWatchingCornerRadius = continueWatchingCornerRadius,
                        onContinueWatchingClick = onContinueWatchingClick,
                        onContinueWatchingOptions = stableOnContinueWatchingOptions,
                        isCatalogItemWatched = isCatalogItemWatched,
                        onCatalogItemLongPress = onCatalogItemLongPress,
                        onItemFocus = onItemFocus,
                        onPreloadAdjacentItem = onPreloadAdjacentItem,
                        enrichedCardArtStore = enrichedCardArtStore,
                        targetFocusStore = targetFocusStore,
                        onCatalogSelectionFocused = stableOnCatalogSelectionFocused,
                        onNavigateToDetail = onNavigateToDetail,
                        onNavigateToFolderDetail = onNavigateToFolderDetail,
                        onLoadMoreCatalog = onLoadMoreCatalog,
                        onBackdropInteraction = onBackdropInteraction,
                        onExpandedCatalogFocusKeyChange = onExpandedCatalogFocusKeyChange,
                        sharedPlaceholderShimmerOffsetState = sharedPlaceholderShimmerOffsetState,
                        isVerticalRowsScrollingState = isVerticalRowsScrollingState,
                        itemFocusRequesters = stableItemFocusRequestersByRow.getOrPut(row.key) {
                            StableRef(mutableMapOf())
                        }
                    )
                }
              }
              if (rowIndex == forkExtrasAfterIndex) {
                item(key = "fork_editorial", contentType = "fork_editorial") {
                    com.nuvio.tv.fork.ForkEditorialCollections(
                        onOpenCollection = onOpenCollection,
                        onMoodClick = onOpenMoodCategory,
                        genreSignals = forkGenreSignals,
                        excludeTitles = forkExcludeTitles,
                        onPickedClick = { picked ->
                            onNavigateToDetail(
                                "tmdb:${picked.tmdbId}", "movie", ""
                            )
                        }
                    )
                }
              }
              // Beta.24: varied grouping sections interspersed between
              // catalogue rows so scrolling home feels designed, not a
              // wall of identical lists.
              val forkSection = when (rowIndex - forkExtrasAfterIndex) {
                  2 -> "top10"
                  4 -> "mood_tiles"
                  6 -> "decades"
                  8 -> "spotlight"
                  10 -> "under2h"
                  12 -> "genres"
                  14 -> "live_strip"
                  16 -> "gems"
                  else -> null
              }
              if (forkSection != null) {
                item(key = "fork_section_$forkSection", contentType = "fork_section") {
                    when (forkSection) {
                        "top10" -> com.nuvio.tv.fork.ForkTop10Row(
                            onItemClick = { picked ->
                                onNavigateToDetail("tmdb:${picked.tmdbId}", "movie", "")
                            }
                        )
                        "mood_tiles" -> com.nuvio.tv.fork.ForkMoodTilesRow(
                            onCategoryClick = { id ->
                                onOpenMoodCategory("cat:$id")
                            }
                        )
                        "decades" -> com.nuvio.tv.fork.ForkDecadeRail(
                            onDecadeClick = { decade ->
                                onOpenMoodCategory("decade:$decade")
                            }
                        )
                        "spotlight" -> com.nuvio.tv.fork.ForkServiceSpotlight(
                            onServiceClick = onOpenService,
                            onItemClick = { picked ->
                                onNavigateToDetail("tmdb:${picked.tmdbId}", "movie", "")
                            }
                        )
                        "under2h" -> com.nuvio.tv.fork.ForkPosterGroupingRow(
                            rowKey = "under2h",
                            title = "Under 2 Hours",
                            subtitle = "Great films, no time commitment",
                            onItemClick = { picked ->
                                onNavigateToDetail("tmdb:${picked.tmdbId}", "movie", "")
                            }
                        )
                        "genres" -> com.nuvio.tv.fork.ForkGenreTiles(
                            onGenreClick = { genreId ->
                                onOpenMoodCategory("genre:$genreId")
                            }
                        )
                        "live_strip" -> com.nuvio.tv.fork.ForkLiveStrip(
                            onWatchLive = onWatchLiveEvent
                        )
                        else -> com.nuvio.tv.fork.ForkPosterGroupingRow(
                            rowKey = "gems",
                            title = "Hidden Gems",
                            subtitle = "Loved by critics, missed by everyone else",
                            onItemClick = { picked ->
                                onNavigateToDetail("tmdb:${picked.tmdbId}", "movie", "")
                            }
                        )
                    }
                }
              }
            }
            // Beta.24: guarantee the grouping sections appear even when
            // there are few catalogue rows — append any not yet shown.
            val forkTailDiff = carouselRows.list.size - forkExtrasAfterIndex
            if (forkTailDiff <= 16) {
                item(key = "fork_tail_sections", contentType = "fork_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(28.dp)) {
                        if (forkTailDiff <= 2) com.nuvio.tv.fork.ForkTop10Row(
                            onItemClick = { picked ->
                                onNavigateToDetail("tmdb:${picked.tmdbId}", "movie", "")
                            }
                        )
                        if (forkTailDiff <= 4) com.nuvio.tv.fork.ForkMoodTilesRow(
                            onCategoryClick = { id -> onOpenMoodCategory("cat:$id") }
                        )
                        if (forkTailDiff <= 6) com.nuvio.tv.fork.ForkDecadeRail(
                            onDecadeClick = { decade ->
                                onOpenMoodCategory("decade:$decade")
                            }
                        )
                        if (forkTailDiff <= 8) com.nuvio.tv.fork.ForkServiceSpotlight(
                            onServiceClick = onOpenService,
                            onItemClick = { picked ->
                                onNavigateToDetail("tmdb:${picked.tmdbId}", "movie", "")
                            }
                        )
                        if (forkTailDiff <= 10) com.nuvio.tv.fork.ForkPosterGroupingRow(
                            rowKey = "under2h",
                            title = "Under 2 Hours",
                            subtitle = "Great films, no time commitment",
                            onItemClick = { picked ->
                                onNavigateToDetail("tmdb:${picked.tmdbId}", "movie", "")
                            }
                        )
                        if (forkTailDiff <= 12) com.nuvio.tv.fork.ForkGenreTiles(
                            onGenreClick = { genreId ->
                                onOpenMoodCategory("genre:$genreId")
                            }
                        )
                        if (forkTailDiff <= 14) com.nuvio.tv.fork.ForkLiveStrip(
                            onWatchLive = onWatchLiveEvent
                        )
                        com.nuvio.tv.fork.ForkPosterGroupingRow(
                            rowKey = "gems",
                            title = "Hidden Gems",
                            subtitle = "Loved by critics, missed by everyone else",
                            onItemClick = { picked ->
                                onNavigateToDetail("tmdb:${picked.tmdbId}", "movie", "")
                            }
                        )
                    }
                }
            }
        }
    }
}
