package com.nuvio.tv.fork

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/**
 * Fork addition (Home A): ONE slim row of small streaming-service logo
 * pills, rendered directly under the home hero and above Continue Watching.
 * The actual logo artwork is centred inside each pill with padding on all
 * sides (ContentScale.Fit, never cropped), and the pill background matches
 * the artwork background so nothing looks clipped by the rounded corners.
 * Pills are buttons: D-pad select or touch tap opens the service page.
 */
@Composable
fun ServicePillRow(
    onServiceClick: (StreamingService) -> Unit,
    modifier: Modifier = Modifier
) {
    ForkPillRail(
        modifier = modifier.height(44.dp),
        horizontalPadding = 4.dp,
        verticalPadding = 4.dp,
        spacing = 10.dp,
        fadeWidth = 48.dp
    ) {
        items(ForkStreamingServices, key = { it.key }) { service ->
            ForkFocusableBox(
                onClick = { onServiceClick(service) },
                shape = RoundedCornerShape(10.dp),
                backgroundColor = service.pillBackground,
                modifier = Modifier
                    .width(100.dp)
                    .height(36.dp)
            ) {
                Image(
                    painter = painterResource(service.logoRes),
                    contentDescription = service.displayName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
