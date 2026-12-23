package com.railfinder.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railfinder.data.MockTrainRepository
import com.railfinder.domain.model.StationStatus
import com.railfinder.domain.model.StationStop
import com.railfinder.domain.model.TrainLivery
import com.railfinder.domain.model.TrainRoute
import com.railfinder.ui.theme.LocalLiveryPalette
import com.railfinder.ui.theme.RailFinderTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val TrackStripHeight = 168.dp
private val StationMarkerAreaHeight = 148.dp
private val TrainCanvasAnchorFraction = 0.50f

/**
 * Interactive full-route live track view following the Rail Finder sketch layout:
 * - Horizontally scrollable [LazyRow] containing every [StationStop] on the route so
 *   passengers can scroll right to preview all upcoming stations (or left for departed stops).
 * - Minimalist station markers/poles directly above the track with station name, hairline
 *   divider, and scheduled/live time.
 * - By default, auto-centers the viewport on the train's live position showing
 *   Previous Station (left), Current Station (center), and Approaching Station (right).
 * - Positions [RealisticTrainCanvas] in the same coordinate space as the route stations,
 *   smoothly interpolated between `currentStopIndex` and `approachingStop` via
 *   [liveProgressFraction], accompanied by a subtle pulsing live status indicator.
 * - Displays a floating liquid-glass "Back to Live" pill whenever the user scrolls away,
 *   which springs smoothly back to the train's current position.
 */
