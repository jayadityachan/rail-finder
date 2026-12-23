package com.railfinder.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railfinder.data.MockTrainRepository
import com.railfinder.domain.model.StationStatus
import com.railfinder.domain.model.StationStop
import com.railfinder.domain.model.TrainRoute
import com.railfinder.ui.theme.LocalLiveryPalette
import com.railfinder.ui.theme.RailFinderTheme
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

private val TableColorSpring = spring<Color>(
    dampingRatio = 0.8f,
    stiffness = Spring.StiffnessMediumLow
)

private val EmeraldLightText = Color(0xFF047857)
private val EmeraldDarkText = Color(0xFF34D399)
private val EmeraldAccent = Color(0xFF10B981)

private val AmberLightText = Color(0xFFB45309)
private val AmberDarkText = Color(0xFFFBBF24)
private val AmberAccent = Color(0xFFF59E0B)

/**
 * Full-route timetable composed of individual frosted Haze 2.3.0 glass rows.
 *
 * Each row displays:
 * - Route timeline indicator dot with live pulsing halo on the current stop
 * - Station name, code, distance, and passing/halt context
 * - Arrival / Departure times (with muted scheduled comparison when delayed)
 * - Emerald On-Time or Amber Delayed badge
 * - Platform number badge
 */
@Composable
fun RouteTableView(
    route: TrainRoute,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    selectedStopIndex: Int = route.currentStopIndex,
    onStopSelected: (Int) -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    freshnessLabel: String? = route.freshnessLabel,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null
) {
    val palette = LocalLiveryPalette.current
    val glassInput = remember(hazeState) { HazeInput.Sources(hazeState) }
    val stops = route.stops
    val onTimeCount = remember(stops) { stops.count { it.delayMinutes <= 0 } }
    val delayedCount = stops.size - onTimeCount

    val infiniteTransition = rememberInfiniteTransition(label = "tableLivePulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700),
            repeatMode = RepeatMode.Restart
        ),
        label = "tableLivePulseProgress"
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "route_summary_${route.trainNumber}") {
            RouteSummaryGlassCard(
                route = route,
                glassInput = glassInput,
                onTimeCount = onTimeCount,
                delayedCount = delayedCount,
                freshnessLabel = freshnessLabel,
                isRefreshing = isRefreshing,
                pulseProgress = pulseProgress,
                onRefresh = onRefresh
            )
        }

        item(key = "table_column_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STATION",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        letterSpacing = 1.1.sp
                    ),
                    color = palette.inkSecondary,
                    modifier = Modifier.weight(1.9f)
                )
                Text(
                    text = "ARR / DEP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        letterSpacing = 1.0.sp
                    ),
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1.05f)
                )
                Text(
                    text = "STATUS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        letterSpacing = 1.0.sp
                    ),
                    color = palette.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1.0f)
                )
                Text(
                    text = "PF",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        letterSpacing = 1.0.sp
                    ),
                    color = palette.inkSecondary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.55f)
                )
            }
        }

        itemsIndexed(
            items = stops,
            key = { index, stop -> "${route.trainNumber}_${index}_${stop.code}" }
        ) { index, stop ->
            RouteGlassRow(
                stop = stop,
                isOrigin = index == 0,
                isTerminus = index == stops.lastIndex,
                isSelected = index == selectedStopIndex,
                glassInput = glassInput,
                pulseProgress = pulseProgress,
                onClick = { onStopSelected(index) }
            )
        }
    }
}

