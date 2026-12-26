package com.nuvio.tv.fork

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * Fork addition: focusable + tappable surface used by the Home A pills,
 * filter chips, poster cards, Live TV cards and nav buttons. Upstream
 * cards are D-pad only, so this adds touch taps for phone preview while
 * keeping snappy D-pad feedback.
 *
 * Beta.21 polish (centralised here so every fork button behaves the same):
 * springy focus scale with a slight overshoot, press squash + release
 * bounce, animated background/border colour and border width, focus lift
 * (translation + shadow elevation + z-index so the focused item draws
 * above neighbours), and a Material ripple on touch press. All motion is
 * ~120-180ms spring/tween — responsiveness is a hard requirement, so
 * nothing here is slow or laggy. Select keys fire on key-up, matching
 * upstream card behaviour.
 */
@Composable
fun ForkFocusableBox(
    onClick: () -> Unit,
    shape: Shape,
    backgroundColor: Color,
    modifier: Modifier = Modifier,
    focusedScale: Float = 1.07f,
    unfocusedBorderColor: Color = Color.White.copy(alpha = 0.18f),
    focusedBorderColor: Color = Color.White,
    content: @Composable BoxScope.() -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    // Springy scale: quick squash on press, gentle overshoot on focus.
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.94f
            focused -> focusedScale
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = 0.62f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "forkFocusScale"
    )
    val liftPx by animateFloatAsState(
        targetValue = if (focused && !pressed) -7f else 0f,
        animationSpec = spring(
            dampingRatio = 0.7f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "forkFocusLift"
    )
    val elevation by animateFloatAsState(
        targetValue = if (focused) 22f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "forkFocusElevation"
    )
    val animatedBackground by animateColorAsState(
        targetValue = backgroundColor,
        animationSpec = tween(durationMillis = 150),
        label = "forkBackground"
    )
    val animatedBorder by animateColorAsState(
        targetValue = if (focused) focusedBorderColor else unfocusedBorderColor,
        animationSpec = tween(durationMillis = 140),
        label = "forkBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (focused) 3.dp else 1.dp,
        animationSpec = tween(durationMillis = 140),
        label = "forkBorderWidth"
    )

    Box(
        modifier = modifier
            .zIndex(if (focused) 1f else 0f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = liftPx
                shadowElevation = elevation
                this.shape = shape
                clip = false
            }
            .clip(shape)
            .background(animatedBackground, shape)
            .border(
                width = borderWidth,
                color = animatedBorder,
                shape = shape
            )
            .indication(interactionSource, ripple(color = Color.White))
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                val isSelect = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter ||
                    event.key == Key.Spacebar
                if (!isSelect) return@onPreviewKeyEvent false
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        pressed = true
                        true
                    }
                    KeyEventType.KeyUp -> {
                        pressed = false
                        onClick()
                        true
                    }
                    else -> false
                }
            }
            .pointerInput(onClick) {
                detectTapGestures(
                    onPress = { offset ->
                        pressed = true
                        val press = PressInteraction.Press(offset)
                        interactionSource.tryEmit(press)
                        val released = tryAwaitRelease()
                        pressed = false
                        interactionSource.tryEmit(
                            if (released) {
                                PressInteraction.Release(press)
                            } else {
                                PressInteraction.Cancel(press)
                            }
                        )
                    },
                    onTap = { onClick() }
                )
            }
            .semantics {
                role = Role.Button
                onClick {
                    onClick()
                    true
                }
            }
            .focusable(interactionSource = interactionSource),
        content = content
    )
}
