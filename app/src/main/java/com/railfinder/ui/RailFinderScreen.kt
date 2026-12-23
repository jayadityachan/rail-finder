package com.railfinder.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.railfinder.domain.model.TrainRoute
import com.railfinder.ui.components.LiquidGlassCard
import com.railfinder.ui.components.LiveTrackView
import com.railfinder.ui.components.StationTableView
import com.railfinder.ui.theme.LocalLiveryPalette
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * Root Rail Finder screen combining atmospheric livery backdrop (`hazeSource`),
 * Haze 2.3.0 liquid glass chrome, livery switcher, Day/Night toggle,
 * Table View toggle, and 3-station live tracking.
 */
@Composable
fun RailFinderScreen(
    uiState: RailFinderUiState,
    onSelectRoute: (Int) -> Unit,
    onSelectStop: (Int) -> Unit,
    onViewModeChange: (RouteViewMode) -> Unit,
    onToggleDarkMode: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val hazeState = rememberHazeState()
    val safePadding = WindowInsets.safeDrawing.asPaddingValues()

    Box(modifier = Modifier.fillMaxSize()) {
        // Atmospheric gradient + ambient glow orbs captured by Haze liquid glass cards
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        ) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(palette.backdropTop, palette.backdropBottom)
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.orbPrimary, Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.width * 0.72f
                ),
                center = Offset(size.width * 0.18f, size.height * 0.14f),
                radius = size.width * 0.72f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.orbSecondary, Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.62f),
                    radius = size.width * 0.78f
                ),
                center = Offset(size.width * 0.85f, size.height * 0.62f),
                radius = size.width * 0.78f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(safePadding)
                .padding(vertical = 12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Rail Finder",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "Live Corridor & Livery Preview",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }

                // Day / Night toggle pill
                LiquidGlassCard(
                    hazeState = hazeState,
                    cornerRadius = 50.dp,
                    clearStyle = true,
                    modifier = Modifier.clickable(onClick = onToggleDarkMode)
                ) {
                    Text(
                        text = if (uiState.isDarkMode) "Night" else "Day",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (palette.isDark) palette.nightGlow else palette.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4-Livery Train Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.routes.forEachIndexed { index, route ->
                    LiveryChip(
                        route = route,
                        selected = index == uiState.selectedRouteIndex,
                        onClick = { onSelectRoute(index) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Live Track / Table View segmented toggle
            LiquidGlassCard(
                hazeState = hazeState,
                cornerRadius = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SegmentedTab(
                        text = "Live Track",
                        selected = uiState.viewMode == RouteViewMode.LIVE_TRACK,
                        onClick = { onViewModeChange(RouteViewMode.LIVE_TRACK) },
                        modifier = Modifier.weight(1f)
                    )
                    SegmentedTab(
                        text = "Table View",
                        selected = uiState.viewMode == RouteViewMode.TABLE,
                        onClick = { onViewModeChange(RouteViewMode.TABLE) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Active view body
            when (uiState.viewMode) {
                RouteViewMode.LIVE_TRACK -> LiveTrackView(
                    route = uiState.activeRoute,
                    hazeState = hazeState,
                    selectedStopIndex = uiState.selectedStopIndex,
                    onStopSelected = onSelectStop
                )

                RouteViewMode.TABLE -> StationTableView(
                    route = uiState.activeRoute,
                    hazeState = hazeState,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun LiveryChip(
    route: TrainRoute,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val chipPrimary = Color(route.livery.primaryColorHex)
    val bgColor = if (selected) {
        chipPrimary.copy(alpha = if (palette.isDark) 0.42f else 0.16f)
    } else {
        palette.inkPrimary.copy(alpha = 0.06f)
    }
    val borderColor = if (selected) {
        if (palette.isDark) Color(route.livery.nightGlowHex).copy(alpha = 0.7f) else chipPrimary
    } else {
        palette.inkSecondary.copy(alpha = 0.20f)
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(chipPrimary)
        )
        Text(
            text = "${route.trainNumber} · ${route.livery.displayName}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = palette.inkPrimary
        )
    }
}

@Composable
private fun SegmentedTab(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val selectedBg = if (palette.isDark) {
        palette.primary.copy(alpha = 0.55f)
    } else {
        palette.primary
    }
    val textColor = when {
        selected -> Color.White
        else -> palette.inkSecondary
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) selectedBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = textColor
        )
    }
}
