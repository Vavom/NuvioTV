package com.nuvio.tv.fork

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Fork beta.21 polish helpers: shimmer/skeleton loading surfaces so
 * catalogue screens show the shape of what's coming instead of a blank
 * page with a spinner.
 */

private val ForkSkeletonBase = Color(0xFF141A28)
private val ForkSkeletonHighlight = Color(0xFF232C42)

@Composable
fun ForkShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp)
) {
    val transition = rememberInfiniteTransition(label = "forkShimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "forkShimmerProgress"
    )
    Box(
        modifier = modifier
            .clip(shape)
            .background(ForkSkeletonBase)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            ForkSkeletonHighlight.copy(alpha = 0.85f),
                            Color.Transparent
                        ),
                        start = Offset(progress * 900f - 450f, 0f),
                        end = Offset(progress * 900f, 450f)
                    )
                )
        )
    }
}

/** Poster-grid skeleton: rows of 2:3 poster shapes with title bars. */
@Composable
fun ForkPosterSkeletonGrid(
    modifier: Modifier = Modifier,
    minPosterWidthDp: Int = 150
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = ((maxWidth.value - 96f) / (minPosterWidthDp + 16f))
            .toInt().coerceIn(3, 10)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(columns) {
                        Column(modifier = Modifier.weight(1f)) {
                            ForkShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                            )
                            Spacer(Modifier.height(8.dp))
                            ForkShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.82f)
                                    .height(13.dp),
                                shape = RoundedCornerShape(6.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            ForkShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth(0.5f)
                                    .height(11.dp),
                                shape = RoundedCornerShape(6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
