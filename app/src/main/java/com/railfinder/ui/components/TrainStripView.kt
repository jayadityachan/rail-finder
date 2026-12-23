package com.railfinder.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
 * 3-Station Live Tracking spotlight (Previous, Current, Approaching)
 * paired with a horizontally scrollable corridor route strip.
 */
@Composable
fun ThreeStationLiveSection(
    route: TrainRoute,
    hazeState: HazeState,
    selectedStopIndex: Int,
    onStopSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val previous = route.previousStop
    val current = route.currentStop
    val approaching = route.approachingStop
    val remainingToNextKm = if (current != null && approaching != null) {
        (approaching.distanceKm - current.distanceKm).coerceAtLeast(0)
    } else {
        null
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Livery coach stripe banner
        LiquidGlassCard(
            hazeState = hazeState,
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${route.trainNumber} · ${route.livery.displayName.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (palette.isDark) palette.nightGlow else palette.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = route.trainName,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DelayBadge(delayMinutes = current?.delayMinutes ?: 0)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Authentic livery ribbon strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    palette.primary,
                                    palette.secondary,
                                    palette.accent
                                )
                            )
                        )
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MetaItem(label = "ROUTE", value = "${route.originCode} → ${route.destinationCode}")
                    MetaItem(label = "DURATION", value = route.totalDuration)
                    MetaItem(label = "AVG SPEED", value = "${route.avgSpeedKmph} km/h")
                    MetaItem(label = "DIST", value = "${route.totalDistanceKm} km")
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3-Station Spotlight: Previous | Current | Approaching
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StationFocusTile(
                label = "PREVIOUS",
                stop = previous,
                placeholderText = "Origin",
                hazeState = hazeState,
                isHero = false,
                subtitleOverride = previous?.let { "${it.distanceKm} km · PF ${it.platform}" },
                modifier = Modifier.weight(0.95f)
            )
            StationFocusTile(
                label = "CURRENT",
                stop = current,
                placeholderText = "—",
                hazeState = hazeState,
                isHero = true,
                subtitleOverride = current?.let { "PF ${it.platform} · ${it.distanceKm} km" },
                modifier = Modifier.weight(1.22f)
            )
            StationFocusTile(
                label = "APPROACHING",
                stop = approaching,
                placeholderText = "Terminus",
                hazeState = hazeState,
                isHero = false,
                subtitleOverride = if (approaching != null && remainingToNextKm != null) {
                    "+${remainingToNextKm} km · PF ${approaching.platform}"
                } else {
                    null
                },
                modifier = Modifier.weight(0.95f)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Route Corridor (${route.stops.size} Stations)",
                style = MaterialTheme.typography.titleSmall,
                color = palette.inkPrimary
            )
            Text(
                text = "${(route.progressFraction * 100).toInt()}% Complete",
                style = MaterialTheme.typography.labelMedium,
                color = if (palette.isDark) palette.nightGlow else palette.primary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Horizontal Route Scroll
        LiquidGlassCard(
            hazeState = hazeState,
            cornerRadius = 20.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                itemsIndexed(route.stops) { index, stop ->
                    HorizontalRouteNode(
                        stop = stop,
                        isFirst = index == 0,
                        isLast = index == route.stops.lastIndex,
                        isSelected = index == selectedStopIndex,
                        onClick = { onStopSelected(index) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StationFocusTile(
    label: String,
    stop: StationStop?,
    placeholderText: String,
    hazeState: HazeState,
    isHero: Boolean,
    subtitleOverride: String?,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val highlight = if (palette.isDark) palette.nightGlow else palette.primary

    val heroTint = if (isHero) {
        if (palette.isDark) palette.primary.copy(alpha = 0.40f)
        else palette.primary.copy(alpha = 0.14f)
    } else {
        null
    }

    LiquidGlassCard(
        hazeState = hazeState,
        cornerRadius = if (isHero) 22.dp else 18.dp,
        tintOverride = heroTint,
        modifier = modifier.then(
            if (isHero && palette.isDark) {
                Modifier.shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = palette.nightGlow,
                    spotColor = palette.nightGlow
                )
            } else {
                Modifier
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isHero) 12.dp else 10.dp, vertical = if (isHero) 16.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (isHero) highlight else palette.inkSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stop?.code ?: placeholderText,
                style = if (isHero) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.inkPrimary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stop?.name ?: "",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stop?.actualTime ?: "--:--",
                style = MaterialTheme.typography.titleSmall,
                color = if (isHero) highlight else palette.inkPrimary
            )
            if (subtitleOverride != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleOverride,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HorizontalRouteNode(
    stop: StationStop,
    isFirst: Boolean,
    isLast: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val activeTrack = if (palette.isDark) palette.nightGlow else palette.primary
    val mutedTrack = palette.inkSecondary.copy(alpha = 0.28f)

    val leftTrackColor = when {
        isFirst -> Color.Transparent
        stop.status == StationStatus.DEPARTED || stop.status == StationStatus.CURRENT -> activeTrack
        else -> mutedTrack
    }
    val rightTrackColor = when {
        isLast -> Color.Transparent
        stop.status == StationStatus.DEPARTED -> activeTrack
        else -> mutedTrack
    }

    val dotColor = when (stop.status) {
        StationStatus.DEPARTED -> palette.primary
        StationStatus.CURRENT -> if (palette.isDark) palette.nightGlow else palette.primary
        StationStatus.APPROACHING -> palette.accent
        StationStatus.UPCOMING -> mutedTrack
    }

    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSelected) palette.primary.copy(alpha = if (palette.isDark) 0.22f else 0.10f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stop.code,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (stop.status == StationStatus.CURRENT) FontWeight.Bold else FontWeight.SemiBold,
            color = if (stop.status == StationStatus.CURRENT) activeTrack else palette.inkPrimary
        )
        Text(
            text = stop.name,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Track rail + node dot
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .background(leftTrackColor)
            )
            Box(
                modifier = Modifier
                    .size(if (stop.status == StationStatus.CURRENT) 16.dp else 11.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .then(
                        if (stop.status == StationStatus.CURRENT) {
                            Modifier.border(
                                width = 2.dp,
                                color = if (palette.isDark) Color(0xFF0A0D12) else Color.White,
                                shape = CircleShape
                            )
                        } else {
                            Modifier
                        }
                    )
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .background(rightTrackColor)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stop.actualTime,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary
        )
        Text(
            text = "${stop.distanceKm} km · PF ${stop.platform}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary
        )
    }
}

@Composable
private fun MetaItem(label: String, value: String) {
    val palette = LocalLiveryPalette.current
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary
        )
    }
}

@Composable
fun DelayBadge(delayMinutes: Int, modifier: Modifier = Modifier) {
    val palette = LocalLiveryPalette.current
    val (label, color) = when {
        delayMinutes <= 0 -> "On Time" to palette.onTimeColor
        delayMinutes <= 10 -> "+${delayMinutes}m" to palette.delayMinorColor
        else -> "+${delayMinutes}m" to palette.delayHighColor
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.16f))
            .border(0.8.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color
        )
    }
}
