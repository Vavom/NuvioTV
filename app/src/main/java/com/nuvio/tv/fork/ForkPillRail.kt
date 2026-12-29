package com.nuvio.tv.fork

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fork beta.22: the one smart pill rail used everywhere fork pills/chips
 * appear. Guarantees Noah's rules:
 *  - exactly ONE horizontal row, never wraps to two;
 *  - fills the available width and scrolls horizontally (D-pad + touch);
 *  - pills fade out under a gradient scrim at whichever edge has more
 *    content beyond it (fades animate in/out as you scroll to the ends);
 *  - the focused pill auto-scrolls into view with a clear margin, so it
 *    is never half-clipped under the edge fade (custom BringIntoViewSpec).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ForkPillRail(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    horizontalPadding: Dp = 48.dp,
    verticalPadding: Dp = 4.dp,
    spacing: Dp = 10.dp,
    fadeColor: Color = Color(0xFF07090F),
    fadeWidth: Dp = 88.dp,
    content: LazyListScope.() -> Unit
) {
    val canScrollBack by remember(state) {
        derivedStateOf { state.canScrollBackward }
    }
    val canScrollForward by remember(state) {
        derivedStateOf { state.canScrollForward }
    }
    val leftFadeAlpha by animateFloatAsState(
        targetValue = if (canScrollBack) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "pillRailLeftFade"
    )
    val rightFadeAlpha by animateFloatAsState(
        targetValue = if (canScrollForward) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "pillRailRightFade"
    )

    // Focused pill keeps a margin from both edges, clear of the fades.
    val defaultSpec = LocalBringIntoViewSpec.current
    val marginPx = with(LocalDensity.current) { (fadeWidth * 0.82f).toPx() }
    val marginSpec = remember(defaultSpec, marginPx) {
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        object : BringIntoViewSpec {
            override val scrollAnimationSpec: AnimationSpec<Float> =
                defaultSpec.scrollAnimationSpec

            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float
            ): Float = when {
                offset < marginPx -> offset - marginPx
                offset + size > containerSize - marginPx ->
                    offset + size - (containerSize - marginPx)
                else -> 0f
            }
        }
    }

    // Beta.27: height(IntrinsicSize.Min) is load-bearing. The edge-fade
    // overlays use fillMaxHeight(); without an intrinsic height cap the
    // Box expands to the full height its parent offers, so in a Column
    // (Movies/Series browse, service pages) the first rail swallowed the
    // whole screen and squeezed the poster grid to zero height — titles
    // loaded but nothing showed. Intrinsic min height = the LazyRow's
    // height, and the fades then match the row exactly.
    Box(modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides marginSpec) {
            LazyRow(
                state = state,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(
                    start = horizontalPadding,
                    end = horizontalPadding,
                    top = verticalPadding,
                    bottom = verticalPadding
                ),
                content = content
            )
        }
        if (leftFadeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(fadeWidth)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                fadeColor.copy(alpha = leftFadeAlpha),
                                fadeColor.copy(alpha = leftFadeAlpha * 0.72f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        if (rightFadeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(fadeWidth)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                fadeColor.copy(alpha = rightFadeAlpha * 0.72f),
                                fadeColor.copy(alpha = rightFadeAlpha)
                            )
                        )
                    )
            )
        }
    }
}

/**
 * Edge fades for an existing LazyRow that can't use [ForkPillRail]
 * (e.g. detail season pills with their own focus/scroll logic).
 * Place inside a Box wrapping the row; fades track scroll position.
 */
@Composable
fun ForkRailEdgeFades(
    state: LazyListState,
    modifier: Modifier = Modifier,
    fadeColor: Color = Color(0xFF07090F),
    fadeWidth: Dp = 88.dp
) {
    val canScrollBack by remember(state) { derivedStateOf { state.canScrollBackward } }
    val canScrollForward by remember(state) { derivedStateOf { state.canScrollForward } }
    val leftAlpha by animateFloatAsState(
        targetValue = if (canScrollBack) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "railLeftFade"
    )
    val rightAlpha by animateFloatAsState(
        targetValue = if (canScrollForward) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "railRightFade"
    )
    Box(modifier = modifier.fillMaxWidth()) {
        if (leftAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(fadeWidth)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                fadeColor.copy(alpha = leftAlpha),
                                fadeColor.copy(alpha = leftAlpha * 0.72f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        if (rightAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(fadeWidth)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color.Transparent,
                                fadeColor.copy(alpha = rightAlpha * 0.72f),
                                fadeColor.copy(alpha = rightAlpha)
                            )
                        )
                    )
            )
        }
    }
}
