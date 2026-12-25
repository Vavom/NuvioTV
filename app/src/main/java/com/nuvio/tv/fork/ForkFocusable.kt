package com.nuvio.tv.fork

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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

/**
 * Fork addition: focusable + tappable surface used by the Home A pills,
 * filter chips and poster cards. Upstream cards are D-pad only, so this adds
 * touch taps for phone preview while keeping snappy D-pad feedback:
 * ~150ms scale to 1.04 with a bright ring/glow on focus, quick squash on
 * press. Select keys fire on key-up, matching upstream card behaviour.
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
    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.95f
            focused -> focusedScale
            else -> 1f
        },
        animationSpec = tween(durationMillis = 150),
        label = "forkFocusScale"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = if (focused) 18f else 0f
                this.shape = shape
                clip = false
            }
            .clip(shape)
            .background(backgroundColor, shape)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) focusedBorderColor else unfocusedBorderColor,
                shape = shape
            )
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
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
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