@Composable
private fun RouteSummaryGlassCard(
    route: TrainRoute,
    glassInput: HazeInput,
    onTimeCount: Int,
    delayedCount: Int,
    freshnessLabel: String?,
    isRefreshing: Boolean,
    pulseProgress: Float,
    onRefresh: (() -> Unit)?
) {
    val palette = LocalLiveryPalette.current
    val shape = remember { RoundedCornerShape(22.dp) }
    val targetTint = if (palette.isDark) {
        palette.glassTint.copy(alpha = 0.56f)
    } else {
        Color.White.copy(alpha = 0.52f)
    }
    val animatedTint = animateColorAsState(
        targetValue = targetTint,
        animationSpec = TableColorSpring,
        label = "summaryGlassTint"
    )
    val animatedEdge = animateColorAsState(
        targetValue = palette.glassEdge.copy(alpha = if (palette.isDark) 0.34f else 0.62f),
        animationSpec = TableColorSpring,
        label = "summaryGlassEdge"
    )
    val glassStyle = remember(shape) {
        GlassStyle.regular.then {
            tint(animatedTint.value)
            shape(shape)
        }
    }

    val highlight = if (palette.isDark) palette.nightGlow else palette.primary
    val emeraldText = if (palette.isDark) EmeraldDarkText else EmeraldLightText
    val amberText = if (palette.isDark) AmberDarkText else AmberLightText

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .hazeGlass(input = glassInput, style = glassStyle)
            .border(width = 0.8.dp, color = animatedEdge.value, shape = shape)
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
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.9.sp),
                        color = highlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = route.trainName,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${route.stops.size} Stops",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.inkPrimary.copy(alpha = if (palette.isDark) 0.10f else 0.06f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
                if (onRefresh != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    CompactGlassRefreshButton(
                        isRefreshing = isRefreshing,
                        pulseProgress = pulseProgress,
                        onClick = onRefresh
                    )
                }
            }

            if (!freshnessLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                FreshnessIndicatorChip(
                    label = freshnessLabel,
                    isLive = route.isLive
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Authentic livery ribbon strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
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

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SummaryMetric(
                    label = "CORRIDOR",
                    value = "${route.originCode} → ${route.destinationCode}"
                )
                SummaryMetric(
                    label = "DURATION",
                    value = route.totalDuration
                )
                SummaryMetric(
                    label = "ON TIME",
                    value = "$onTimeCount",
                    valueColor = emeraldText
                )
                SummaryMetric(
                    label = "DELAYED",
                    value = "$delayedCount",
                    valueColor = if (delayedCount > 0) amberText else palette.inkSecondary
                )
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    valueColor: Color? = null
) {
    val palette = LocalLiveryPalette.current
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                letterSpacing = 0.8.sp
            ),
            color = palette.inkSecondary
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = valueColor ?: palette.inkPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun RouteGlassRow(
    stop: StationStop,
    isOrigin: Boolean,
    isTerminus: Boolean,
    isSelected: Boolean,
    glassInput: HazeInput,
    pulseProgress: Float,
    onClick: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val isCurrent = stop.status == StationStatus.CURRENT
    val isDeparted = stop.status == StationStatus.DEPARTED
    val isApproaching = stop.status == StationStatus.APPROACHING

    val highlight = if (palette.isDark) palette.nightGlow else palette.primary
    val rowShape = remember { RoundedCornerShape(18.dp) }

    val targetTint = when {
        isCurrent && palette.isDark -> blendColor(palette.glassTint, palette.primary, 0.34f).copy(alpha = 0.62f)
        isCurrent -> blendColor(Color.White, palette.primary, 0.14f).copy(alpha = 0.68f)
        isSelected && palette.isDark -> blendColor(palette.glassTint, palette.nightGlow, 0.12f).copy(alpha = 0.56f)
        isSelected -> blendColor(Color.White, palette.primary, 0.08f).copy(alpha = 0.60f)
        palette.isDark -> palette.glassTint.copy(alpha = 0.44f)
        else -> Color.White.copy(alpha = 0.44f)
    }
    val animatedTint = animateColorAsState(
        targetValue = targetTint,
        animationSpec = TableColorSpring,
        label = "rowGlassTint"
    )

    val targetEdge = when {
        isCurrent -> highlight.copy(alpha = if (palette.isDark) 0.72f else 0.55f)
        isSelected -> highlight.copy(alpha = if (palette.isDark) 0.48f else 0.38f)
        else -> palette.glassEdge.copy(alpha = if (palette.isDark) 0.24f else 0.54f)
    }
    val animatedEdge = animateColorAsState(
        targetValue = targetEdge,
        animationSpec = TableColorSpring,
        label = "rowGlassEdge"
    )

    val rowStyle = remember(rowShape) {
        GlassStyle.regular.then {
            tint(animatedTint.value)
            shape(rowShape)
        }
    }

    val dotColor = when {
        isCurrent -> highlight
        isApproaching -> palette.accent
        isDeparted -> palette.primary
        else -> palette.inkSecondary.copy(alpha = 0.45f)
    }

    val (arrivalText, departureText) = remember(stop.actualTime, stop.haltMinutes, stop.isCommercialHalt, isOrigin, isTerminus) {
        resolveArrivalDeparture(
            stop = stop,
            isOrigin = isOrigin,
            isTerminus = isTerminus
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .hazeGlass(input = glassInput, style = rowStyle)
            .border(
                width = if (isCurrent) 1.1.dp else 0.75.dp,
                color = animatedEdge.value,
                shape = rowShape
            )
            .clip(rowShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Station timeline dot + Station name / code
            Row(
                modifier = Modifier.weight(1.9f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(18.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        if (isCurrent) {
                            drawCircle(
                                color = dotColor.copy(alpha = (1f - pulseProgress) * 0.52f),
                                radius = 4.2.dp.toPx() + pulseProgress * 4.2.dp.toPx(),
                                center = center
                            )
                            drawCircle(
                                color = dotColor,
                                radius = 4.5.dp.toPx(),
                                center = center
                            )
                            drawCircle(
                                color = if (palette.isDark) Color(0xFF0A0D12) else Color.White,
                                radius = 1.9.dp.toPx(),
                                center = center
                            )
                        } else if (isDeparted) {
                            drawCircle(
                                color = dotColor,
                                radius = 3.8.dp.toPx(),
                                center = center
                            )
                        } else {
                            drawCircle(
                                color = dotColor,
                                radius = 3.8.dp.toPx(),
                                center = center,
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                            if (isApproaching) {
                                drawCircle(
                                    color = dotColor,
                                    radius = 1.5.dp.toPx(),
                                    center = center
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = stop.code,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = if (isCurrent) highlight else palette.inkPrimary,
                            maxLines = 1
                        )
                        if (isCurrent) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(highlight.copy(alpha = if (palette.isDark) 0.22f else 0.14f))
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.sp,
                                        letterSpacing = 0.6.sp
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    color = highlight
                                )
                            }
                        } else if (!stop.isCommercialHalt) {
                            Text(
                                text = "PASS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.sp,
                                    letterSpacing = 0.5.sp
                                ),
                                color = palette.inkSecondary.copy(alpha = 0.72f)
                            )
                        } else if (stop.day > 1) {
                            Text(
                                text = "D${stop.day}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = palette.inkSecondary.copy(alpha = 0.78f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(1.dp))

                    Text(
                        text = stop.name,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 15.sp
                        ),
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        color = palette.inkPrimary.copy(alpha = if (isDeparted) 0.78f else 0.96f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = "${stop.distanceKm} km",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = palette.inkSecondary.copy(alpha = 0.80f),
                        maxLines = 1
                    )
                }
            }

            // Arrival / Departure column
            Column(
                modifier = Modifier.weight(1.05f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = arrivalText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        lineHeight = 14.sp
                    ),
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    color = palette.inkPrimary,
                    maxLines = 1
                )
                Text(
                    text = departureText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    ),
                    color = palette.inkSecondary,
                    maxLines = 1
                )
                if (stop.delayMinutes > 0) {
                    Text(
                        text = stop.scheduledTime,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = palette.inkSecondary.copy(alpha = 0.62f),
                        textDecoration = TextDecoration.LineThrough,
                        maxLines = 1
                    )
                }
            }

            // On-Time emerald or Delayed amber badge
            Box(
                modifier = Modifier.weight(1.0f),
                contentAlignment = Alignment.Center
            ) {
                StatusTimingBadge(
                    delayMinutes = stop.delayMinutes,
                    isDark = palette.isDark
                )
            }

            // Platform number pill
            Box(
                modifier = Modifier.weight(0.55f),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            palette.inkPrimary.copy(alpha = if (palette.isDark) 0.12f else 0.07f)
                        )
                        .border(
                            width = 0.6.dp,
                            color = palette.glassEdge.copy(alpha = if (palette.isDark) 0.25f else 0.45f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "P${stop.platform}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.inkPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusTimingBadge(
    delayMinutes: Int,
    isDark: Boolean
) {
    val isOnTime = delayMinutes <= 0
    val accent = if (isOnTime) EmeraldAccent else AmberAccent
    val textColor = when {
        isOnTime && isDark -> EmeraldDarkText
        isOnTime -> EmeraldLightText
        isDark -> AmberDarkText
        else -> AmberLightText
    }
    val label = if (isOnTime) "On Time" else "+${delayMinutes}m"

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = if (isDark) 0.20f else 0.14f))
            .border(
                width = 0.75.dp,
                color = accent.copy(alpha = if (isDark) 0.48f else 0.40f),
                shape = RoundedCornerShape(50)
            )
            .padding(horizontal = 7.dp, vertical = 3.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold
            ),
            color = textColor,
            maxLines = 1
        )
    }
}

private fun resolveArrivalDeparture(
    stop: StationStop,
    isOrigin: Boolean,
    isTerminus: Boolean
): Pair<String, String> = when {
    isOrigin -> "Origin" to stop.actualTime
    isTerminus -> stop.actualTime to "End"
    !stop.isCommercialHalt || stop.haltMinutes <= 0 -> "Pass" to stop.actualTime
    else -> stop.actualTime to addMinutesToClock(stop.actualTime, stop.haltMinutes)
}

private fun addMinutesToClock(time: String, minutesToAdd: Int): String {
    val parts = time.split(":")
    if (parts.size != 2) return time
    val hour = parts[0].toIntOrNull() ?: return time
    val minute = parts[1].toIntOrNull() ?: return time
    val totalMinutes = ((hour * 60 + minute + minutesToAdd) % (24 * 60) + (24 * 60)) % (24 * 60)
    val newHour = totalMinutes / 60
    val newMinute = totalMinutes % 60
    return "${newHour.toString().padStart(2, '0')}:${newMinute.toString().padStart(2, '0')}"
}

private fun blendColor(base: Color, overlay: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    val inv = 1f - t
    return Color(
        red = base.red * inv + overlay.red * t,
        green = base.green * inv + overlay.green * t,
        blue = base.blue * inv + overlay.blue * t,
        alpha = 1f
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun RouteTableViewDayPreview() {
    val route = MockTrainRepository.vandeBharat22301
    val hazeState = rememberHazeState()
    RailFinderTheme(livery = route.livery, darkTheme = false) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFB7D0EC), Color(0xFFE7EDF5), Color(0xFFF2ECE6))
                        )
                    )
                    .hazeSource(hazeState)
            )
            RouteTableView(
                route = route,
                hazeState = hazeState
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 760)
@Composable
private fun RouteTableViewNightPreview() {
    val route = MockTrainRepository.rajdhani12301
    val hazeState = rememberHazeState()
    RailFinderTheme(livery = route.livery, darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF070B14), Color(0xFF141E30), Color(0xFF0A0D12))
                        )
                    )
                    .hazeSource(hazeState)
            )
            RouteTableView(
                route = route,
                hazeState = hazeState
            )
        }
    }
}
