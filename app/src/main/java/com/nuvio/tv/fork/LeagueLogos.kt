package com.nuvio.tv.fork

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fork beta.21: baked-in league/competition logo artwork for Live TV.
 * Artwork lives in res/drawable-nodpi/fork_league_<slug>.webp, processed
 * to transparent background and legible on dark surfaces. Lookup is by
 * resource name so a league without artwork simply falls back to the
 * trophy icon + label instead of breaking the build.
 */
private val ForkLeagueLogoResources: Map<String, String> = mapOf(
    "Premier League" to "fork_league_premier_league",
    "Champions League" to "fork_league_champions_league",
    "Europa League" to "fork_league_europa_league",
    "Conference League" to "fork_league_conference_league",
    "La Liga" to "fork_league_la_liga",
    "Serie A" to "fork_league_serie_a",
    "Bundesliga" to "fork_league_bundesliga",
    "Ligue 1" to "fork_league_ligue_1",
    "FA Cup" to "fork_league_fa_cup",
    "EFL Championship" to "fork_league_efl_championship",
    "Scottish Premiership" to "fork_league_scottish_premiership",
    "Eredivisie" to "fork_league_eredivisie",
    "Primeira Liga" to "fork_league_primeira_liga",
    "MLS" to "fork_league_mls",
    "World Cup" to "fork_league_world_cup",
    "Euro 2028" to "fork_league_euro_2028",
    "NBA" to "fork_league_nba",
    "EuroLeague" to "fork_league_euroleague",
    "NFL" to "fork_league_nfl",
    "MLB" to "fork_league_mlb",
    "NHL" to "fork_league_nhl",
    "Formula 1" to "fork_league_f1",
    "MotoGP" to "fork_league_motogp",
    "ATP" to "fork_league_atp",
    "WTA" to "fork_league_wta",
    "Wimbledon" to "fork_league_wimbledon",
    "Roland Garros" to "fork_league_roland_garros",
    "US Open" to "fork_league_us_open",
    "Australian Open" to "fork_league_australian_open",
    "UFC" to "fork_league_ufc",
    "IPL" to "fork_league_ipl",
    "Six Nations" to "fork_league_six_nations",
    "PGA Tour" to "fork_league_pga_tour"
)

@Composable
fun forkLeagueLogoResId(league: String?): Int {
    val context = LocalContext.current
    return remember(league) {
        val name = league?.let { ForkLeagueLogoResources[it] } ?: return@remember 0
        context.resources.getIdentifier(name, "drawable", context.packageName)
    }
}

/**
 * League logo if artwork exists, else [fallbackIcon]. When [darkInset] is
 * true the logo sits on a small dark rounded backing so light/white logo
 * variants stay legible on the white selected pill.
 */
@Composable
fun ForkLeagueLogoOrIcon(
    league: String?,
    fallbackIcon: ImageVector,
    modifier: Modifier = Modifier,
    logoHeight: Dp = 24.dp,
    logoMaxWidth: Dp = 72.dp,
    iconTint: Color = Color.White,
    darkInset: Boolean = false
) {
    val resId = forkLeagueLogoResId(league)
    if (resId != 0) {
        if (darkInset) {
            Box(
                modifier = modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF10141F))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(resId),
                    contentDescription = league,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(logoHeight)
                        .widthIn(max = logoMaxWidth)
                )
            }
        } else {
            Image(
                painter = painterResource(resId),
                contentDescription = league,
                contentScale = ContentScale.Fit,
                modifier = modifier
                    .height(logoHeight)
                    .widthIn(max = logoMaxWidth)
            )
        }
    } else {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = iconTint,
            modifier = modifier.size(logoHeight)
        )
    }
}