@Composable
fun LiveTrackView(
    route: TrainRoute,
    hazeState: HazeState,
    selectedStopIndex: Int,
    onStopSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    liveProgressFraction: Float = route.segmentProgressFraction ?: 0f,
    trainSpeedKmh: Float = route.effectiveSpeedKmph,
    freshnessLabel: String? = route.freshnessLabel,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null
) {
    val palette = LocalLiveryPalette.current
    val stops = route.stops
    val currentStopIndex = route.currentStopIndex.coerceIn(0, stops.lastIndex.coerceAtLeast(0))
    val currentStop = route.currentStop
    val safeSelectedIndex = selectedStopIndex.coerceIn(0, stops.lastIndex.coerceAtLeast(0))
    val selectedStop = stops.getOrNull(safeSelectedIndex)

    val clampedProgress = if (currentStopIndex >= stops.lastIndex) {
        0f
    } else {
        liveProgressFraction.coerceIn(0f, 1f)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = clampedProgress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "liveSegmentProgress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "livePulse")
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1700),
            repeatMode = RepeatMode.Restart
        ),
        label = "livePulseProgress"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // Livery coach stripe & live status header card
        LiquidGlassCard(
            hazeState = hazeState,
            cornerRadius = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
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
                    Spacer(modifier = Modifier.width(8.dp))
                    DelayBadge(delayMinutes = currentStop?.delayMinutes ?: 0)
                    if (onRefresh != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        CompactGlassRefreshButton(
                            isRefreshing = isRefreshing,
                            pulseProgress = pulseProgress,
                            onClick = onRefresh
                        )
                    }
                }

                if (!route.statusText.isNullOrBlank() || !freshnessLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = route.statusText.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = palette.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!freshnessLabel.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            FreshnessIndicatorChip(
                                label = freshnessLabel,
                                isLive = route.isLive
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Authentic livery ribbon strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiveStatusPill(
                        speedKmh = trainSpeedKmh,
                        isLive = route.isLive,
                        liveStatus = route.liveStatus,
                        pulseProgress = pulseProgress
                    )
                    TrackMetaItem(
                        label = "ROUTE",
                        value = "${route.originCode} → ${route.destinationCode}"
                    )
                    TrackMetaItem(
                        label = "DISTANCE",
                        value = "${currentStop?.distanceKm ?: 0}/${route.totalDistanceKm} km"
                    )
                    TrackMetaItem(
                        label = "PROGRESS",
                        value = "${(route.progressFraction * 100).toInt()}%"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Full-bleed live scrollable track + station poles + RealisticTrainCanvas
        if (stops.isNotEmpty()) {
            LiveScrollableTrackStage(
                route = route,
                currentStopIndex = currentStopIndex,
                selectedStopIndex = safeSelectedIndex,
                animatedProgress = animatedProgress,
                trainSpeedKmh = trainSpeedKmh,
                pulseProgress = pulseProgress,
                onStopSelected = onStopSelected
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Minimalist route swipe hint & legend
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Swipe track to view all ${stops.size} stations",
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(
                    color = palette.primary,
                    label = "Prev"
                )
                LegendDot(
                    color = if (palette.isDark) palette.nightGlow else palette.primary,
                    label = "Live",
                    ringed = true
                )
                LegendDot(
                    color = palette.accent,
                    label = "Next"
                )
            }
        }

        // Selected station preview card (defaults to Current station, updates on tap)
        if (selectedStop != null) {
            Spacer(modifier = Modifier.height(12.dp))
            SelectedStationPreviewCard(
                stop = selectedStop,
                stopIndex = safeSelectedIndex,
                currentStop = currentStop,
                totalStops = stops.size,
                hazeState = hazeState,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun LiveScrollableTrackStage(
    route: TrainRoute,
    currentStopIndex: Int,
    selectedStopIndex: Int,
    animatedProgress: Float,
    trainSpeedKmh: Float,
    pulseProgress: Float,
    onStopSelected: (Int) -> Unit
) {
    val palette = LocalLiveryPalette.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val trackHazeState = rememberHazeState()
    val stops = route.stops

    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = currentStopIndex,
        initialFirstVisibleItemScrollOffset = 0
    )

    val skyTopColor = remember(route.livery, palette.isDark) {
        resolveSkyTopColor(route.livery, palette.isDark)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds()
    ) {
        val viewportWidth = maxWidth
        val slotWidth = (viewportWidth / 3f).coerceAtLeast(108.dp)
        val sidePadding = ((viewportWidth - slotWidth) / 2f).coerceAtLeast(0.dp)

        val viewportWidthPx = with(density) { viewportWidth.toPx() }
        val slotWidthPx = with(density) { slotWidth.toPx() }
        val sidePaddingPx = with(density) { sidePadding.toPx() }
        val liveTrainWorldX = (currentStopIndex + animatedProgress) * slotWidthPx + slotWidthPx / 2f

        val latestSlotWidthPx by rememberUpdatedState(slotWidthPx)
        val latestViewportWidthPx by rememberUpdatedState(viewportWidthPx)
        val latestSidePaddingPx by rememberUpdatedState(sidePaddingPx)
        val latestLiveTrainWorldX by rememberUpdatedState(liveTrainWorldX)
        val latestCurrentStopIndex by rememberUpdatedState(currentStopIndex)
        val latestAnimatedProgress by rememberUpdatedState(animatedProgress)

        // Snap directly to the train's live position on initial render, live update, or train switch
        LaunchedEffect(route.trainNumber, route.isLive, currentStopIndex, slotWidthPx.roundToInt()) {
            if (slotWidthPx > 0f) {
                val targetOffset = (animatedProgress * slotWidthPx).roundToInt()
                listState.scrollToItem(
                    index = currentStopIndex,
                    scrollOffset = targetOffset
                )
            }
        }

        // Compute horizontal pixel distance between the train's live center and viewport center
        val deltaFromLivePx by remember {
            derivedStateOf {
                val layoutInfo = listState.layoutInfo
                val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()
                val originX = if (firstVisible != null) {
                    (firstVisible.offset - layoutInfo.viewportStartOffset) -
                        (firstVisible.index * latestSlotWidthPx)
                } else {
                    latestSidePaddingPx -
                        (latestCurrentStopIndex + latestAnimatedProgress) * latestSlotWidthPx
                }
                val liveCenterInViewport = originX + latestLiveTrainWorldX
                liveCenterInViewport - (latestViewportWidthPx / 2f)
            }
        }

        val isScrolledAway by remember {
            derivedStateOf {
                abs(deltaFromLivePx) > latestSlotWidthPx * 0.32f
            }
        }

        val isTrainToLeft by remember {
            derivedStateOf { deltaFromLivePx < 0f }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            // HazeSource wraps the continuous track backdrop, train canvas, and LazyRow
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .hazeSource(state = trackHazeState)
            ) {
                // Soft sky transition blending the station poles directly into the train sky horizon
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(StationMarkerAreaHeight + 1.dp)
                        .align(Alignment.TopStart)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    skyTopColor.copy(alpha = if (palette.isDark) 0.42f else 0.36f),
                                    skyTopColor
                                )
                            )
                        )
                )

                // Continuous scenic sky, OHE catenary wires, sleepers, and steel rail
                TrackCorridorBackdrop(
                    livery = route.livery,
                    isNightMode = palette.isDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(TrackStripHeight)
                        .align(Alignment.BottomStart)
                )

                // RealisticTrainCanvas anchored in the exact world coordinate space as the LazyRow stops
                val trainAnchorPx = viewportWidthPx * TrainCanvasAnchorFraction
                RealisticTrainCanvas(
                    livery = route.livery,
                    isNightMode = palette.isDark,
                    speedKmh = trainSpeedKmh,
                    modifier = Modifier
                        .width(viewportWidth)
                        .height(TrackStripHeight)
                        .align(Alignment.BottomStart)
                        .graphicsLayer {
                            val layoutInfo = listState.layoutInfo
                            val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()
                            val originX = if (firstVisible != null) {
                                (firstVisible.offset - layoutInfo.viewportStartOffset) -
                                    (firstVisible.index * latestSlotWidthPx)
                            } else {
                                latestSidePaddingPx -
                                    (latestCurrentStopIndex + latestAnimatedProgress) * latestSlotWidthPx
                            }
                            val liveCenterInViewport = originX + latestLiveTrainWorldX
                            translationX = liveCenterInViewport - trainAnchorPx
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            // Soft horizontal edge feathering so the train blends seamlessly into
                            // the continuous corridor backdrop when panned past either edge.
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.Transparent,
                                        0.03f to Color.Black,
                                        0.94f to Color.Black,
                                        1.00f to Color.Transparent
                                    ),
                                    startX = 0f,
                                    endX = size.width
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                )

                // Subtle pulsing live position anchor dot gliding along the railhead with the train
                LiveRailAnchorMarker(
                    pulseProgress = pulseProgress,
                    isNightMode = palette.isDark,
                    modifier = Modifier
                        .size(26.dp)
                        .align(Alignment.BottomStart)
                        .graphicsLayer {
                            val layoutInfo = listState.layoutInfo
                            val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()
                            val originX = if (firstVisible != null) {
                                (firstVisible.offset - layoutInfo.viewportStartOffset) -
                                    (firstVisible.index * latestSlotWidthPx)
                            } else {
                                latestSidePaddingPx -
                                    (latestCurrentStopIndex + latestAnimatedProgress) * latestSlotWidthPx
                            }
                            val liveCenterInViewport = originX + latestLiveTrainWorldX
                            translationX = liveCenterInViewport - (size.width / 2f)
                            translationY = -(TrackStripHeight.toPx() * 0.145f - size.height / 2f)
                        }
                )

                // Horizontally scrollable LazyRow covering both station poles and the track strip
                // so passengers can swipe anywhere across the scene to browse all route stations.
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = sidePadding),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val hasExplicitApproaching = stops.any { it.status == StationStatus.APPROACHING }
                    itemsIndexed(
                        items = stops,
                        key = { index, stop -> "${route.trainNumber}_${index}_${stop.code}" }
                    ) { index, stop ->
                        val isPrevious = index == currentStopIndex - 1
                        val isCurrent = index == currentStopIndex
                        val isApproaching = if (hasExplicitApproaching) {
                            stop.status == StationStatus.APPROACHING
                        } else {
                            index == currentStopIndex + 1
                        }

                        StationCorridorSlot(
                            stop = stop,
                            width = slotWidth,
                            isPrevious = isPrevious,
                            isCurrent = isCurrent,
                            isApproaching = isApproaching,
                            isSelected = index == selectedStopIndex,
                            pulseProgress = pulseProgress,
                            onClick = { onStopSelected(index) }
                        )
                    }
                }
            }

            // Floating liquid-glass "Back to Live" pill shown whenever the user scrolls away
            AnimatedVisibility(
                visible = isScrolledAway,
                enter = fadeIn(tween(220)) +
                    scaleIn(
                        initialScale = 0.88f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) +
                    slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                exit = fadeOut(tween(160)) +
                    scaleOut(targetScale = 0.9f) +
                    slideOutVertically(targetOffsetY = { it / 2 }),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
            ) {
                BackToLivePill(
                    hazeState = trackHazeState,
                    pointLeft = isTrainToLeft,
                    pulseProgress = pulseProgress,
                    onClick = {
                        coroutineScope.launch {
                            val layoutInfo = listState.layoutInfo
                            val firstVisible = layoutInfo.visibleItemsInfo.firstOrNull()
                                ?: return@launch
                            val originX = (firstVisible.offset - layoutInfo.viewportStartOffset) -
                                (firstVisible.index * latestSlotWidthPx)
                            val liveCenterInViewport = originX + latestLiveTrainWorldX
                            val deltaPx = liveCenterInViewport - (latestViewportWidthPx / 2f)
                            if (abs(deltaPx) > 1f) {
                                listState.animateScrollBy(
                                    value = deltaPx,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun StationCorridorSlot(
    stop: StationStop,
    width: Dp,
    isPrevious: Boolean,
    isCurrent: Boolean,
    isApproaching: Boolean,
    isSelected: Boolean,
    pulseProgress: Float,
    onClick: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val highlight = if (palette.isDark) palette.nightGlow else palette.primary

    val roleLabel = when {
        isCurrent -> "CURRENT"
        isPrevious -> "PREV"
        isApproaching -> "APPROACHING"
        stop.status == StationStatus.DEPARTED -> "PASSED"
        else -> "PF ${stop.platform}"
    }

    val roleColor = when {
        isCurrent -> highlight
        isApproaching -> palette.accent
        isPrevious -> palette.inkSecondary
        else -> palette.inkSecondary.copy(alpha = 0.72f)
    }

    val markerColor = when {
        isCurrent -> highlight
        isApproaching -> palette.accent
        stop.status == StationStatus.DEPARTED -> palette.primary
        else -> palette.inkSecondary.copy(alpha = 0.48f)
    }

    val nameColor = when {
        isCurrent -> palette.inkPrimary
        isPrevious || isApproaching -> palette.inkPrimary.copy(alpha = 0.90f)
        else -> palette.inkSecondary
    }

    val timeColor = when {
        isCurrent -> highlight
        isApproaching -> palette.inkPrimary
        else -> palette.inkSecondary
    }

    Column(
        modifier = Modifier.width(width),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Clickable upper station label + minimalist marker pole
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(StationMarkerAreaHeight)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(
                    if (isSelected && !isCurrent) {
                        palette.primary.copy(alpha = if (palette.isDark) 0.14f else 0.06f)
                    } else {
                        Color.Transparent
                    }
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Subtle role tag (with live pulse dot on Current station)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.height(14.dp)
            ) {
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(highlight.copy(alpha = 0.65f + 0.35f * (1f - pulseProgress)))
                    )
                }
                Text(
                    text = roleLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 0.7.sp
                    ),
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    color = roleColor,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Station name (2 lines max, fixed min-height keeps all dashes/poles aligned)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stop.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = if (isCurrent) 12.5.sp else 11.5.sp,
                        lineHeight = 14.5.sp
                    ),
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    color = nameColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Minimalist hairline dash matching the hand-drawn sketch
            Box(
                modifier = Modifier
                    .width(if (isCurrent) 42.dp else 30.dp)
                    .height(if (isCurrent) 1.5.dp else 1.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(
                        if (isCurrent) highlight.copy(alpha = 0.85f)
                        else palette.inkSecondary.copy(alpha = 0.35f)
                    )
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Time display: live/actual time + subtle scheduled comparison when delayed
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stop.actualTime,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    color = timeColor,
                    maxLines = 1
                )
                if (stop.delayMinutes > 0) {
                    Text(
                        text = stop.scheduledTime,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = palette.inkSecondary.copy(alpha = 0.65f),
                        textDecoration = TextDecoration.LineThrough,
                        maxLines = 1
                    )
                }
            }

            // Secondary subtle station code / delay cue
            Text(
                text = if (stop.delayMinutes > 0) {
                    "${stop.code} · +${stop.delayMinutes}m"
                } else {
                    "${stop.code} · ${stop.distanceKm} km"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = if (stop.delayMinutes > 10) {
                    palette.delayHighColor
                } else if (stop.delayMinutes > 0) {
                    palette.delayMinorColor
                } else {
                    palette.inkSecondary.copy(alpha = 0.7f)
                },
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Minimalist station marker circle & vertical pole anchoring down to the track
            Canvas(
                modifier = Modifier
                    .width(28.dp)
                    .weight(1f)
            ) {
                val centerX = size.width / 2f
                val circleCenterY = 14.dp.toPx()
                val ringRadius = if (isCurrent) 5.8.dp.toPx() else 4.2.dp.toPx()
                val poleStrokeWidth = if (isCurrent) 2.dp.toPx() else 1.25.dp.toPx()

                // Pulsing halo ring around Current station marker
                if (isCurrent) {
                    val haloRadius = ringRadius + pulseProgress * 7.5.dp.toPx()
                    val haloAlpha = (1f - pulseProgress) * if (palette.isDark) 0.55f else 0.42f
                    drawCircle(
                        color = markerColor.copy(alpha = haloAlpha),
                        radius = haloRadius,
                        center = Offset(centerX, circleCenterY),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                // Vertical pole connecting marker head straight down to the track horizon
                drawLine(
                    color = markerColor.copy(
                        alpha = when {
                            isCurrent -> 0.92f
                            isPrevious || isApproaching -> 0.68f
                            else -> 0.42f
                        }
                    ),
                    start = Offset(centerX, circleCenterY + ringRadius),
                    end = Offset(centerX, size.height),
                    strokeWidth = poleStrokeWidth,
                    cap = StrokeCap.Round
                )

                // Station marker circle head
                if (isCurrent || stop.status == StationStatus.DEPARTED) {
                    drawCircle(
                        color = markerColor,
                        radius = ringRadius,
                        center = Offset(centerX, circleCenterY)
                    )
                    if (isCurrent) {
                        drawCircle(
                            color = if (palette.isDark) Color(0xFF0A0D12) else Color.White,
                            radius = ringRadius * 0.44f,
                            center = Offset(centerX, circleCenterY)
                        )
                    }
                } else {
                    drawCircle(
                        color = if (palette.isDark) Color(0xFF0D1424) else Color.White,
                        radius = ringRadius,
                        center = Offset(centerX, circleCenterY)
                    )
                    drawCircle(
                        color = markerColor,
                        radius = ringRadius,
                        center = Offset(centerX, circleCenterY),
                        style = Stroke(width = 1.7.dp.toPx())
                    )
                    if (isApproaching) {
                        drawCircle(
                            color = markerColor,
                            radius = ringRadius * 0.36f,
                            center = Offset(centerX, circleCenterY)
                        )
                    }
                }
            }
        }

        // Transparent lower hit region overlapping the track & train so users can swipe
        // horizontally anywhere on the train or track to browse route stations.
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(TrackStripHeight)
        )
    }
}

/**
 * Seamless sky, catenary wires, ballast bed, and steel rail extending behind and beyond
 * [RealisticTrainCanvas] so scrolling past the train reveals continuous railway infrastructure.
 * Vertical anchor proportions match `RealisticTrainCanvas.kt`.
 */
@Composable
private fun TrackCorridorBackdrop(
    livery: TrainLivery,
    isNightMode: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val contactWireY = h * 0.135f
        val messengerWireY = h * 0.055f
        val railTopY = h * 0.855f
        val railHeight = (h * 0.028f).coerceAtLeast(3.8f)

        // Matching sky backdrop
        val skyBrush = if (isNightMode) {
            Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF070B14),
                    Color(0xFF0D1424),
                    Color(0xFF172238),
                    Color(0xFF1D2434)
                ),
                startY = 0f,
                endY = railTopY
            )
        } else {
            val tintTop = resolveSkyTopColor(livery, isNightMode = false)
            Brush.verticalGradient(
                colors = listOf(
                    tintTop,
                    Color(0xFFDDE8F4),
                    Color(0xFFF2ECE6)
                ),
                startY = 0f,
                endY = railTopY
            )
        }
        drawRect(brush = skyBrush, size = Size(w, railTopY + h * 0.04f))

        // Subtle starlight continuation in night mode
        if (isNightMode) {
            val starCoords = listOf(
                0.08f to 0.10f, 0.24f to 0.07f, 0.39f to 0.14f, 0.54f to 0.08f,
                0.69f to 0.12f, 0.84f to 0.09f, 0.16f to 0.24f, 0.77f to 0.22f
            )
            starCoords.forEachIndexed { idx, (sx, sy) ->
                drawCircle(
                    color = Color(0xFFEAF2FF).copy(alpha = if (idx % 2 == 0) 0.38f else 0.22f),
                    radius = if (idx % 3 == 0) 1.4f else 0.9f,
                    center = Offset(sx * w, sy * h)
                )
            }
        }

        // Continuous OHE catenary messenger & energized contact wires
        val wireColor = if (isNightMode) Color(0xFF6B7B94) else Color(0xFF3E4652)
        drawLine(
            color = wireColor.copy(alpha = 0.72f),
            start = Offset(0f, messengerWireY),
            end = Offset(w, messengerWireY),
            strokeWidth = 1.2f
        )
        drawLine(
            color = wireColor,
            start = Offset(0f, contactWireY),
            end = Offset(w, contactWireY),
            strokeWidth = 1.8f
        )
        drawLine(
            color = if (isNightMode) Color(0xFFAABBD6).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.4f),
            start = Offset(0f, contactWireY - 0.8f),
            end = Offset(w, contactWireY - 0.8f),
            strokeWidth = 0.7f
        )

        // Matching crushed-stone ballast embankment
        drawRect(
            brush = Brush.verticalGradient(
                colors = if (isNightMode) {
                    listOf(Color(0xFF171B22), Color(0xFF111419), Color(0xFF0B0D11))
                } else {
                    listOf(Color(0xFF7D7872), Color(0xFF635E58), Color(0xFF4C4742))
                },
                startY = railTopY,
                endY = h
            ),
            topLeft = Offset(0f, railTopY),
            size = Size(w, h - railTopY)
        )

        // Matching static sleeper silhouettes for regions outside the train canvas
        val sleeperTopY = railTopY + railHeight * 0.72f
        val sleeperHeight = (h * 0.044f).coerceAtLeast(5.5f)
        val sleeperSpacing = w * 0.048f
        val sleeperWidth = sleeperSpacing * 0.42f
        val sleeperCount = (w / sleeperSpacing).toInt() + 2
        for (i in 0..sleeperCount) {
            val sx = i * sleeperSpacing
            val path = Path().apply {
                moveTo(sx + sleeperWidth * 0.12f, sleeperTopY)
                lineTo(sx + sleeperWidth * 0.88f, sleeperTopY)
                lineTo(sx + sleeperWidth, sleeperTopY + sleeperHeight)
                lineTo(sx, sleeperTopY + sleeperHeight)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.verticalGradient(
                    colors = if (isNightMode) {
                        listOf(Color(0xFF282D36), Color(0xFF181C22))
                    } else {
                        listOf(Color(0xFFA09990), Color(0xFF6B655D))
                    },
                    startY = sleeperTopY,
                    endY = sleeperTopY + sleeperHeight
                )
            )
        }

        // Steel rail web & bright specular railhead
        drawRect(
            brush = Brush.verticalGradient(
                colors = if (isNightMode) {
                    listOf(Color(0xFF4E5868), Color(0xFF222730), Color(0xFF161A20))
                } else {
                    listOf(Color(0xFF9EA6B0), Color(0xFF5D626A), Color(0xFF3E3B38))
                },
                startY = railTopY,
                endY = railTopY + railHeight
            ),
            topLeft = Offset(0f, railTopY),
            size = Size(w, railHeight)
        )
        drawLine(
            color = if (isNightMode) Color(0xFF8E9CB2).copy(alpha = 0.6f) else Color(0xFFF0F4F8),
            start = Offset(0f, railTopY + 0.6f),
            end = Offset(w, railTopY + 0.6f),
            strokeWidth = 1.6f
        )
    }
}

private fun resolveSkyTopColor(livery: TrainLivery, isNightMode: Boolean): Color {
    if (isNightMode) return Color(0xFF070B14)
    return when (livery) {
        TrainLivery.VANDE_BHARAT -> Color(0xFFB7D0EC)
        TrainLivery.TEJAS_RAJDHANI -> Color(0xFFC8D7E8)
        TrainLivery.SHATABDI -> Color(0xFFB2D1EE)
        TrainLivery.MAHARAJAS_EXPRESS -> Color(0xFFC7CDD9)
    }
}

@Composable
private fun LiveRailAnchorMarker(
    pulseProgress: Float,
    isNightMode: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val glowColor = if (isNightMode) palette.nightGlow else palette.onTimeColor

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerRadius = 4.dp.toPx() + pulseProgress * 8.dp.toPx()
        drawCircle(
            color = glowColor.copy(alpha = (1f - pulseProgress) * 0.65f),
            radius = outerRadius,
            center = center
        )
        drawCircle(
            color = glowColor,
            radius = 3.5.dp.toPx(),
            center = center
        )
        drawCircle(
            color = Color.White,
            radius = 1.6.dp.toPx(),
            center = center
        )
    }
}

