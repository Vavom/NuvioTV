package com.nuvio.tv.fork

import android.app.Activity
import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Fork addition: on-screen D-pad (bottom-right) so the TV UI can be driven
 * by touch on a phone. Buttons dispatch real key events into the activity,
 * so focus movement behaves exactly like a physical remote. Hold to repeat.
 * Buttons are not focusable, so they never steal D-pad focus from the app.
 */
@Composable
fun TouchDpadOverlay() {
    val context = LocalContext.current
    val activity = context as? Activity ?: return
    var collapsed by remember { mutableStateOf(false) }

    fun sendKey(keyCode: Int) {
        val now = android.os.SystemClock.uptimeMillis()
        activity.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
        activity.dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (collapsed) {
            DpadButton(
                label = "✚",
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                onTap = { collapsed = false }
            )
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DpadButton("↩") { sendKey(KeyEvent.KEYCODE_BACK) }
                    DpadButton("▲") { sendKey(KeyEvent.KEYCODE_DPAD_UP) }
                    DpadButton("✕") { collapsed = true }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DpadButton("◀") { sendKey(KeyEvent.KEYCODE_DPAD_LEFT) }
                    DpadButton("OK", emphasized = true) { sendKey(KeyEvent.KEYCODE_DPAD_CENTER) }
                    DpadButton("▶") { sendKey(KeyEvent.KEYCODE_DPAD_RIGHT) }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DpadButton("⌂") { sendKey(KeyEvent.KEYCODE_HOME) }
                    DpadButton("▼") { sendKey(KeyEvent.KEYCODE_DPAD_DOWN) }
                    DpadButton("☰") { sendKey(KeyEvent.KEYCODE_MENU) }
                }
            }
        }
    }
}

@Composable
private fun DpadButton(
    label: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    onTap: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(52.dp)
            .focusProperties { canFocus = false }
            .clip(CircleShape)
            .background(
                when {
                    pressed -> Color.White.copy(alpha = 0.85f)
                    emphasized -> Color.White.copy(alpha = 0.35f)
                    else -> Color.White.copy(alpha = 0.18f)
                }
            )
            .pointerInput(label) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onTap()
                        var repeatJob: Job? = null
                        repeatJob = scope.launch {
                            delay(450)
                            while (true) {
                                onTap()
                                delay(110)
                            }
                        }
                        try {
                            awaitRelease()
                        } finally {
                            repeatJob?.cancel()
                            pressed = false
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (pressed) Color.Black else Color.White,
            fontSize = if (label.length > 1) 13.sp else 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
