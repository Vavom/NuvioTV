package com.nuvio.tv.fork

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.nuvio.tv.R

/**
 * Fork addition (Home A): streaming services shown as logo pills under the
 * home hero. [tmdbProviderId] is the TMDB watch-provider id used with
 * Discover's with_watch_providers filter; [watchRegion] is the catalogue
 * region queried for that provider (US for the US-only services, GB for
 * BBC iPlayer). [pillBackground] is sampled pixel-exact from each logo
 * artwork's own background (beta.16 fix: beta.15 used brand approximations
 * for Disney/Prime/Max/Paramount, so the image rectangle showed inside
 * the pill). Apple TV+ and BBC iPlayer artwork had gradient backgrounds
 * no flat colour could match, so those two drawables were processed to
 * transparency (lossless WebP) and sit on a deliberate flat pill colour.
 */
data class StreamingService(
    val key: String,
    val displayName: String,
    val tmdbProviderId: String,
    val watchRegion: String,
    @DrawableRes val logoRes: Int,
    val pillBackground: Color,
    val brandColor: Color
)

val ForkStreamingServices: List<StreamingService> = listOf(
    StreamingService(
        key = "netflix",
        displayName = "Netflix",
        tmdbProviderId = "8",
        watchRegion = "US",
        logoRes = R.drawable.fork_logo_netflix,
        pillBackground = Color.Black,
        brandColor = Color(0xFFE50914)
    ),
    StreamingService(
        key = "disney",
        displayName = "Disney+",
        tmdbProviderId = "337",
        watchRegion = "US",
        logoRes = R.drawable.fork_logo_disney,
        pillBackground = Color(0xFF020C42),
        brandColor = Color(0xFF1B5FCC)
    ),
    StreamingService(
        key = "prime",
        displayName = "Prime Video",
        tmdbProviderId = "9|119",
        watchRegion = "US",
        logoRes = R.drawable.fork_logo_prime,
        pillBackground = Color(0xFF0281B1),
        brandColor = Color(0xFF00A8E1)
    ),
    StreamingService(
        key = "apple",
        displayName = "Apple TV+",
        tmdbProviderId = "350",
        watchRegion = "US",
        logoRes = R.drawable.fork_logo_apple,
        pillBackground = Color.Black,
        brandColor = Color(0xFF8E8E93)
    ),
    StreamingService(
        key = "max",
        displayName = "Max",
        tmdbProviderId = "1899",
        watchRegion = "US",
        logoRes = R.drawable.fork_logo_max,
        pillBackground = Color(0xFF130E4B),
        brandColor = Color(0xFF3B2FD4)
    ),
    StreamingService(
        key = "hulu",
        displayName = "Hulu",
        tmdbProviderId = "15",
        watchRegion = "US",
        logoRes = R.drawable.fork_logo_hulu,
        pillBackground = Color.Black,
        brandColor = Color(0xFF1CE783)
    ),
    StreamingService(
        key = "paramount",
        displayName = "Paramount+",
        tmdbProviderId = "531",
        watchRegion = "US",
        logoRes = R.drawable.fork_logo_paramount,
        pillBackground = Color(0xFF0266FF),
        brandColor = Color(0xFF0064FF)
    ),
    StreamingService(
        key = "peacock",
        displayName = "Peacock",
        tmdbProviderId = "386",
        watchRegion = "US",
        logoRes = R.drawable.fork_logo_peacock,
        pillBackground = Color.Black,
        brandColor = Color(0xFF7B61FF)
    ),
    StreamingService(
        key = "iplayer",
        displayName = "BBC iPlayer",
        tmdbProviderId = "38",
        watchRegion = "GB",
        logoRes = R.drawable.fork_logo_iplayer,
        pillBackground = Color(0xFF20061C),
        brandColor = Color(0xFFF54997)
    )
)

fun streamingServiceByKey(key: String?): StreamingService =
    ForkStreamingServices.firstOrNull { it.key == key } ?: ForkStreamingServices.first()