@Composable
private fun LiveStatusPill(
    speedKmh: Float,
    isLive: Boolean,
    liveStatus: String?,
    pulseProgress: Float
) {
    val palette = LocalLiveryPalette.current
    val isStationary = speedKmh <= 0.5f
    val pillColor = when {
        !isLive -> palette.delayMinorColor
        isStationary -> palette.primary
        else -> palette.onTimeColor
    }
    val statusText = when {
        !isLive -> "DEMO · ${speedKmh.roundToInt()} km/h"
        isStationary && liveStatus.equals("AT_STATION", ignoreCase = true) -> "AT STN · 0 km/h"
        isStationary && liveStatus.equals("COMPLETED", ignoreCase = true) -> "ENDED · 0 km/h"
        isStationary -> "HALTED · 0 km/h"
        else -> "LIVE · ${speedKmh.roundToInt()} km/h"
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(pillColor.copy(alpha = if (palette.isDark) 0.16f else 0.12f))
            .border(0.75.dp, pillColor.copy(alpha = 0.40f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.size(10.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(10.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                if (isLive && !isStationary) {
                    drawCircle(
                        color = pillColor.copy(alpha = (1f - pulseProgress) * 0.55f),
                        radius = 2.4.dp.toPx() + pulseProgress * 2.6.dp.toPx(),
                        center = center
                    )
                }
                drawCircle(
                    color = pillColor,
                    radius = 2.6.dp.toPx(),
                    center = center
                )
            }
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isStationary && palette.isDark) palette.nightGlow else pillColor,
            maxLines = 1
        )
    }
}

@Composable
internal fun FreshnessIndicatorChip(
    label: String,
    isLive: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val dotColor = if (isLive) palette.onTimeColor else palette.delayMinorColor

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(palette.inkPrimary.copy(alpha = if (palette.isDark) 0.10f else 0.05f))
            .border(0.6.dp, palette.glassEdge.copy(alpha = 0.30f), RoundedCornerShape(50))
            .padding(horizontal = 7.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = palette.inkSecondary,
            maxLines = 1
        )
    }
}

