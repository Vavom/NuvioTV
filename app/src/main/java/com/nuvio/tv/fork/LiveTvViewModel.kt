package com.nuvio.tv.fork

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
    /** Clock label parsed verbatim from the add-on data (e.g. "19:45"), never invented. */
    val timeLabel: String?,
    val isUpcoming: Boolean,
    val isEvent: Boolean
) {
    val eyebrow: String
        get() = listOfNotNull(category, catalogName.takeIf { it.isNotBlank() })
            .distinct()
            .joinToString(" · ")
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
    val liveNow: List<ForkLiveItem> = emptyList(),
    val startingSoon: List<ForkLiveItem> = emptyList(),
    val channels: List<ForkLiveItem> = emptyList(),
    /** Add-on display names that contributed at least one item. */
    val sourceNames: List<String> = emptyList(),
    /** Non-fatal: some catalogues failed while others loaded. */
    val partialError: String? = null,
    /** Fatal for this load: every selected catalogue failed. */
    val error: String? = null
) {
    val hero: ForkLiveItem?
        get() = liveNow.firstOrNull { it.backgroundUrl != null }
            ?: liveNow.firstOrNull()
            ?: channels.firstOrNull { it.backgroundUrl != null }
            ?: channels.firstOrNull()

    val filteredLiveNow: List<ForkLiveItem>
        get() = liveNow.filterCategory(selectedCategory)

    val filteredStartingSoon: List<ForkLiveItem>
        get() = startingSoon.filterCategory(selectedCategory)

    private fun List<ForkLiveItem>.filterCategory(category: String): List<ForkLiveItem> =
        if (category == FORK_LIVE_ALL) this else filter { it.category == category }
}

const val FORK_LIVE_ALL = "All"

/** Shown before/without data so the screen still reads as the redesign; replaced by real categories. */
val ForkLiveDefaultCategories = listOf(FORK_LIVE_ALL, "Football", "F1 / Motorsport", "Tennis", "Basketball", "Cricket")

/**
 * Fork (beta.16): sports-first Live TV data.
 *
 * There is no EPG/score feed in the app, so everything here comes from the
 * user's installed Stremio add-ons: catalogues of type `channel`, plus any
 * other catalogue whose name/id/type clearly says live sport/events.
 * Titles are parsed best-effort ("A vs B", clock times, ISO release times);
 * scores, fixtures and times are never fabricated — when the add-on gives
 * none, cards show the channel/catalogue name and description as-is.
 */
