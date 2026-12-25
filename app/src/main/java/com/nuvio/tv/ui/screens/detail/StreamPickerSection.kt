package com.nuvio.tv.ui.screens.detail

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.theme.NuvioPrimitives
import com.nuvio.tv.ui.theme.NuvioTheme

/**
 * Fork beta.16 — stream picker section below the fold on the detail page.
 *
 * This is deliberately NOT an embedded stream list: fetching/ranking stays in
 * StreamScreen (embedding it here would duplicate its focus/restore machinery).
 * The section surfaces the auto-pick state, an inline auto-pick toggle wired to
 * the same PlayerSettings setter as Settings, and a prominent
 * "Choose stream manually" button wired to the existing manual-selection path
 * (Stream route with manualSelection=true), so quality choice is one press
 * down from Play instead of buried behind a long-press.
 *
 * D-pad: [entryFocusRequester] lands on the manual-choice button; the toggle
 * is the next focusable to its right. [upFocusRequester]/[downFocusRequester]
 * stitch the section into the detail page's explicit focus chain. Touch works
 * through the TV Button/Card click handling.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
internal fun StreamPickerSection(
    autoPickEnabled: Boolean,
    onAutoPickToggle: (Boolean) -> Unit,
    onChooseStreamManually: () -> Unit,
    entryFocusRequester: FocusRequester,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = NuvioTheme.spacing.xxxl,
                end = NuvioTheme.spacing.xxxl,
                top = NuvioTheme.spacing.lg,
                bottom = NuvioTheme.spacing.xl
            ),
        verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
    ) {
        Text(
            text = stringResource(
                if (autoPickEnabled) {
                    R.string.fork_detail_streams_title
                } else {
                    R.string.fork_detail_choose_stream_title
                }
            ),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = NuvioTheme.colors.TextPrimary
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(NuvioTheme.colors.BackgroundCard.copy(alpha = 0.92f))
                .border(
                    width = NuvioTheme.spacing.hairline,
                    color = NuvioTheme.colors.Border,
                    shape = cardShape
                )
                .padding(NuvioTheme.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.lg)
        ) {
            Text(
                text = stringResource(
                    if (autoPickEnabled) {
                        R.string.fork_detail_auto_pick_on
                    } else {
                        R.string.fork_detail_auto_pick_off
                    }
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = NuvioTheme.extendedColors.textSecondary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.lg),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Prominent manual choice — white pill like the hero Play button.
                Button(
                    onClick = onChooseStreamManually,
                    modifier = Modifier
                        .focusRequester(entryFocusRequester)
                        .focusProperties {
                            if (upFocusRequester != null) up = upFocusRequester
                            if (downFocusRequester != null) down = downFocusRequester
                        },
                    colors = ButtonDefaults.colors(
                        containerColor = Color.White,
                        focusedContainerColor = Color.White,
                        contentColor = Color.Black,
                        focusedContentColor = Color.Black
                    ),
                    shape = ButtonDefaults.shape(shape = RoundedCornerShape(percent = 50)),
                    border = ButtonDefaults.border(
                        focusedBorder = Border(
                            border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                            shape = RoundedCornerShape(percent = 50)
                        )
                    ),
                    scale = ButtonDefaults.scale(focusedScale = 1.05f, pressedScale = 0.97f),
                    contentPadding = PaddingValues(horizontal = NuvioTheme.spacing.xl, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.fork_detail_choose_stream_manually),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                AutoPickToggleRow(
                    checked = autoPickEnabled,
                    onToggle = { onAutoPickToggle(!autoPickEnabled) },
                    upFocusRequester = upFocusRequester,
                    downFocusRequester = downFocusRequester,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun AutoPickToggleRow(
    checked: Boolean,
    onToggle: () -> Unit,
    upFocusRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val pillShape = RoundedCornerShape(percent = 50)
    Card(
        onClick = onToggle,
        modifier = modifier
            .onFocusChanged { isFocused = it.isFocused }
            .focusProperties {
                if (upFocusRequester != null) up = upFocusRequester
                if (downFocusRequester != null) down = downFocusRequester
            }
            .semantics {
                role = Role.Switch
                toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
            },
        colors = CardDefaults.colors(
            containerColor = Color.White.copy(alpha = 0.08f),
            focusedContainerColor = Color.White.copy(alpha = 0.16f)
        ),
        shape = CardDefaults.shape(shape = pillShape),
        border = CardDefaults.border(
            border = Border(
                border = androidx.compose.foundation.BorderStroke(
                    NuvioTheme.spacing.hairline,
                    Color.White.copy(alpha = 0.28f)
                ),
                shape = pillShape
            ),
            focusedBorder = Border(
                border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                shape = pillShape
            )
        ),
        scale = CardDefaults.scale(focusedScale = 1.05f, pressedScale = 0.97f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = NuvioTheme.spacing.lg, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.md)
        ) {
            Text(
                text = stringResource(R.string.fork_auto_pick_best_stream),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = NuvioTheme.colors.TextPrimary,
                maxLines = 1
            )
            AutoPickSwitchPill(checked = checked, focused = isFocused)
        }
    }
}

@Composable
private fun AutoPickSwitchPill(checked: Boolean, focused: Boolean) {
    val knobOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 0.dp,
        animationSpec = tween(durationMillis = 150),
        label = "autoPickKnob"
    )
    Box(
        modifier = Modifier
            .width(48.dp)
            .height(26.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(
                when {
                    checked -> NuvioPrimitives.red500
                    focused -> Color.White.copy(alpha = 0.35f)
                    else -> NuvioTheme.colors.Border
                }
            )
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Spacer(modifier = Modifier.width(0.dp))
        Box(
            modifier = Modifier
                .offset(x = knobOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}