@Composable
internal fun CompactGlassRefreshButton(
    isRefreshing: Boolean,
    pulseProgress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val iconColor = if (palette.isDark) palette.nightGlow else palette.primary
    val rotationDeg = if (isRefreshing) pulseProgress * 360f else 0f

    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(palette.inkPrimary.copy(alpha = if (palette.isDark) 0.12f else 0.06f))
            .border(0.7.dp, palette.glassEdge.copy(alpha = 0.38f), CircleShape)
            .clickable(enabled = !isRefreshing, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(14.dp)
                .graphicsLayer { rotationZ = rotationDeg }
        ) {
            val stroke = 1.6.dp.toPx()
            val inset = stroke
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            drawArc(
                color = iconColor,
                startAngle = -35f,
                sweepAngle = 290f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            // Small arrow tip at upper right
            val tipPath = Path().apply {
                moveTo(size.width * 0.68f, size.height * 0.10f)
                lineTo(size.width * 0.88f, size.height * 0.28f)
                lineTo(size.width * 0.60f, size.height * 0.32f)
                close()
            }
            drawPath(path = tipPath, color = iconColor)
        }
    }
}

@Composable
private fun BackToLivePill(
    hazeState: HazeState,
    pointLeft: Boolean,
    pulseProgress: Float,
    onClick: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val accent = if (palette.isDark) palette.nightGlow else palette.primary
    val pillTint = if (palette.isDark) {
        palette.primary.copy(alpha = 0.46f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }

    LiquidGlassCard(
        hazeState = hazeState,
        cornerRadius = 50.dp,
        tintOverride = pillTint,
        modifier = Modifier
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(50),
                ambientColor = if (palette.isDark) palette.nightGlow else Color.Black.copy(alpha = 0.25f),
                spotColor = if (palette.isDark) palette.nightGlow else Color.Black.copy(alpha = 0.25f)
            )
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (pointLeft) {
                DirectionalChevron(pointLeft = true, color = accent)
            }

            Canvas(modifier = Modifier.size(10.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    color = palette.onTimeColor.copy(alpha = (1f - pulseProgress) * 0.55f),
                    radius = 2.5.dp.toPx() + pulseProgress * 2.5.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = palette.onTimeColor,
                    radius = 2.8.dp.toPx(),
                    center = center
                )
            }

            Text(
                text = "Back to Live",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (palette.isDark) Color.White else palette.inkPrimary
            )

            if (!pointLeft) {
                DirectionalChevron(pointLeft = false, color = accent)
            }
        }
    }
}

