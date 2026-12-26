package com.nuvio.tv.fork

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.network.NetworkResult
import com.nuvio.tv.domain.model.Addon
import com.nuvio.tv.domain.model.CatalogDescriptor
import com.nuvio.tv.domain.model.MetaPreview
import com.nuvio.tv.domain.model.enabledAddons
import com.nuvio.tv.domain.model.requiredExtraDefaults
import com.nuvio.tv.domain.model.skipStep
import com.nuvio.tv.domain.model.supportsExtra
import com.nuvio.tv.domain.repository.AddonRepository
import com.nuvio.tv.domain.repository.CatalogRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/** Fork (beta.16): one live event or channel, normalised from an add-on catalogue item. */
data class ForkLiveItem(
    val key: String,
    val id: String,
    val apiType: String,
    val title: String,
    val homeTeam: String?,
    val awayTeam: String?,
    val description: String?,
    val posterUrl: String?,
    val backgroundUrl: String?,
    val logoUrl: String?,
    val addonName: String,
    val addonBaseUrl: String,
    val catalogName: String,
    /** Derived sport/category label, e.g. "Football". Null when nothing in the data says. */
    val category: String?,
    /** Derived league/competition label, e.g. "Premier League". Null when the data doesn't say. */
    val league: String? = null,
    /** Clock label parsed verbatim from the add-on data (e.g. "19:45"), never invented. */
    val timeLabel: String?,
    val isUpcoming: Boolean,
    /**
     * Positive evidence the event has actually started (beta.20): a start
     * time at/before now within a plausible window, a parsed match
     * minute/period, an in-progress score, or an explicit live marker on
     * the item itself. Category/catalogue wording alone never sets this —
     * upcoming fixtures in a "Live Football" catalogue were showing as
     * LIVE because everything not proven upcoming defaulted to live.
     */
    val isLive: Boolean = false,
    /** Parsed start time (epoch millis) when the add-on data gives one. */
    val startEpochMillis: Long? = null,
    val isEvent: Boolean,
    /** Score parsed from the add-on title/description (e.g. "2-1"). Null when the data has none. */
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    /**
     * Match clock / period parsed verbatim from the add-on data
     * (e.g. "67'", "Q3 04:12", "Set 2", "Lap 42/57", "HT"). Null when absent.
     */
    val periodLabel: String? = null
) {
    val eyebrow: String
        get() = listOfNotNull(league, category, catalogName.takeIf { it.isNotBlank() })
            .distinct()
            .joinToString(" · ")

    /** "2 – 1" when a score was actually parsed, else null. Never fabricated. */
    val scoreLabel: String?
        get() = if (homeScore != null && awayScore != null) "$homeScore – $awayScore" else null

    /** Catalogue/add-on source line used when no channel logo image is available. */
    val sourceLabel: String
        get() = listOf(catalogName, addonName)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")

    /**
     * Stable identity for favourite persistence: same channel/event reached
     * through a different catalogue of the same add-on still matches.
     */
    val favouriteKey: String
        get() = "$addonBaseUrl|$apiType|$id"
}

enum class ForkLivePhase {
    /** Installed add-ons not known yet, or first catalogue fetch still running with nothing to show. */
    LOADING,
    NO_ADDONS,
    NO_LIVE_CATALOGS,
    READY
}

data class LiveTvUiState(
    val phase: ForkLivePhase = ForkLivePhase.LOADING,
    val isRefreshing: Boolean = false,
    val categories: List<String> = ForkLiveDefaultCategories,
    val selectedCategory: String = FORK_LIVE_ALL,
    /** Selected league/competition within the sport; FORK_LIVE_ALL = no league filter. */
    val selectedLeague: String = FORK_LIVE_ALL,
    val liveNow: List<ForkLiveItem> = emptyList(),
    val startingSoon: List<ForkLiveItem> = emptyList(),
    /** Events with no positive live evidence and no future start time: never badged LIVE. */
    val otherEvents: List<ForkLiveItem> = emptyList(),
    val channels: List<ForkLiveItem> = emptyList(),
    /** Add-on display names that contributed at least one item. */
    val sourceNames: List<String> = emptyList(),
    /** Non-fatal: some catalogues failed while others loaded. */
    val partialError: String? = null,
    /** Fatal for this load: every selected catalogue failed. */
    val error: String? = null,
    /** Persisted favourite channel/item keys (see [ForkLiveItem.favouriteKey]). */
    val favouriteIds: Set<String> = emptySet()
) {
    fun isFavourite(item: ForkLiveItem): Boolean = item.favouriteKey in favouriteIds

    /**
     * Leagues that actually have items under the selected sport, in
     * competition order (Premier League before FA Cup, etc.). Empty when
     * the sport is All or no item carries league data — the pill row then
     * doesn't render, rather than showing dead filters.
     */
    val leagues: List<String>
        get() {
            if (selectedCategory == FORK_LIVE_ALL) return emptyList()
            val present = (liveNow + startingSoon + otherEvents + channels)
                .filter { it.category == selectedCategory }
                .mapNotNull { it.league }
                .toSet()
            return present.sortedWith(
                compareBy<String> { leagueOrder(it) }.thenBy { it }
            )
        }

    /** Hero honours sport + league filters, and only ever features a proven-live event or a channel. */
    val hero: ForkLiveItem?
        get() = filteredLiveNow.firstOrNull { it.backgroundUrl != null }
            ?: filteredLiveNow.firstOrNull()
            ?: filteredChannels.firstOrNull { it.backgroundUrl != null }
            ?: filteredChannels.firstOrNull()

    val filteredLiveNow: List<ForkLiveItem>
        get() = liveNow.filterCategoryLeague()

    val filteredStartingSoon: List<ForkLiveItem>
        get() = startingSoon.filterCategoryLeague()

    val filteredOtherEvents: List<ForkLiveItem>
        get() = otherEvents.filterCategoryLeague()

    /** Channels honour the selected pills too; favourites float to the front. */
    val filteredChannels: List<ForkLiveItem>
        get() = channels.filterCategoryLeague()
            .sortedByDescending { isFavourite(it) }

    private fun List<ForkLiveItem>.filterCategoryLeague(): List<ForkLiveItem> =
        filter { item ->
            (selectedCategory == FORK_LIVE_ALL || item.category == selectedCategory) &&
                (selectedLeague == FORK_LIVE_ALL || item.league == selectedLeague)
        }
}

