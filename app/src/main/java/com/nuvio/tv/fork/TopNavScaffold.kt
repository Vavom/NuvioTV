package com.nuvio.tv.fork

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.nuvio.tv.DrawerItem
import com.nuvio.tv.DrawerItemIcon
import com.nuvio.tv.LocalContentFocusRequester
import com.nuvio.tv.LocalRootContentInset
import com.nuvio.tv.LocalSidebarExpanded
import com.nuvio.tv.navigateToDrawerRoute
import com.nuvio.tv.ui.navigation.NuvioNavHost
import com.nuvio.tv.ui.navigation.Screen
import com.nuvio.tv.ui.util.rememberDrawerItemFocusRequesters
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Fork beta.16: slim top navigation from Noah's mockup — Home, Live TV,
 * Search, My List (Library) on the left; clock, profile and Settings on
 * the right. Replaces the sidebar scaffolds on root routes; non-root
 * routes (detail/stream/player/service) are full-screen with no nav.
 * Back on a root route focuses the nav; Back again exits. Down from the
 * nav returns focus to the content.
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
    showProfileSelector: Boolean,
    onSwitchProfile: () -> Unit,
    onNavigate: (String) -> Unit,
    onExitApp: () -> Unit
) {
    val showTopNav = currentRoute in rootRoutes
    val contentFocusRequester = remember { FocusRequester() }
    val itemFocusRequesters = rememberDrawerItemFocusRequesters(drawerItems)
    var topNavHasFocus by remember { mutableStateOf(false) }

    val orderedItems = remember(drawerItems) {
        val priority = mapOf(
            Screen.Home.route to 0,
            Screen.LiveTv.route to 1,
            Screen.Search.route to 2,
            Screen.Library.route to 3,
            Screen.Discover.route to 4,
            Screen.Calendar.route to 5,
            Screen.Settings.route to 99
        )
        drawerItems.sortedBy { priority[it.route] ?: 50 }
    }
    val leftItems = orderedItems.filter { it.route != Screen.Settings.route }
    val settingsItem = orderedItems.firstOrNull { it.route == Screen.Settings.route }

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
            val target = selectedDrawerRoute ?: orderedItems.firstOrNull()?.route
            val requester = target?.let { itemFocusRequesters[it] }
            if (requester == null || !runCatching { requester.requestFocus() }.getOrDefault(false)) {
                onExitApp()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (showTopNav) 68.dp else 0.dp)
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
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(68.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF07090F).copy(alpha = 0.96f),
                                Color(0xFF07090F).copy(alpha = 0.82f)
                            )
                        )
                    )
                    .padding(horizontal = 48.dp, vertical = 12.dp)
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                leftItems.forEach { item ->
                    ForkTopNavItem(
                        item = item,
                        label = if (item.route == Screen.Library.route) "My List" else item.label,
                        selected = item.route == selectedDrawerRoute,
                        focusRequester = itemFocusRequesters[item.route],
                        onClick = {
                            onNavigate(item.route)
                            navigateToDrawerRoute(navController, currentRoute, item.route)
                        }
                    )
                }
                Spacer(Modifier.weight(1f))
                if (clockText.isNotEmpty()) {
                    Text(
                        text = clockText,
                        color = Color(0xFF98A2B8),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (showProfileSelector && activeProfileName.isNotEmpty()) {
                    ForkFocusableBox(
                        onClick = onSwitchProfile,
                        shape = CircleShape,
                        backgroundColor = Color(0xFF171D2B),
                        unfocusedBorderColor = Color(0xFF232B3D),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeProfileName.take(1).uppercase(),
                                color = Color(0xFFF4F6FB),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                settingsItem?.let { item ->
                    ForkTopNavItem(
                        item = item,
                        label = item.label,
                        selected = item.route == selectedDrawerRoute,
                        focusRequester = itemFocusRequesters[item.route],
                        onClick = {
                            onNavigate(item.route)
                            navigateToDrawerRoute(navController, currentRoute, item.route)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ForkTopNavItem(
    item: DrawerItem,
    label: String,
    selected: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    ForkFocusableBox(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        backgroundColor = if (selected) Color(0xFFF4F6FB)
        else Color(0xFF10141F).copy(alpha = 0.72f),
        unfocusedBorderColor = if (selected) Color.Transparent else Color(0xFF232B3D),
        focusedBorderColor = Color(0xFFE50914),
        focusedScale = 1.05f,
        modifier = Modifier
            .height(40.dp)
            .then(
                if (focusRequester != null) Modifier.focusRequester(focusRequester)
                else Modifier
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DrawerItemIcon(
                iconRes = item.iconRes,
                icon = item.icon,
                tint = if (selected) Color(0xFF07090F) else Color(0xFF98A2B8),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = if (selected) Color(0xFF07090F) else Color(0xFFF4F6FB),
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