@Composable
private fun DirectionalChevron(
    pointLeft: Boolean,
    color: Color
) {
    Canvas(modifier = Modifier.size(width = 7.dp, height = 11.dp)) {
        val path = Path().apply {
            if (pointLeft) {
                moveTo(size.width * 0.78f, size.height * 0.14f)
                lineTo(size.width * 0.22f, size.height * 0.50f)
                lineTo(size.width * 0.78f, size.height * 0.86f)
            } else {
                moveTo(size.width * 0.22f, size.height * 0.14f)
                lineTo(size.width * 0.78f, size.height * 0.50f)
                lineTo(size.width * 0.22f, size.height * 0.86f)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = 1.9.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
private fun SelectedStationPreviewCard(
    stop: StationStop,
    stopIndex: Int,
    currentStop: StationStop?,
    totalStops: Int,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val highlight = if (palette.isDark) palette.nightGlow else palette.primary

    val deltaKm = currentStop?.let { stop.distanceKm - it.distanceKm } ?: 0
    val distanceLabel = when {
        stop.status == StationStatus.CURRENT -> "Live stop"
        deltaKm > 0 -> "+$deltaKm km"
        deltaKm < 0 -> "${abs(deltaKm)} km ago"
        else -> "${stop.distanceKm} km"
    }

    val statusLabel = when (stop.status) {
        StationStatus.DEPARTED -> "DEPARTED"
        StationStatus.CURRENT -> "LIVE NOW"
        StationStatus.APPROACHING -> "APPROACHING"
        StationStatus.UPCOMING -> "UPCOMING"
    }

    val stopContext = when {
        !stop.isCommercialHalt -> "PASS"
        stop.haltMinutes > 0 -> "${stop.haltMinutes}m halt"
        else -> "${stopIndex + 1}/$totalStops"
    }

    LiquidGlassCard(
        hazeState = hazeState,
        cornerRadius = 18.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stop.code,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = highlight
                        )
                        Text(
                            text = "· $statusLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary
                        )
                        Text(
                            text = "· $stopContext",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkSecondary.copy(alpha = 0.72f)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stop.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                DelayBadge(delayMinutes = stop.delayMinutes)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TrackMetaItem(label = "SCHED", value = stop.scheduledTime)
                TrackMetaItem(label = "LIVE / ETA", value = stop.actualTime)
                TrackMetaItem(label = "PLATFORM", value = "PF ${stop.platform}")
                TrackMetaItem(label = "DISTANCE", value = distanceLabel)
            }
        }
    }
}

@Composable
private fun TrackMetaItem(label: String, value: String) {
    val palette = LocalLiveryPalette.current
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = palette.inkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = palette.inkPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
    ringed: Boolean = false
) {
    val palette = LocalLiveryPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
                .then(
                    if (ringed) {
                        Modifier.border(
                            width = 1.dp,
                            color = if (palette.isDark) Color(0xFF0A0D12) else Color.White,
                            shape = CircleShape
                        )
                    } else {
                        Modifier
                    }
                )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
            color = palette.inkSecondary
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 580)
@Composable
private fun LiveTrackViewDayPreview() {
    val route = MockTrainRepository.vandeBharat22301
    val hazeState = rememberHazeState()
    RailFinderTheme(livery = route.livery, darkTheme = false) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFFEAF0F6))
                    .hazeSource(hazeState)
            )
            LiveTrackView(
                route = route,
                hazeState = hazeState,
                selectedStopIndex = route.currentStopIndex,
                onStopSelected = {},
                liveProgressFraction = 0.25f,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 580)
@Composable
private fun LiveTrackViewNightPreview() {
    val route = MockTrainRepository.maharajasPanorama
    val hazeState = rememberHazeState()
    RailFinderTheme(livery = route.livery, darkTheme = true) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF0A0D12))
                    .hazeSource(hazeState)
            )
            LiveTrackView(
                route = route,
                hazeState = hazeState,
                selectedStopIndex = route.currentStopIndex,
                onStopSelected = {},
                liveProgressFraction = 0.35f,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        }
    }
}