const val FORK_LIVE_ALL = "All"

/**
 * The reference pill row (plus All). Always shown so the screen reads as the
 * redesign even before/without data; categories derived from real add-on
 * data that aren't in this set are appended after it. Selecting a pill with
 * no matching data shows the honest empty states, never invented fixtures.
 */
val ForkLiveDefaultCategories = listOf(
    FORK_LIVE_ALL, "Football", "NBA", "Tennis", "F1", "Boxing", "News", "Movies", "Kids"
)

/**
 * Fork (beta.16): sports-first Live TV data.
 *
 * There is no EPG/score feed in the app, so everything here comes from the
 * user's installed Stremio add-ons: catalogues of type `channel`, plus any
 * other catalogue whose name/id/type clearly says live sport/events.
 * Titles are parsed best-effort ("A vs B", clock times, ISO release times,
 * plus score/match-clock tokens like "2-1", "67'", "Q3", "Set 2" when the
 * add-on itself published them); scores, fixtures and times are never
 * fabricated — when the add-on gives none, cards show the
 * channel/catalogue name and description as-is. Favourite channels persist
 * in SharedPreferences (see toggleFavourite).
 */
@HiltViewModel
class LiveTvViewModel @Inject constructor(
    private val addonRepository: AddonRepository,
    private val catalogRepository: CatalogRepository,
    @ApplicationContext context: Context
) : ViewModel() {

    // Favourite channels persist in a tiny SharedPreferences string set —
    // no schema/DataStore needed for a set of item keys.
    private val favouritePrefs =
        context.getSharedPreferences(FAVOURITE_PREFS_NAME, Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        LiveTvUiState(
            favouriteIds = favouritePrefs
                .getStringSet(FAVOURITE_PREFS_KEY, emptySet())
                .orEmpty()
                .toSet()
        )
    )
    val uiState: StateFlow<LiveTvUiState> = _uiState.asStateFlow()

    private var loadGeneration = 0
    private var lastAddons: List<Addon> = emptyList()
    private var lastAddonsLoaded = false

    init {
        viewModelScope.launch {
            combine(
                addonRepository.getInstalledAddons(),
                addonRepository.installedAddonsLoaded
            ) { addons, loaded -> addons.enabledAddons() to loaded }
                .distinctUntilChanged { old, new ->
                    old.second == new.second && old.first.signature() == new.first.signature()
                }
                .collect { (addons, loaded) ->
                    lastAddons = addons
                    lastAddonsLoaded = loaded
                    load(addons, loaded)
                }
        }
    }

    fun selectCategory(category: String) {
        // Changing sport resets the league filter.
        _uiState.update { it.copy(selectedCategory = category, selectedLeague = FORK_LIVE_ALL) }
    }

    fun selectLeague(league: String) {
        _uiState.update { it.copy(selectedLeague = league) }
    }

    /** Toggle + persist a favourite channel/item; UI state updates immediately. */
    fun toggleFavourite(item: ForkLiveItem) {
        _uiState.update { state ->
            val updated = if (item.favouriteKey in state.favouriteIds) {
                state.favouriteIds - item.favouriteKey
            } else {
                state.favouriteIds + item.favouriteKey
            }
            favouritePrefs.edit()
                .putStringSet(FAVOURITE_PREFS_KEY, HashSet(updated))
                .apply()
            state.copy(favouriteIds = updated)
        }
    }

    fun refresh() {
        load(lastAddons, lastAddonsLoaded, isRefresh = true)
    }

    private fun load(addons: List<Addon>, addonsLoaded: Boolean, isRefresh: Boolean = false) {
        val generation = ++loadGeneration
        if (addons.isEmpty()) {
            _uiState.update {
                it.copy(
                    phase = if (addonsLoaded) ForkLivePhase.NO_ADDONS else ForkLivePhase.LOADING,
                    isRefreshing = false,
                    liveNow = emptyList(),
                    startingSoon = emptyList(),
                    otherEvents = emptyList(),
                    channels = emptyList(),
                    sourceNames = emptyList(),
                    partialError = null,
                    error = null
                )
            }
            return
        }

        val specs = selectCatalogSpecs(addons)
        if (specs.isEmpty()) {
            _uiState.update {
                it.copy(
                    phase = ForkLivePhase.NO_LIVE_CATALOGS,
                    isRefreshing = false,
                    liveNow = emptyList(),
                    startingSoon = emptyList(),
                    otherEvents = emptyList(),
                    channels = emptyList(),
                    sourceNames = emptyList(),
                    partialError = null,
                    error = null
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                // Keep existing content on screen during a refresh; only the
                // very first load (nothing to show yet) is a loading phase.
                phase = if (it.phase == ForkLivePhase.READY) ForkLivePhase.READY else ForkLivePhase.LOADING,
                isRefreshing = isRefresh || it.phase == ForkLivePhase.READY,
                error = null
            )
        }

        viewModelScope.launch {
            val semaphore = Semaphore(MAX_CONCURRENT_CATALOGS)
            val results = coroutineScope {
                specs.map { spec ->
                    async {
                        semaphore.withPermit { fetchCatalog(spec, bypassPrefetch = isRefresh) }
                    }
                }.awaitAll()
            }
            if (generation != loadGeneration) return@launch

            val failures = results.filterIsInstance<CatalogFetch.Failed>()
            val items = results.filterIsInstance<CatalogFetch.Loaded>()
                .flatMap { it.items }
                .distinctBy { "${it.apiType}:${it.id}" }

            // Only proven-started events are Live Now; future fixtures are
            // Starting Soon; events with neither go to otherEvents and are
            // never badged LIVE (beta.20 — upcoming games showed as live).
            val liveNow = items.filter { it.isEvent && it.isLive }
            val startingSoon = items.filter { it.isEvent && it.isUpcoming }
                .sortedBy { it.startEpochMillis ?: Long.MAX_VALUE }
            val otherEvents = items.filter { it.isEvent && !it.isLive && !it.isUpcoming }
            val channels = items.filter { !it.isEvent }
            val categories = deriveCategories(liveNow + startingSoon + otherEvents + channels)

            _uiState.update { current ->
                current.copy(
                    phase = ForkLivePhase.READY,
                    isRefreshing = false,
                    categories = categories,
                    selectedCategory = current.selectedCategory
                        .takeIf { it in categories } ?: FORK_LIVE_ALL,
                    selectedLeague = current.selectedLeague
                        .takeIf { league ->
                            league == FORK_LIVE_ALL || items.any { it.league == league }
                        } ?: FORK_LIVE_ALL,
                    liveNow = liveNow,
                    startingSoon = startingSoon,
                    otherEvents = otherEvents,
                    channels = channels,
                    sourceNames = items.map { it.addonName }.distinct(),
                    partialError = when {
                        failures.isEmpty() || items.isEmpty() -> null
                        else -> "${failures.size} live catalogue${if (failures.size == 1) "" else "s"} couldn't load"
                    },
                    error = if (items.isEmpty() && failures.isNotEmpty()) {
                        failures.first().message
                    } else {
                        null
                    }
                )
            }
        }
    }

    private suspend fun fetchCatalog(spec: CatalogSpec, bypassPrefetch: Boolean): CatalogFetch {
        val result = try {
            withTimeoutOrNull(CATALOG_TIMEOUT_MS) {
                catalogRepository.getCatalog(
                    addonBaseUrl = spec.addon.baseUrl,
                    addonId = spec.addon.id,
                    addonName = spec.addon.displayName,
                    catalogId = spec.catalog.id,
                    catalogName = spec.catalog.name,
                    type = spec.catalog.apiType,
                    skip = 0,
                    skipStep = spec.catalog.skipStep(),
                    extraArgs = spec.extraArgs,
                    supportsSkip = spec.catalog.supportsExtra("skip"),
                    // Live listings go stale fast: a refresh must not serve
                    // the prefetched catalogue cache.
                    bypassPrefetch = bypassPrefetch
                ).firstOrNull { it !is NetworkResult.Loading }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return CatalogFetch.Failed(e.message ?: "Couldn't load ${spec.catalog.name}")
        }
        return when (result) {
            is NetworkResult.Success -> CatalogFetch.Loaded(
                result.data.items.map { item -> item.toForkLiveItem(spec) }
            )
            is NetworkResult.Error -> CatalogFetch.Failed(result.message)
            else -> CatalogFetch.Failed("Timed out loading ${spec.catalog.name}")
        }
    }

    private fun MetaPreview.toForkLiveItem(spec: CatalogSpec): ForkLiveItem {
        val rawTitle = name.trim().ifBlank { spec.catalog.name }
        val timeLabel = parseTimeLabel(rawTitle)
            ?: parseTimeLabel(description)
            ?: parseTimeLabel(releaseInfo)
            ?: releasedInstant()?.let { TIME_FORMAT.format(it.atZone(ZoneId.systemDefault())) }
        // Score/minute are parsed best-effort from what the add-on itself
        // published; upcoming fixtures don't get a live score/clock.
        val scorePeriod = parseScorePeriod(rawTitle, description, releaseInfo)
        val cleanedTitle = cleanLiveTitle(stripLeadingTimeTag(rawTitle), scorePeriod)
        val versus = parseVersus(cleanedTitle, scorePeriod)
            ?: parseScoreVersus(cleanedTitle, scorePeriod)
        val displayTitle = if (versus != null) {
            "${versus.first} vs ${versus.second}"
        } else {
            cleanedTitle
        }
        val catalogIsUpcoming = UPCOMING_HINT.containsMatchIn(spec.catalog.name) ||
            UPCOMING_HINT.containsMatchIn(spec.catalog.id)
        val catalogIsEvent = EVENT_HINT.containsMatchIn(spec.catalog.name) ||
            EVENT_HINT.containsMatchIn(spec.catalog.id) ||
            EVENT_HINT.containsMatchIn(spec.catalog.apiType)
        val isEvent = versus != null || catalogIsEvent || catalogIsUpcoming
        // ── Live vs upcoming (beta.20) ──────────────────────────────────
        // Before: isUpcoming only when the catalogue name said so or the
        // ISO `released` instant was future; everything else event-shaped
        // defaulted into Live Now with a LIVE badge — so tonight's 20:00
        // fixture in a "Live Football" catalogue showed as live at noon.
        // Now: parse a start time from every field the add-on gives
        // (ISO released, date+clock or bare clock in title/description/
        // releaseInfo) and require positive evidence for LIVE.
        val now = Instant.now()
        val startAt = releasedInstant()
            ?: parseStartInstant(rawTitle, description, releaseInfo, now)
        val finished = scorePeriod.periodLabel == "FT"
        val explicitLive = EXPLICIT_LIVE.containsMatchIn(rawTitle) ||
            EXPLICIT_LIVE.containsMatchIn(description.orEmpty())
        val inProgressEvidence = !finished && (
            scorePeriod.periodLabel != null ||
                (scorePeriod.homeScore != null && scorePeriod.awayScore != null)
            )
        val futureStart = startAt != null &&
            startAt.isAfter(now.plusSeconds(UPCOMING_GRACE_SECONDS))
        val startedRecently = startAt != null && !futureStart &&
            startAt.isAfter(now.minusSeconds(STARTED_WINDOW_SECONDS))
        // A future start time beats a "live" word in prose ("live coverage
        // from 19:00"); only a running clock/score overrides it.
        val isUpcoming = isEvent && !inProgressEvidence &&
            (futureStart || (catalogIsUpcoming && !startedRecently && !explicitLive))
        val isLive = isEvent && !isUpcoming && !finished &&
            (inProgressEvidence || startedRecently || (explicitLive && !futureStart))
        val category = spec.forcedCategory ?: deriveCategory(
            genres = genres,
            catalogName = spec.catalog.name,
            title = displayTitle,
            description = description
        )
        val league = deriveLeague(
            genres = genres,
            catalogName = spec.catalog.name,
            title = rawTitle,
            description = description,
            releaseInfo = releaseInfo
        )
        return ForkLiveItem(
            key = "${spec.addon.id}:${spec.catalog.apiType}:${spec.catalog.id}:$apiType:$id",
            id = id,
            apiType = apiType,
            title = displayTitle,
            homeTeam = versus?.first,
            awayTeam = versus?.second,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            posterUrl = poster,
            backgroundUrl = background ?: landscapePoster,
            logoUrl = logo,
            addonName = spec.addon.displayName,
            addonBaseUrl = spec.addon.baseUrl,
            catalogName = spec.catalog.name,
            category = category,
            league = league,
            timeLabel = timeLabel,
            isUpcoming = isUpcoming,
            isLive = isLive,
            startEpochMillis = startAt?.toEpochMilli(),
            isEvent = isEvent,
            homeScore = if (isUpcoming) null else scorePeriod.homeScore,
            awayScore = if (isUpcoming) null else scorePeriod.awayScore,
            periodLabel = if (isUpcoming) null else scorePeriod.periodLabel
        )
    }

    private fun MetaPreview.releasedInstant(): Instant? {
        val raw = released?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { Instant.parse(raw) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(raw).toInstant() }.getOrNull()
    }

    private sealed interface CatalogFetch {
        data class Loaded(val items: List<ForkLiveItem>) : CatalogFetch
        data class Failed(val message: String) : CatalogFetch
    }

    private data class CatalogSpec(
        val addon: Addon,
        val catalog: CatalogDescriptor,
        val extraArgs: Map<String, String>,
        val forcedCategory: String?
    )

    private fun selectCatalogSpecs(addons: List<Addon>): List<CatalogSpec> {
        val specs = mutableListOf<CatalogSpec>()
        for (addon in addons) {
            for (catalog in addon.catalogs) {
                if (!isLiveCatalog(catalog)) continue
                if (catalog.isSearchOnlyCatalog()) continue
                val defaults = catalog.requiredExtraDefaults()
                val genreExtra = catalog.extra.firstOrNull {
                    it.name.trim().equals("genre", ignoreCase = true)
                }
                val genreOptions = genreExtra?.options.orEmpty()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                val genreRequiredWithoutDefault = genreExtra?.isRequired == true &&
                    defaults.keys.none { it.equals("genre", ignoreCase = true) }
                when {
                    genreRequiredWithoutDefault && genreOptions.isNotEmpty() -> {
                        // The catalogue only answers per-genre: fetch each declared
                        // genre (capped) and tag its items with that category.
                        genreOptions.take(MAX_GENRE_FETCHES).forEach { option ->
                            specs += CatalogSpec(
                                addon = addon,
                                catalog = catalog,
                                extraArgs = defaults + ("genre" to option),
                                forcedCategory = normaliseCategory(option)
                            )
                        }
                    }
                    catalog.hasRequiredExtraWithoutDefault() -> Unit // can't request it unconfigured
                    else -> specs += CatalogSpec(
                        addon = addon,
                        catalog = catalog,
                        extraArgs = defaults,
                        forcedCategory = null
                    )
                }
            }
        }
        // Event catalogues first so the hero/Live Now win dedupe over plain channels.
        return specs
            .sortedByDescending { spec ->
                val name = "${spec.catalog.name} ${spec.catalog.id}"
                when {
                    EVENT_HINT.containsMatchIn(name) -> 2
                    spec.catalog.apiType.equals("channel", ignoreCase = true) -> 1
                    else -> 0
                }
            }
            .take(MAX_CATALOG_FETCHES)
    }

    private fun isLiveCatalog(catalog: CatalogDescriptor): Boolean {
        val apiType = catalog.apiType.lowercase(Locale.ROOT)
        if (apiType == "channel") return true
        val haystack = "${catalog.name} ${catalog.id} $apiType"
        val isVodType = apiType == "movie" || apiType == "series" || apiType == "tv"
        // Strong live/event wording counts even on a VOD type (some add-ons
        // publish fixtures as "movie"); weak "sport" wording does not, so a
        // "Sports Movies" catalogue stays out.
        if (STRONG_EVENT_HINT.containsMatchIn(haystack)) return true
        if (isVodType) return false
        return EVENT_HINT.containsMatchIn(haystack) || CHANNEL_HINT.containsMatchIn(haystack)
    }

    private fun deriveCategories(items: List<ForkLiveItem>): List<String> {
        val present = items.mapNotNull { it.category }
        if (present.isEmpty()) return ForkLiveDefaultCategories
        val counts = present.groupingBy { it }.eachCount()
        // Reference pills first (stable layout), then any other real
        // categories the add-ons actually publish, busiest first.
        val extras = counts.keys
            .filter { it !in ForkLiveDefaultCategories }
            .sortedWith(
                compareBy<String> { categoryOrder(it) }
                    .thenByDescending { counts[it] ?: 0 }
                    .thenBy { it }
            )
        return (ForkLiveDefaultCategories + extras).take(MAX_CATEGORY_PILLS)
    }

    private fun List<Addon>.signature(): String =
        joinToString("|") { addon ->
            addon.id + "@" + addon.baseUrl + ":" +
                addon.catalogs.joinToString(",") { "${it.apiType}/${it.id}" }
        }

    private companion object {
        const val MAX_CATALOG_FETCHES = 24
        const val MAX_GENRE_FETCHES = 8
        const val MAX_CONCURRENT_CATALOGS = 6
        const val MAX_CATEGORY_PILLS = 16
        const val FAVOURITE_PREFS_NAME = "fork_live_tv"
        const val FAVOURITE_PREFS_KEY = "favourite_channel_ids"
        const val CATALOG_TIMEOUT_MS = 20_000L
        const val UPCOMING_GRACE_SECONDS = 2 * 60L
        // A start time this far in the past still counts as "started"
        // (longest events: cricket/golf days aside, 6h covers extra time).
        const val STARTED_WINDOW_SECONDS = 6 * 60 * 60L
        val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}

// ── Title/category parsing (best-effort, never invents data) ─────────────────

private val STRONG_EVENT_HINT = Regex(
    """\b(live|events?|match(es)?|fixtures?|upcoming|kick[-\s]?off)\b""",
    RegexOption.IGNORE_CASE
)
private val EVENT_HINT = Regex(
    """\b(live|sport(s|ing)?|events?|match(es)?|fixtures?|upcoming|schedule|football|soccer|tennis|cricket|rugby|basketball|nba|golf|boxing|mma|ufc|darts|snooker|hockey|baseball|nfl|motorsport|racing|formula\s?1|f1)\b""",
    RegexOption.IGNORE_CASE
)
private val CHANNEL_HINT = Regex(
    """\b(channels?|iptv|live\s?tv|epg|tv\s?guide|news|kids|children|movies?|documentary|music)\b""",
    RegexOption.IGNORE_CASE
)
private val UPCOMING_HINT = Regex(
    """\b(upcoming|starting\s?soon|fixtures?|schedule|next\s?up)\b""",
    RegexOption.IGNORE_CASE
)
private val VERSUS = Regex("""\s+(?:vs\.?|versus|@)\s+""", RegexOption.IGNORE_CASE)
private val CLOCK_TIME = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)\b""")
private val LEADING_TIME_TAG = Regex("""^\s*[\[(]?\s*([01]?\d|2[0-3]):([0-5]\d)\s*[\])]?\s*[-–—:]?\s+""")

private fun parseVersus(title: String, scorePeriod: ParsedScorePeriod): Pair<String, String>? {
    val match = VERSUS.find(title) ?: return null
    var home = title.substring(0, match.range.first).trim(' ', '-', '–', '—', ':')
    var away = title.substring(match.range.last + 1).trim()
    // "Premier League: Arsenal vs Chelsea | Sky Sports" — keep the teams only;
    // league/channel still show in the eyebrow/footer.
    if (": " in home) home = home.substringAfterLast(": ").trim()
    if (" | " in away) away = away.substringBefore(" | ").trim()
    // "Arsenal 2 vs 1 Chelsea": the numbers are the parsed score, not the names.
    home = stripTrailingScore(home, scorePeriod.homeScore)
    away = stripLeadingScore(away, scorePeriod.awayScore)
    if (home.isEmpty() || away.isEmpty()) return null
    // Guard against prose ("Man vs Food" is a show, but on a live catalogue it
    // still reads fine as a two-sided card; only reject very long sides).
    if (home.length > 48 || away.length > 64) return null
    return home to away
}

/** "Arsenal 2-1 Chelsea" with no "vs": split on the parsed score itself. */
private fun parseScoreVersus(title: String, scorePeriod: ParsedScorePeriod): Pair<String, String>? {
    if (scorePeriod.homeScore == null || scorePeriod.awayScore == null) return null
    val match = SCORE_VERSUS.find(title) ?: return null
    val home = match.groupValues[1].trim(' ', '-', '–', '—', ':')
    var away = match.groupValues[2].trim()
    if (" | " in away) away = away.substringBefore(" | ").trim()
    if (home.isEmpty() || away.isEmpty()) return null
    if (home.last().isDigit() || away.first().isDigit()) return null
    if (CLOCK_TIME.containsMatchIn(home) || CLOCK_TIME.containsMatchIn(away)) return null
    if (home.contains("channel", ignoreCase = true)) return null
    if (home.length > 48 || away.length > 64) return null
    return home to away
}

private fun stripTrailingScore(side: String, score: Int?): String {
    if (score == null) return side
    val match = TRAILING_NUMBER.find(side) ?: return side
    return if (match.groupValues[1].toIntOrNull() == score) {
        side.substring(0, match.range.first).trim()
    } else {
        side
    }
}

private fun stripLeadingScore(side: String, score: Int?): String {
    if (score == null) return side
    val match = LEADING_NUMBER.find(side) ?: return side
    return if (match.groupValues[1].toIntOrNull() == score) {
        side.substring(match.range.last + 1).trim()
    } else {
        side
    }
}

private val TRAILING_NUMBER = Regex("""\s(\d{1,3})$""")
private val LEADING_NUMBER = Regex("""^(\d{1,3})\s""")
private val SCORE_VERSUS = Regex("""^(.{2,48}?)\s+\d{1,3}\s*[-–—]\s*\d{1,3}\s+(.{2,64})$""")

private fun parseTimeLabel(text: String?): String? {
    if (text.isNullOrBlank()) return null
    val match = CLOCK_TIME.find(text) ?: return null
    val hour = match.groupValues[1].padStart(2, '0')
    return "$hour:${match.groupValues[2]}"
}

private fun stripLeadingTimeTag(title: String): String =
    LEADING_TIME_TAG.replace(title, "").trim().ifBlank { title }

// ── Score / match-clock parsing (only what the add-on actually published) ────

private data class ParsedScorePeriod(
    val homeScore: Int? = null,
    val awayScore: Int? = null,
    val periodLabel: String? = null
)

private val SCORE_PREFIX_NOISE = listOf("season", "episode", "part", "volume", "chapter", "series")
private val DASH_SCORE = Regex("""(?<!\d)(\d{1,3})\s*[-–—]\s*(\d{1,3})(?!\d)""")
private val COLON_SCORE = Regex("""(?<!\d)(\d{1,3}):(\d{1,3})(?!\d)""")
private val QUARTER = Regex("""\bQ([1-4])\b(?:\s*[-–·]?\s*(\d{1,2}:\d{2}))?""", RegexOption.IGNORE_CASE)
private val SET_LABEL = Regex("""\bSet\s*(\d)\b""", RegexOption.IGNORE_CASE)
private val LAP_LABEL = Regex("""\bLap\s*(\d{1,3})(?:\s*/\s*(\d{1,3}))?""", RegexOption.IGNORE_CASE)
private val ROUND_LABEL = Regex("""\bRound\s*(\d{1,2})\b""", RegexOption.IGNORE_CASE)
private val HOLE_LABEL = Regex("""\bHole\s*(\d{1,2})\b""", RegexOption.IGNORE_CASE)
private val MINUTE_MARK = Regex("""(?<!\d)(\d{1,3})(?:\+(\d{1,2}))?\s*['’]""")
private val MINUTE_WORD = Regex("""(?<!\d)(\d{1,3})\s*(?:min|mins|minute|minutes)\b""", RegexOption.IGNORE_CASE)
private val HALF_LABEL = Regex("""\b(1st|2nd|first|second)\s+half\b""", RegexOption.IGNORE_CASE)
private val HT_FT = Regex("""\b(HT|FT|ET)\b""")
private val HALF_TIME = Regex("""\bhalf[-\s]?time\b""", RegexOption.IGNORE_CASE)
private val FULL_TIME = Regex("""\bfull[-\s]?time\b""", RegexOption.IGNORE_CASE)

/**
 * Best-effort score + clock from title, then description, then releaseInfo.
 * Guards: clock times ("19:45") are never a colon score, season/date ranges
 * and formation chains ("4-2-3-1") are never a dash score, and a bare
 * "90 min" only counts as a match minute when a score was also parsed
 * (otherwise it's probably a runtime).
 */
private fun parseScorePeriod(
    title: String,
    description: String?,
    releaseInfo: String?
): ParsedScorePeriod {
    val texts = listOfNotNull(title, description, releaseInfo)
    var homeScore: Int? = null
    var awayScore: Int? = null
    for (text in texts) {
        val score = findScore(text) ?: continue
        homeScore = score.first
        awayScore = score.second
        break
    }
    var period: String? = null
    for ((index, text) in texts.withIndex()) {
        period = findPeriod(text, allowMinuteWord = index == 0 && homeScore != null)
        if (period != null) break
    }
    return ParsedScorePeriod(homeScore, awayScore, period)
}

private fun findScore(text: String): Pair<Int, Int>? {
    for (match in DASH_SCORE.findAll(text)) {
        val home = match.groupValues[1].toIntOrNull() ?: continue
        val away = match.groupValues[2].toIntOrNull() ?: continue
        if (home > 200 || away > 200) continue
        if (home == 24 && away == 7) continue // "24-7" news branding, not a score
        // Formation/date chain ("4-2-3-1", "2025-26-01"): a dash either side
        // means this pair is part of a longer sequence, not a score.
        val before = text.getOrNull(match.range.first - 1)
        val after = text.getOrNull(match.range.last + 1)
        if (before == '-' || before == '–' || after == '-' || after == '–') continue
        // "Season 2-1", "Episode 3-4": numbering, not a score.
        val prefix = text.substring(0, match.range.first).trimEnd().lowercase(Locale.ROOT)
        if (SCORE_PREFIX_NOISE.any { prefix.endsWith(it) }) continue
        return home to away
    }
    for (match in COLON_SCORE.findAll(text)) {
        val home = match.groupValues[1].toIntOrNull() ?: continue
        val away = match.groupValues[2].toIntOrNull() ?: continue
        if (home > 200 || away > 200) continue
        // Anything that could be a clock time is a clock time ("98:92" can't
        // be one, so basketball-style colon scores still parse).
        if (home <= 23 && away <= 59) continue
        if (text.getOrNull(match.range.last + 1) == ':') continue
        return home to away
    }
    // "Arsenal 2 vs 1 Chelsea": score split around the versus.
    VERSUS_SCORE.find(text)?.let { match ->
        val home = match.groupValues[1].toIntOrNull() ?: return@let
        val away = match.groupValues[2].toIntOrNull() ?: return@let
        if (home <= 200 && away <= 200) return home to away
    }
    return null
}

private val VERSUS_SCORE = Regex("""(?<!\d)(\d{1,3})\s+(?:vs\.?|versus)\s+(\d{1,3})(?!\d)""", RegexOption.IGNORE_CASE)

private fun findPeriod(text: String, allowMinuteWord: Boolean): String? {
    QUARTER.find(text)?.let { match ->
        val clock = match.groupValues[2].takeIf { it.isNotEmpty() }
        return if (clock != null) "Q${match.groupValues[1]} $clock" else "Q${match.groupValues[1]}"
    }
    SET_LABEL.find(text)?.let { return "Set ${it.groupValues[1]}" }
    LAP_LABEL.find(text)?.let { match ->
        val total = match.groupValues[2].takeIf { it.isNotEmpty() }
        return if (total != null) "Lap ${match.groupValues[1]}/$total" else "Lap ${match.groupValues[1]}"
    }
    ROUND_LABEL.find(text)?.let { return "Round ${it.groupValues[1]}" }
    HOLE_LABEL.find(text)?.let { return "Hole ${it.groupValues[1]}" }
    MINUTE_MARK.find(text)?.let { match ->
        val minute = match.groupValues[1].toIntOrNull() ?: return@let
        if (minute in 1..130) {
            val stoppage = match.groupValues[2].takeIf { it.isNotEmpty() }
            return if (stoppage != null) "$minute+$stoppage'" else "$minute'"
        }
    }
    if (allowMinuteWord) {
        MINUTE_WORD.find(text)?.let { match ->
            val minute = match.groupValues[1].toIntOrNull() ?: return@let
            if (minute in 1..130) return "$minute'"
        }
    }
    HALF_LABEL.find(text)?.let { match ->
        val which = when (match.groupValues[1].lowercase(Locale.ROOT)) {
            "1st", "first" -> "1st"
            else -> "2nd"
        }
        return "$which half"
    }
    if (HALF_TIME.containsMatchIn(text)) return "HT"
    if (FULL_TIME.containsMatchIn(text)) return "FT"
    HT_FT.find(text)?.let { return it.groupValues[1] }
    return null
}

private val BRACKET_TAG = Regex("""[\[(]([^\])]{1,40})[\])]""")
private val BRACKET_NOISE = Regex(
    """(\d{1,3}\s*[-–—:]\s*\d{1,3}|\d{1,3}\s*['’]|\b(live|hd|fhd|uhd|4k|1080p|720p)\b)""",
    RegexOption.IGNORE_CASE
)
private val TRAILING_SCORE = Regex("""\s*[-–—|·]?\s*\d{1,3}\s*[-–—]\s*\d{1,3}\s*$""")
private val TRAILING_MINUTE = Regex("""\s*[-–—|·]?\s*\d{1,3}(?:\+\d{1,2})?\s*['’]\s*$""")
private val TRAILING_PERIOD = Regex(
    """\s*[-–—|·]?\s*(Q[1-4]|Set\s*\d|Lap\s*\d+(?:\s*/\s*\d+)?|Round\s*\d+|HT|FT)\s*$""",
    RegexOption.IGNORE_CASE
)

/**
 * Strip score/clock/quality tags the add-on baked into the title
 * ("[LIVE] Arsenal vs Chelsea [2-1] 67'") so the hero/card title is clean;
 * the parsed values are shown in their own pills instead. Only strips a
 * trailing score/minute when one was actually parsed, so channel names
 * like "Sky Sports 1" or "Channel 4-5" survive untouched.
 */
private fun cleanLiveTitle(title: String, scorePeriod: ParsedScorePeriod): String {
    var cleaned = BRACKET_TAG.replace(title) { match ->
        if (BRACKET_NOISE.containsMatchIn(match.groupValues[1])) "" else match.value
    }
    if (scorePeriod.homeScore != null) cleaned = TRAILING_SCORE.replace(cleaned, "")
    if (scorePeriod.periodLabel?.contains('\'') == true) {
        cleaned = TRAILING_MINUTE.replace(cleaned, "")
    }
    if (scorePeriod.periodLabel != null) cleaned = TRAILING_PERIOD.replace(cleaned, "")
    cleaned = cleaned.replace(Regex("""\s{2,}"""), " ").trim(' ', '-', '–', '—', '|', '·', ':')
    return cleaned.ifBlank { title }
}

private data class CategoryRule(val label: String, val keywords: List<String>)

/**
 * Order matters: American football before football, F1 before generic
 * motorsport, NBA before generic basketball, Boxing before MMA, Kids
 * before Movies — so pill labels only claim what the data actually says
 * (a EuroLeague game is "Basketball", not "NBA"; MotoGP is "Motorsport",
 * not "F1").
 */
private val CATEGORY_RULES = listOf(
    CategoryRule("NFL", listOf("nfl", "american football", "super bowl")),
    CategoryRule("Football", listOf("football", "soccer", "premier league", "champions league", "europa league", "la liga", "serie a", "bundesliga", "ligue 1", "fa cup", "world cup")),
    CategoryRule("F1", listOf("formula 1", "formula one", "f1", "grand prix")),
    CategoryRule("Motorsport", listOf("motogp", "motorsport", "nascar", "indycar", "rally", "racing", "superbike")),
    CategoryRule("Tennis", listOf("tennis", "wimbledon", "atp", "wta", "roland garros", "us open tennis")),
    CategoryRule("NBA", listOf("nba")),
    CategoryRule("Basketball", listOf("basketball", "euroleague")),
    CategoryRule("Cricket", listOf("cricket", "ashes", "ipl", "test match")),
    CategoryRule("Rugby", listOf("rugby", "six nations", "premiership rugby")),
    CategoryRule("Golf", listOf("golf", "pga", "ryder cup", "the masters")),
    CategoryRule("Boxing", listOf("boxing")),
    CategoryRule("MMA", listOf("mma", "ufc", "fight night")),
    CategoryRule("Baseball", listOf("baseball", "mlb")),
    CategoryRule("Hockey", listOf("ice hockey", "nhl", "hockey")),
    CategoryRule("Darts", listOf("darts")),
    CategoryRule("Snooker", listOf("snooker")),
    CategoryRule("Cycling", listOf("cycling", "tour de france")),
    CategoryRule("Athletics", listOf("athletics", "olympics", "olympic")),
    CategoryRule("Volleyball", listOf("volleyball")),
    CategoryRule("News", listOf("news", "cnn", "bbc news", "sky news", "al jazeera", "euronews", "bloomberg")),
    CategoryRule("Kids", listOf("kids", "children", "cartoon", "cartoons", "cbeebies", "cbbc", "nickelodeon", "disney junior", "baby tv")),
    CategoryRule("Movies", listOf("movies", "movie", "cinema", "films", "film", "sky cinema")),
    CategoryRule("Documentary", listOf("documentary", "documentaries", "national geographic", "nat geo", "discovery", "history channel")),
    CategoryRule("Music", listOf("music", "mtv", "vh1")),
    CategoryRule("Comedy", listOf("comedy")),
    CategoryRule("Drama", listOf("drama")),
    CategoryRule("Entertainment", listOf("entertainment", "lifestyle", "reality", "food network", "travel channel"))
)

private fun categoryOrder(label: String): Int =
    CATEGORY_RULES.indexOfFirst { it.label == label }.takeIf { it >= 0 } ?: CATEGORY_RULES.size

private fun String.matchesKeyword(keyword: String): Boolean =
    Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(this)

private fun normaliseCategory(raw: String): String {
    val lower = raw.lowercase(Locale.ROOT)
    CATEGORY_RULES.firstOrNull { rule -> rule.keywords.any { lower.matchesKeyword(it) } }
        ?.let { return it.label }
    return raw.trim().replaceFirstChar { it.titlecase(Locale.ROOT) }
}

private fun deriveCategory(
    genres: List<String>,
    catalogName: String,
    title: String,
    description: String?
): String? {
    // Declared genres first (most authoritative), then catalogue name, then title.
    for (genre in genres) {
        val lower = genre.lowercase(Locale.ROOT)
        CATEGORY_RULES.firstOrNull { rule -> rule.keywords.any { lower.matchesKeyword(it) } }
            ?.let { return it.label }
    }
    val haystacks = listOf(catalogName, title, description.orEmpty())
    for (haystack in haystacks) {
        val lower = haystack.lowercase(Locale.ROOT)
        CATEGORY_RULES.firstOrNull { rule ->
            rule.keywords.any { keyword -> lower.matchesKeyword(keyword) }
        }?.let { return it.label }
    }
    // A declared genre that isn't a known sport is still a real category.
    return genres.firstOrNull { it.isNotBlank() }?.let { normaliseCategory(it) }
}

// ── Start-time parsing (beta.20 live-vs-upcoming) ───────────────────────────

/**
 * Explicit in-progress markers on the item itself. Deliberately narrow:
 * a bare "live" in prose ("live coverage from 19:00") or in the catalogue
 * name ("Live Football") is NOT evidence an event has started.
 */
private val EXPLICIT_LIVE = Regex(
    """(\[\s*live\s*]|\(\s*live\s*\)|^\s*live\s*[:\-–—]|\blive now\b|\bin progress\b|\bcurrently playing\b|\bnow playing\b)""",
    RegexOption.IGNORE_CASE
)

private val ISO_DATE = Regex("""\b(\d{4})-(\d{2})-(\d{2})\b""")
private val DAY_MONTH = Regex(
    """\b(\d{1,2})(?:st|nd|rd|th)?\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\b""",
    RegexOption.IGNORE_CASE
)
private val MONTH_DAY = Regex(
    """\b(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\s+(\d{1,2})(?:st|nd|rd|th)?\b""",
    RegexOption.IGNORE_CASE
)
private val MONTHS = listOf(
    "jan", "feb", "mar", "apr", "may", "jun",
    "jul", "aug", "sep", "oct", "nov", "dec"
)

/**
 * Best-effort event start from title/description/releaseInfo: an explicit
 * date (ISO, "26 Dec", "Dec 26", today/tomorrow) plus a clock time, or a
 * bare clock time interpreted as today — rolled to tomorrow when it is
 * more than 6h in the past (a 01:00 fixture listed at 20:00 is tonight's
 * late game, not this morning's). Null when the data gives no time at
 * all; callers must not assume live in that case.
 */
private fun parseStartInstant(
    title: String,
    description: String?,
    releaseInfo: String?,
    now: Instant
): Instant? {
    val zone = ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    for (text in listOfNotNull(title, description, releaseInfo)) {
        val clock = CLOCK_TIME.find(text) ?: continue
        val hour = clock.groupValues[1].toIntOrNull() ?: continue
        val minute = clock.groupValues[2].toIntOrNull() ?: continue
        val explicitDate = parseExplicitDate(text, today)
        val date = explicitDate ?: today
        var start = date.atTime(hour, minute).atZone(zone).toInstant()
        if (explicitDate == null &&
            start.isBefore(now.minusSeconds(6 * 60 * 60L))
        ) {
            start = date.plusDays(1).atTime(hour, minute).atZone(zone).toInstant()
        }
        return start
    }
    // Date with no clock: a future date is still an upcoming fixture.
    for (text in listOfNotNull(title, description, releaseInfo)) {
        val date = parseExplicitDate(text, today) ?: continue
        if (date.isAfter(today)) {
            return date.atStartOfDay(zone).toInstant()
        }
    }
    return null
}

private fun parseExplicitDate(text: String, today: java.time.LocalDate): java.time.LocalDate? {
    val lower = text.lowercase(Locale.ROOT)
    if (Regex("""\btomorrow\b""").containsMatchIn(lower)) return today.plusDays(1)
    ISO_DATE.find(text)?.let { match ->
        return runCatching {
            java.time.LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt()
            )
        }.getOrNull()
    }
    DAY_MONTH.find(text)?.let { match ->
        return dateInSeason(
            day = match.groupValues[1].toIntOrNull() ?: return@let,
            month = MONTHS.indexOf(match.groupValues[2].lowercase(Locale.ROOT)) + 1,
            today = today
        )
    }
    MONTH_DAY.find(text)?.let { match ->
        return dateInSeason(
            day = match.groupValues[2].toIntOrNull() ?: return@let,
            month = MONTHS.indexOf(match.groupValues[1].lowercase(Locale.ROOT)) + 1,
            today = today
        )
    }
    if (Regex("""\btoday\b""").containsMatchIn(lower)) return today
    return null
}

/** Yearless date: this year, unless that lands >6 months ago (next season's fixture). */
private fun dateInSeason(day: Int, month: Int, today: java.time.LocalDate): java.time.LocalDate? {
    if (month !in 1..12) return null
    val thisYear = runCatching { java.time.LocalDate.of(today.year, month, day) }
        .getOrNull() ?: return null
    return if (thisYear.isBefore(today.minusMonths(6))) {
        thisYear.plusYears(1)
    } else {
        thisYear
    }
}

// ── League/competition derivation (beta.20 league filter row) ───────────────

private data class LeagueRule(val label: String, val keywords: List<String>)

/**
 * Competitions recognised in add-on data, in display order. Only leagues
 * with actual items become pills — this list never renders dead filters.
 * Longer/more specific names first where they overlap ("Champions League"
 * before generic "League" style names, "EFL Championship" before "FA Cup"
 * is unnecessary but "Scottish Premiership" must beat "Premiership").
 */
private val LEAGUE_RULES = listOf(
    LeagueRule("IPL", listOf("ipl", "indian premier league")),
    LeagueRule("Premier League", listOf("premier league", "epl")),
    LeagueRule("Champions League", listOf("champions league", "ucl")),
    LeagueRule("Europa League", listOf("europa league", "uel")),
    LeagueRule("Conference League", listOf("conference league", "uecl")),
    LeagueRule("La Liga", listOf("la liga", "laliga")),
    LeagueRule("Serie A", listOf("serie a")),
    LeagueRule("Bundesliga", listOf("bundesliga")),
    LeagueRule("Ligue 1", listOf("ligue 1")),
    LeagueRule("FA Cup", listOf("fa cup")),
    LeagueRule("EFL Championship", listOf("efl championship")),
    LeagueRule("Scottish Premiership", listOf("scottish premiership")),
    LeagueRule("Eredivisie", listOf("eredivisie")),
    LeagueRule("Primeira Liga", listOf("primeira liga")),
    LeagueRule("MLS", listOf("mls", "major league soccer")),
    LeagueRule("World Cup", listOf("world cup")),
    LeagueRule("Euro 2028", listOf("euro 2028", "european championship")),
    LeagueRule("NBA", listOf("nba")),
    LeagueRule("EuroLeague", listOf("euroleague")),
    LeagueRule("NFL", listOf("nfl")),
    LeagueRule("MLB", listOf("mlb")),
    LeagueRule("NHL", listOf("nhl")),
    LeagueRule("Formula 1", listOf("formula 1", "formula one", "f1")),
    LeagueRule("MotoGP", listOf("motogp")),
    LeagueRule("ATP", listOf("atp")),
    LeagueRule("WTA", listOf("wta")),
    LeagueRule("Wimbledon", listOf("wimbledon")),
    LeagueRule("Roland Garros", listOf("roland garros", "french open")),
    LeagueRule("US Open", listOf("us open")),
    LeagueRule("Australian Open", listOf("australian open")),
    LeagueRule("UFC", listOf("ufc")),
    LeagueRule("Six Nations", listOf("six nations")),
    LeagueRule("PGA Tour", listOf("pga tour", "pga"))
)

internal fun leagueOrder(label: String): Int =
    LEAGUE_RULES.indexOfFirst { it.label == label }
        .takeIf { it >= 0 } ?: LEAGUE_RULES.size

private fun deriveLeague(
    genres: List<String>,
    catalogName: String,
    title: String,
    description: String?,
    releaseInfo: String?
): String? {
    // Declared genres first (most authoritative), then catalogue, then text.
    val haystacks = genres + listOf(catalogName, title, description.orEmpty(), releaseInfo.orEmpty())
    for (haystack in haystacks) {
        val lower = haystack.lowercase(Locale.ROOT)
        LEAGUE_RULES.firstOrNull { rule ->
            rule.keywords.any { keyword -> lower.matchesKeyword(keyword) }
        }?.let { return it.label }
    }
    return null
}
