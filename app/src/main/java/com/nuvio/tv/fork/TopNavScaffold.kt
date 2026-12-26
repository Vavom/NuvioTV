package com.nuvio.tv.fork

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import com.nuvio.tv.DrawerItem
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.LocalRootContentInset
import com.nuvio.tv.LocalSidebarExpanded
import com.nuvio.tv.navigateToDrawerRoute
import com.nuvio.tv.ui.components.BrandWordmark
import com.nuvio.tv.ui.navigation.NuvioNavHost
import com.nuvio.tv.ui.navigation.Screen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Fork beta.18 (Noah's reference images): transparent top navigation over
 * full-bleed hero artwork — no solid bar, just a top scrim gradient so the
 * artwork fades into the nav. Nuvio wordmark top-left; Home / Movies /
 * Series / Live TV / My List with the active item underlined; search icon,
 * clock, settings gear and round profile avatar top-right.
 *
 * Home, Movies, Series and Live TV render full-bleed under the nav (no top
 * padding); other root screens keep a 68dp inset so their content clears
 * the nav. Non-root routes are full-screen with no nav. Back on a root
 * route focuses the nav; Back again exits. Down from nav returns focus to
 * the content.
 */
@Composable
fun ForkTopNavScaffold(
    longPressBackHeld: MutableState<Boolean>,
    navController: NavHostController,
    startDestination: String,
    currentRoute: String?,
    rootRoutes: Set<String>,
    drawerItems: List<DrawerItem>,
    selectedDrawerRoute: String?,
    activeProfileName: String,
    activeProfileAvatarUrl: String? = null,
    showProfileSelector: Boolean,
    onSwitchProfile: () -> Unit,
    onNavigate: (String) -> Unit,
    onExitApp: () -> Unit
) {
    val showTopNav = currentRoute in rootRoutes
    val contentFocusRequester = remember { FocusRequester() }
    var topNavHasFocus by remember { mutableStateOf(false) }

    // Reference order. Movies/Series are fork browse screens (TMDB discover).
    val navItems = remember(drawerItems) {
        buildList {
            add(Screen.Home.route to "Home")
            add(Screen.Movies.route to "Movies")
            add(Screen.Series.route to "Series")
            add(Screen.LiveTv.route to "Live TV")
            add(Screen.Library.route to "My List")
            drawerItems.firstOrNull { it.route == Screen.Discover.route }
                ?.let { add(it.route to it.label) }
            drawerItems.firstOrNull { it.route == Screen.Calendar.route }
                ?.let { add(it.route to it.label) }
        }
    }
    val itemFocusRequesters = remember(navItems) {
        navItems.associate { it.first to FocusRequester() }
    }
    val selectedRoute = when {
        currentRoute in navItems.map { it.first } -> currentRoute
        else -> selectedDrawerRoute
    }
    val fullBleedRoutes = remember {
        setOf(
            Screen.Home.route,
            Screen.Movies.route,
            Screen.Series.route,
            Screen.LiveTv.route
        )
    }

    var clockText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) {
            clockText = format.format(Date())
            delay(20_000L)
        }
    }

    BackHandler(enabled = showTopNav) {
        if (longPressBackHeld.value) return@BackHandler
        if (topNavHasFocus) {
            onExitApp()
        } else {
            val target = selectedRoute ?: navItems.firstOrNull()?.first
            val requester = target?.let { itemFocusRequesters[it] }
            if (requester == null ||
                !runCatching { requester.requestFocus() }.getOrDefault(false)
            ) {
                onExitApp()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = when {
                        !showTopNav -> 0.dp
                        currentRoute in fullBleedRoutes -> 0.dp
                        else -> 68.dp
                    }
                )
        ) {
            CompositionLocalProvider(
                LocalSidebarExpanded provides false,
                LocalRootContentInset provides 0.dp,
                LocalContentFocusRequester provides contentFocusRequester
            ) {
                NuvioNavHost(
                    navController = navController,
                    startDestination = startDestination,
                    hideBuiltInHeaders = true,
                    discoverIsRoot = Screen.Discover.route in rootRoutes
                )
            }
        }

        if (showTopNav) {
            // Top scrim: hero artwork fades under the nav, no hard edge.
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.62f),
                                Color.Black.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(72.dp)
                    .padding(horizontal = 48.dp)
                    .onFocusChanged { topNavHasFocus = it.hasFocus }
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.key == Key.DirectionDown &&
                            keyEvent.type == KeyEventType.KeyDown
                        ) {
                            runCatching { contentFocusRequester.requestFocus() }
                            true
                        } else {
                            false
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                BrandWordmark(
                    modifier = Modifier.height(30.dp).width(118.dp),
                    contentDescription = "Nuvio"
                )
                navItems.forEach { (route, label) ->
                    ForkTopNavItem(
                        label = label,
                        selected = route == selectedRoute,
                        underlineColor = if (route == Screen.LiveTv.route) {
                            Color(0xFFE50914)
                        } else {
                            Color.White
                        },
                        focusRequester = itemFocusRequesters[route],
                        onClick = {
                            onNavigate(route)
                            navigateToDrawerRoute(navController, currentRoute, route)
                        }
                    )
                }
                Spacer(Modifier.weight(1f))
                ForkNavIconButton(
                    selected = currentRoute == Screen.Search.route,
                    onClick = {
                        onNavigate(Screen.Search.route)
                        navigateToDrawerRoute(
                            navController, currentRoute, Screen.Search.route
                        )
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                if (clockText.isNotEmpty()) {
                    Text(
                        text = clockText,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                ForkNavIconButton(
                    selected = currentRoute == Screen.Settings.route,
                    onClick = {
                        onNavigate(Screen.Settings.route)
                        navigateToDrawerRoute(
                            navController, currentRoute, Screen.Settings.route
                        )
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(23.dp)
                    )
                }
                if (activeProfileName.isNotEmpty() ||
                    !activeProfileAvatarUrl.isNullOrBlank()
                ) {
                    ForkFocusableBox(
                        onClick = { if (showProfileSelector) onSwitchProfile() },
                        shape = CircleShape,
                        backgroundColor = Color(0xFF171D2B),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedScale = 1.1f,
                        modifier = Modifier.size(42.dp)
                    ) {
                        if (!activeProfileAvatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = activeProfileAvatarUrl,
                                contentDescription = activeProfileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activeProfileName.take(1).uppercase(),
                                    color = Color(0xFFF4F6FB),
                                    fontSize = 17.sp,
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

@Composable
private fun ForkTopNavItem(
    label: String,
    selected: Boolean,
    underlineColor: Color,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val textColor by animateColorAsState(
        targetValue = when {
            focused || selected -> Color.White
            else -> Color.White.copy(alpha = 0.62f)
        },
        animationSpec = tween(150),
        label = "navTextColor"
    )
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.07f else 1f,
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "navScale"
    )
    // Underline grows/shrinks with a spring instead of snapping, so moving
    // along the nav reads as the underline travelling with focus/selection.
    val underlineWidth by animateDpAsState(
        targetValue = if (selected || focused) 34.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "navUnderlineWidth"
    )
    val underlineAnimatedColor by animateColorAsState(
        targetValue = if (focused && !selected) Color.White else underlineColor,
        animationSpec = tween(150),
        label = "navUnderlineColor"
    )
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        backgroundColor = Color.Transparent,
        unfocusedBorderColor = Color.Transparent,
        focusedBorderColor = Color.Transparent,
        focusedScale = 1f,
        modifier = Modifier
            .then(
                if (focusRequester != null) {
                    Modifier.focusRequester(focusRequester)
                } else {
                    Modifier
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer { scaleX = scale; scaleY = scale }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                color = textColor,
                fontSize = 17.sp,
                fontWeight = if (selected || focused) {
                    FontWeight.Bold
                } else {
                    FontWeight.SemiBold
                },
                maxLines = 1
            )
            Spacer(Modifier.height(5.dp))
            Box(
                modifier = Modifier
                    .height(3.dp)
                    .width(underlineWidth)
                    .clip(RoundedCornerShape(2.dp))
                    .background(underlineAnimatedColor)
            )
        }
    }
}

@Composable
private fun ForkNavIconButton(
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    ForkFocusableBox(
        onClick = onClick,
        shape = CircleShape,
        backgroundColor = if (selected) {
            Color.White.copy(alpha = 0.18f)
        } else {
            Color.Transparent
        },
        unfocusedBorderColor = Color.Transparent,
        focusedBorderColor = Color.White,
        focusedScale = 1.12f,
        modifier = Modifier.size(44.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            content()
        }
    }
}