@HiltViewModel
class LiveTvViewModel @Inject constructor(
    private val addonRepository: AddonRepository,
    private val catalogRepository: CatalogRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveTvUiState())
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
        _uiState.update { it.copy(selectedCategory = category) }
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

            val liveNow = items.filter { it.isEvent && !it.isUpcoming }
            val startingSoon = items.filter { it.isEvent && it.isUpcoming }
            val channels = items.filter { !it.isEvent }
            val categories = deriveCategories(liveNow + startingSoon)

            _uiState.update { current ->
                current.copy(
                    phase = ForkLivePhase.READY,
                    isRefreshing = false,
                    categories = categories,
                    selectedCategory = current.selectedCategory
                        .takeIf { it in categories } ?: FORK_LIVE_ALL,
                    liveNow = liveNow,
                    startingSoon = startingSoon,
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
        val displayTitle = stripLeadingTimeTag(rawTitle)
        val versus = parseVersus(displayTitle)
        val catalogIsUpcoming = UPCOMING_HINT.containsMatchIn(spec.catalog.name) ||
            UPCOMING_HINT.containsMatchIn(spec.catalog.id)
        val releasedAt = releasedInstant()
        val isUpcoming = catalogIsUpcoming ||
            (releasedAt != null && releasedAt.isAfter(Instant.now().plusSeconds(UPCOMING_GRACE_SECONDS)))
        val catalogIsEvent = EVENT_HINT.containsMatchIn(spec.catalog.name) ||
            EVENT_HINT.containsMatchIn(spec.catalog.id) ||
            EVENT_HINT.containsMatchIn(spec.catalog.apiType)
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
            category = spec.forcedCategory ?: deriveCategory(
                genres = genres,
                catalogName = spec.catalog.name,
                title = displayTitle,
                description = description
            ),
            timeLabel = timeLabel,
            isUpcoming = isUpcoming,
            isEvent = versus != null || catalogIsEvent || isUpcoming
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

    private fun deriveCategories(events: List<ForkLiveItem>): List<String> {
        val present = events.mapNotNull { it.category }
        if (present.isEmpty()) return ForkLiveDefaultCategories
        val counts = present.groupingBy { it }.eachCount()
        val ordered = counts.keys.sortedWith(
            compareByDescending<String> { counts[it] ?: 0 }
                .thenBy { categoryOrder(it) }
                .thenBy { it }
        )
        return listOf(FORK_LIVE_ALL) + ordered.take(MAX_CATEGORY_PILLS - 1)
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
        const val MAX_CATEGORY_PILLS = 10
        const val CATALOG_TIMEOUT_MS = 20_000L
        const val UPCOMING_GRACE_SECONDS = 5 * 60L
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
    """\b(channels?|iptv|live\s?tv|epg|tv\s?guide)\b""",
    RegexOption.IGNORE_CASE
)
private val UPCOMING_HINT = Regex(
    """\b(upcoming|starting\s?soon|fixtures?|schedule|next\s?up)\b""",
    RegexOption.IGNORE_CASE
)
private val VERSUS = Regex("""\s+(?:vs\.?|versus|@)\s+""", RegexOption.IGNORE_CASE)
private val CLOCK_TIME = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)\b""")
private val LEADING_TIME_TAG = Regex("""^\s*[\[(]?\s*([01]?\d|2[0-3]):([0-5]\d)\s*[\])]?\s*[-–—:]?\s+""")

private fun parseVersus(title: String): Pair<String, String>? {
    val match = VERSUS.find(title) ?: return null
    val home = title.substring(0, match.range.first).trim(' ', '-', '–', '—', ':')
    val away = title.substring(match.range.last + 1).trim()
    if (home.isEmpty() || away.isEmpty()) return null
    // Guard against prose ("Man vs Food" is a show, but on a live catalogue it
    // still reads fine as a two-sided card; only reject very long sides).
    if (home.length > 48 || away.length > 64) return null
    return home to away
}

private fun parseTimeLabel(text: String?): String? {
    if (text.isNullOrBlank()) return null
    val match = CLOCK_TIME.find(text) ?: return null
    val hour = match.groupValues[1].padStart(2, '0')
    return "$hour:${match.groupValues[2]}"
}

private fun stripLeadingTimeTag(title: String): String =
    LEADING_TIME_TAG.replace(title, "").trim().ifBlank { title }

private data class CategoryRule(val label: String, val keywords: List<String>)

/** Order matters: American football before football, F1 before generic racing, etc. */
private val CATEGORY_RULES = listOf(
    CategoryRule("NFL / American Football", listOf("nfl", "american football", "super bowl")),
    CategoryRule("Football", listOf("football", "soccer", "premier league", "champions league", "europa league", "la liga", "serie a", "bundesliga", "ligue 1", "fa cup", "world cup")),
    CategoryRule("F1 / Motorsport", listOf("formula 1", "formula one", "f1", "motogp", "motorsport", "grand prix", "nascar", "indycar", "rally", "racing")),
    CategoryRule("Tennis", listOf("tennis", "wimbledon", "atp", "wta", "roland garros", "us open tennis")),
    CategoryRule("Basketball", listOf("basketball", "nba", "euroleague")),
    CategoryRule("Cricket", listOf("cricket", "ashes", "ipl", "test match")),
    CategoryRule("Rugby", listOf("rugby", "six nations", "premiership rugby")),
    CategoryRule("Golf", listOf("golf", "pga", "ryder cup", "the masters")),
    CategoryRule("Boxing / MMA", listOf("boxing", "mma", "ufc", "fight night")),
    CategoryRule("Baseball", listOf("baseball", "mlb")),
    CategoryRule("Hockey", listOf("ice hockey", "nhl", "hockey")),
    CategoryRule("Darts", listOf("darts")),
    CategoryRule("Snooker", listOf("snooker")),
    CategoryRule("Cycling", listOf("cycling", "tour de france")),
    CategoryRule("Athletics", listOf("athletics", "olympics", "olympic"))
)

private fun categoryOrder(label: String): Int =
    CATEGORY_RULES.indexOfFirst { it.label == label }.takeIf { it >= 0 } ?: CATEGORY_RULES.size

private fun normaliseCategory(raw: String): String {
    val lower = raw.lowercase(Locale.ROOT)
    CATEGORY_RULES.firstOrNull { rule -> rule.keywords.any { lower.contains(it) } }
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
        CATEGORY_RULES.firstOrNull { rule -> rule.keywords.any { lower.contains(it) } }
            ?.let { return it.label }
    }
    val haystacks = listOf(catalogName, title, description.orEmpty())
    for (haystack in haystacks) {
        val lower = haystack.lowercase(Locale.ROOT)
        CATEGORY_RULES.firstOrNull { rule ->
            rule.keywords.any { keyword ->
                Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(lower)
            }
        }?.let { return it.label }
    }
    // A declared genre that isn't a known sport is still a real category.
    return genres.firstOrNull { it.isNotBlank() }?.let { normaliseCategory(it) }
}
