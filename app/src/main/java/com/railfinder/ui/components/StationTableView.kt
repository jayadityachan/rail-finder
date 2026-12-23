package com.railfinder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.railfinder.domain.model.StationStatus
import com.railfinder.domain.model.StationStop
import com.railfinder.domain.model.TrainRoute
import com.railfinder.ui.theme.LocalLiveryPalette
import dev.chrisbanes.haze.HazeState

/**
 * Compact timetable view displaying scheduled vs actual times, delay, platform, and distance.
 */
@Composable
fun StationTableView(
    route: TrainRoute,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current

    LiquidGlassCard(
        hazeState = hazeState,
        cornerRadius = 22.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 12.dp)) {
            // Header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    modifier = Modifier.weight(2.1f)
                )
                Text(
                    text = "SCHED",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.9f)
                )
                Text(
                    text = "ACTUAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.9f)
                )
                Text(
                    text = "PF",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.55f)
                )
                Text(
                    text = "KM",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.75f)
                )
            }

            HorizontalDivider(
                color = palette.inkSecondary.copy(alpha = 0.18f),
                thickness = 0.8.dp
            )

            route.stops.forEachIndexed { index, stop ->
                TableStopRow(
                    stop = stop,
                    isEven = index % 2 == 0
                )
                if (index < route.stops.lastIndex) {
                    HorizontalDivider(
                        color = palette.inkSecondary.copy(alpha = 0.10f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TableStopRow(
    stop: StationStop,
    isEven: Boolean
) {
    val palette = LocalLiveryPalette.current
    val highlight = if (palette.isDark) palette.nightGlow else palette.primary

    val rowBackground = when {
        stop.status == StationStatus.CURRENT ->
            palette.primary.copy(alpha = if (palette.isDark) 0.28f else 0.12f)
        isEven -> Color.Transparent
        else -> palette.inkPrimary.copy(alpha = 0.03f)
    }

    val delayColor = when {
        stop.delayMinutes <= 0 -> palette.onTimeColor
        stop.delayMinutes <= 10 -> palette.delayMinorColor
        else -> palette.delayHighColor
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(2.1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stop.code,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (stop.status == StationStatus.CURRENT) highlight else palette.inkPrimary
                )
                if (stop.status == StationStatus.CURRENT) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(highlight.copy(alpha = 0.20f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = highlight
                        )
                    }
                } else if (!stop.isCommercialHalt) {
                    Text(
                        text = "PASS",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary.copy(alpha = 0.7f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = stop.name,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = stop.scheduledTime,
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(0.9f)
        )

        Column(
            modifier = Modifier.weight(0.9f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stop.actualTime,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.inkPrimary
            )
            Text(
                text = if (stop.delayMinutes <= 0) "OT" else "+${stop.delayMinutes}m",
                style = MaterialTheme.typography.labelSmall,
                color = delayColor
            )
        }

        Text(
            text = stop.platform,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = palette.inkPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(0.55f)
        )

        Text(
            text = "${stop.distanceKm}",
            style = MaterialTheme.typography.bodySmall,
            color = palette.inkSecondary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.75f)
        )
    }
}
