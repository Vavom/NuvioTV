package com.nuvio.tv.fork

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Fork beta.16 (Home A): hero action buttons from the mockup — white pill
 * Play button + glass "+ My List" button under the hero synopsis. Both are
 * D-pad focusable and touch tappable via [ForkFocusableBox].
 */
@Composable
fun ForkHeroActions(
    onPlayClick: () -> Unit,
    onMyListClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ForkFocusableBox(
            onClick = onPlayClick,
            shape = RoundedCornerShape(999.dp),
            backgroundColor = Color(0xFFF4F6FB),
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = Color(0xFFE50914),
            modifier = Modifier
                .width(132.dp)
                .height(44.dp)
        ) {
            Row(
                modifier = Modifier.matchParentSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF07090F),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Play",
                    color = Color(0xFF07090F),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (onMyListClick != null) {
            ForkFocusableBox(
                onClick = onMyListClick,
                shape = RoundedCornerShape(999.dp),
                backgroundColor = Color(0xFF171D2B).copy(alpha = 0.82f),
                unfocusedBorderColor = Color(0xFF232B3D),
                focusedBorderColor = Color.White,
                modifier = Modifier
                    .width(132.dp)
                    .height(44.dp)
            ) {
                Row(
                    modifier = Modifier.matchParentSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color(0xFFF4F6FB),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "My List",
                        color = Color(0xFFF4F6FB),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
