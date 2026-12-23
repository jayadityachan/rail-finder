package com.railfinder.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.railfinder.domain.model.TrainLivery
import com.railfinder.domain.model.TrainRoute
import com.railfinder.ui.components.LiveTrackView
import com.railfinder.ui.components.RouteTableView
import com.railfinder.ui.theme.LocalLiveryPalette
import com.railfinder.ui.theme.RailFinderTheme
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.hazeGlassContainer
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val FloatMotionSpring = spring<Float>(
    dampingRatio = 0.8f,
    stiffness = Spring.StiffnessMediumLow
)

private val ColorMotionSpring = spring<Color>(
    dampingRatio = 0.8f,
    stiffness = Spring.StiffnessMediumLow
)

private val OffsetMotionSpring = spring<IntOffset>(
    dampingRatio = 0.8f,
    stiffness = Spring.StiffnessMediumLow
)

private val GlassMergeDistance = 16.dp

/**
 * Root Rail Finder screen wiring:
 * - Animated Day/Night sky gradient + railway corridor backdrop wrapped in `.hazeSource(hazeState)`
 * - Floating Top Glass Bar (hamburger drawer trigger, tracked-out `RAIL FINDER` title, sun/moon pill)
 * - Smooth spring view switcher between [LiveTrackView] and [RouteTableView]
 * - Bottom Floating Glass Switcher inside `hazeGlassContainer(mergeDistance = 16.dp)` so both tabs
 *   read and morph together as a single liquid-glass control
 * - Sleek frosted-glass slide-in drawer to pick sample trains or manually switch all 4 liveries
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RailFinderScreen(
    uiState: RailFinderUiState,
    onSelectRoute: (Int) -> Unit,
    onSelectStop: (Int) -> Unit,
    onViewModeChange: (RouteViewMode) -> Unit,
    onToggleDarkMode: () -> Unit,
    onSelectLivery: (TrainLivery) -> Unit = {},
    onSearchQueryChange: (String) -> Unit = {},
    onSearchTrain: (String) -> Boolean = { false },
    onRefresh: () -> Unit = {},
    onDismissBanner: () -> Unit = {}
) {
    val palette = LocalLiveryPalette.current
    val hazeState = rememberHazeState()
    val glassInput = remember(hazeState) { HazeInput.Sources(hazeState) }
    val activeLivery = uiState.activeLivery
    val displayRoute = remember(uiState.activeRoute, activeLivery) {
        uiState.activeRoute.copy(livery = activeLivery)
    }

    var isDrawerOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = isDrawerOpen) {
        isDrawerOpen = false
    }

    val nightProgress by animateFloatAsState(
        targetValue = if (uiState.isDarkMode) 1f else 0f,
        animationSpec = FloatMotionSpring,
        label = "dayNightProgress"
    )

    val drawerProgress by animateFloatAsState(
        targetValue = if (isDrawerOpen) 1f else 0f,
        animationSpec = FloatMotionSpring,
        label = "drawerProgress"
    )

    // Smoothly animated atmospheric sky & track backdrop tokens
    val targetSkyTop = if (uiState.isDarkMode) {
        Color(0xFF050912)
    } else {
        when (activeLivery) {
            TrainLivery.VANDE_BHARAT -> Color(0xFF8EB6E3)
            TrainLivery.TEJAS_RAJDHANI -> Color(0xFFA8C1DC)
            TrainLivery.SHATABDI -> Color(0xFF82B8E6)
            TrainLivery.MAHARAJAS_EXPRESS -> Color(0xFFB3BCCB)
        }
    }
    val targetSkyMid = if (uiState.isDarkMode) {
        lerp(Color(0xFF0D1629), palette.primary, 0.14f)
    } else {
        lerp(Color(0xFFD6E4F3), palette.secondary, 0.10f)
    }
    val targetSkyHorizon = if (uiState.isDarkMode) {
        Color(0xFF172238)
    } else {
        Color(0xFFF3ECE4)
    }
    val targetGround = if (uiState.isDarkMode) {
        Color(0xFF0B0E15)
    } else {
        lerp(Color(0xFFE0D7CE), palette.surfaceToken, 0.25f)
    }

    val skyTop by animateColorAsState(targetSkyTop, ColorMotionSpring, label = "skyTop")
    val skyMid by animateColorAsState(targetSkyMid, ColorMotionSpring, label = "skyMid")
    val skyHorizon by animateColorAsState(targetSkyHorizon, ColorMotionSpring, label = "skyHorizon")
    val groundColor by animateColorAsState(targetGround, ColorMotionSpring, label = "groundColor")
    val glowPrimary by animateColorAsState(palette.orbPrimary, ColorMotionSpring, label = "glowPrimary")
    val glowSecondary by animateColorAsState(palette.orbSecondary, ColorMotionSpring, label = "glowSecondary")

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Animated Day/Night sky gradient + distant railway corridor tagged as hazeSource
        AnimatedSkyAndTrackBackdrop(
            skyTop = skyTop,
            skyMid = skyMid,
            skyHorizon = skyHorizon,
            groundColor = groundColor,
            glowPrimary = glowPrimary,
            glowSecondary = glowSecondary,
            nightGlow = palette.nightGlow,
            nightProgress = nightProgress,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        )

        // 2. Main View Area (LiveTrackView <-> RouteTableView with spring transition)
        AnimatedContent(
            targetState = uiState.viewMode,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                val direction = if (forward) 1 else -1
                (fadeIn(animationSpec = FloatMotionSpring) +
                    slideInHorizontally(animationSpec = OffsetMotionSpring) { fullWidth ->
                        direction * (fullWidth / 5)
                    }) togetherWith
                    (fadeOut(animationSpec = FloatMotionSpring) +
                        slideOutHorizontally(animationSpec = OffsetMotionSpring) { fullWidth ->
                            -direction * (fullWidth / 5)
                        })
            },
            modifier = Modifier.fillMaxSize(),
            label = "mainViewTransition"
        ) { mode ->
            when (mode) {
                RouteViewMode.LIVE_TRACK -> {
                    val pullState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        state = pullState,
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                state = pullState,
                                isRefreshing = uiState.isRefreshing,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = statusBarTop + 68.dp),
                                containerColor = if (uiState.isDarkMode) Color(0xFF1A2438) else Color.White,
                                color = if (uiState.isDarkMode) palette.nightGlow else palette.primary
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    top = statusBarTop + 78.dp,
                                    bottom = navBarBottom + 104.dp
                                )
                        ) {
                            LiveTrackView(
                                route = displayRoute,
                                hazeState = hazeState,
                                selectedStopIndex = uiState.selectedStopIndex,
                                onStopSelected = onSelectStop,
                                freshnessLabel = uiState.freshnessLabel ?: displayRoute.freshnessLabel,
                                isRefreshing = uiState.isRefreshing || uiState.isLoading,
                                onRefresh = onRefresh
                            )
                        }
                    }
                }

                RouteViewMode.TABLE -> {
                    val pullState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = onRefresh,
                        state = pullState,
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                state = pullState,
                                isRefreshing = uiState.isRefreshing,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = statusBarTop + 68.dp),
                                containerColor = if (uiState.isDarkMode) Color(0xFF1A2438) else Color.White,
                                color = if (uiState.isDarkMode) palette.nightGlow else palette.primary
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        RouteTableView(
                            route = displayRoute,
                            hazeState = hazeState,
                            selectedStopIndex = uiState.selectedStopIndex,
                            onStopSelected = onSelectStop,
                            freshnessLabel = uiState.freshnessLabel ?: displayRoute.freshnessLabel,
                            isRefreshing = uiState.isRefreshing || uiState.isLoading,
                            onRefresh = onRefresh,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = statusBarTop + 78.dp,
                                bottom = navBarBottom + 104.dp
                            )
                        )
                    }
                }
            }
        }

        // 3. Top Floating Glass Bar (hamburger menu | RAIL FINDER | Day/Night sun-moon pill)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TopFloatingGlassBar(
                glassInput = glassInput,
                isDarkMode = uiState.isDarkMode,
                nightProgress = nightProgress,
                onMenuClick = { isDrawerOpen = true },
                onToggleDarkMode = onToggleDarkMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )

            AnimatedVisibility(
                visible = uiState.isLoading,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                LinearProgressIndicator(
                    color = if (uiState.isDarkMode) palette.nightGlow else palette.primary,
                    trackColor = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth(0.62f)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(50))
                )
            }

            AnimatedVisibility(
                visible = !uiState.statusBanner.isNullOrBlank(),
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 }
            ) {
                StatusGlassBanner(
                    message = uiState.statusBanner.orEmpty(),
                    isError = uiState.isBannerError,
                    glassInput = glassInput,
                    onDismiss = onDismissBanner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                )
            }
        }

        // 4. Bottom Floating Glass Switcher (Live Track / Table View merged inside hazeGlassContainer)
        BottomFloatingGlassSwitcher(
            selectedMode = uiState.viewMode,
            glassInput = glassInput,
            onModeSelected = onViewModeChange,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        )

        // 5. Sleek Frosted-Glass Drawer / Sheet Overlay
        if (isDrawerOpen || drawerProgress > 0.005f) {
            FrostedGlassDrawerOverlay(
                uiState = uiState,
                activeLivery = activeLivery,
                glassInput = glassInput,
                drawerProgress = drawerProgress,
                onDismiss = { isDrawerOpen = false },
                onSelectRoute = { index ->
                    onSelectRoute(index)
                    isDrawerOpen = false
                },
                onSelectLivery = { livery ->
                    onSelectLivery(livery)
                },
                onToggleDarkMode = onToggleDarkMode,
                onSearchQueryChange = onSearchQueryChange,
                onSearchTrain = { query ->
                    if (onSearchTrain(query)) {
                        isDrawerOpen = false
                    }
                }
            )
        }
    }
}

@Composable
private fun AnimatedSkyAndTrackBackdrop(
    skyTop: Color,
    skyMid: Color,
    skyHorizon: Color,
    groundColor: Color,
    glowPrimary: Color,
    glowSecondary: Color,
    nightGlow: Color,
    nightProgress: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val horizonY = h * 0.72f

        // Smooth Day/Night vertical sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to skyTop,
                    0.38f to skyMid,
                    0.72f to skyHorizon,
                    1.00f to groundColor
                )
            )
        )

        // Sun / Moon ambient celestial orb gliding smoothly across the sky
        val orbCenterX = lerpFloat(w * 0.80f, w * 0.22f, nightProgress)
        val orbCenterY = lerpFloat(h * 0.16f, h * 0.19f, nightProgress)
        val orbColor = lerp(Color(0xFFFFF3CC), nightGlow, nightProgress)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    orbColor.copy(alpha = lerpFloat(0.62f, 0.28f, nightProgress)),
                    orbColor.copy(alpha = lerpFloat(0.18f, 0.08f, nightProgress)),
                    Color.Transparent
                ),
                center = Offset(orbCenterX, orbCenterY),
                radius = w * 0.56f
            ),
            center = Offset(orbCenterX, orbCenterY),
            radius = w * 0.56f
        )

        // Livery-tinted ambient glow pools for rich liquid-glass refraction
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowPrimary, Color.Transparent),
                center = Offset(w * 0.16f, h * 0.34f),
                radius = w * 0.72f
            ),
            center = Offset(w * 0.16f, h * 0.34f),
            radius = w * 0.72f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glowSecondary, Color.Transparent),
                center = Offset(w * 0.86f, h * 0.64f),
                radius = w * 0.76f
            ),
            center = Offset(w * 0.86f, h * 0.64f),
            radius = w * 0.76f
        )

        // Crisp starfield fading in smoothly during Night mode
        if (nightProgress > 0.02f) {
            val stars = listOf(
                0.08f to 0.06f, 0.19f to 0.11f, 0.31f to 0.05f, 0.44f to 0.09f,
                0.57f to 0.04f, 0.68f to 0.12f, 0.82f to 0.07f, 0.92f to 0.14f,
                0.14f to 0.21f, 0.36f to 0.18f, 0.52f to 0.23f, 0.74f to 0.20f,
                0.89f to 0.27f, 0.25f to 0.30f, 0.62f to 0.31f, 0.06f to 0.36f
            )
            stars.forEachIndexed { idx, (sx, sy) ->
                val baseAlpha = if (idx % 3 == 0) 0.72f else if (idx % 2 == 0) 0.44f else 0.26f
                val radius = if (idx % 4 == 0) 2.2f else 1.3f
                drawCircle(
                    color = Color(0xFFEAF2FF).copy(alpha = (baseAlpha * nightProgress).coerceIn(0f, 1f)),
                    radius = radius,
                    center = Offset(sx * w, sy * h)
                )
            }
        }

        // Soft distant mountain/horizon ridge silhouette behind the glass surfaces
        val ridgePath = Path().apply {
            moveTo(0f, horizonY)
            cubicTo(
                w * 0.22f, horizonY - h * 0.06f,
                w * 0.38f, horizonY - h * 0.02f,
                w * 0.58f, horizonY - h * 0.055f
            )
            cubicTo(
                w * 0.76f, horizonY - h * 0.085f,
                w * 0.90f, horizonY - h * 0.03f,
                w, horizonY - h * 0.04f
            )
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = ridgePath,
            color = lerp(Color(0xFF9EB1C5), Color(0xFF10192A), nightProgress).copy(
                alpha = lerpFloat(0.24f, 0.45f, nightProgress)
            )
        )

        // Minimalist horizon railway tracks & perspective sleepers visible behind floating glass
        val railColor = lerp(Color(0xFF5A6879), Color(0xFF6B7F9E), nightProgress)
            .copy(alpha = lerpFloat(0.20f, 0.26f, nightProgress))
        val trackTopY = h * 0.80f
        val trackBottomY = h * 0.96f

        // Upper catenary silhouette line
        drawLine(
            color = railColor.copy(alpha = railColor.alpha * 0.55f),
            start = Offset(0f, h * 0.73f),
            end = Offset(w, h * 0.73f),
            strokeWidth = 1.2f
        )

        // Subtle sleepers sweeping horizontally across the bottom deck
        val sleeperCount = 14
        val step = w / sleeperCount
        for (i in 0..sleeperCount) {
            val sx = i * step
            drawLine(
                color = railColor.copy(alpha = railColor.alpha * 0.55f),
                start = Offset(sx, trackTopY + 18f),
                end = Offset(sx - 10f, trackBottomY),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round
            )
        }

        // Twin steel rails
        drawLine(
            color = railColor,
            start = Offset(0f, trackTopY + 26f),
            end = Offset(w, trackTopY + 26f),
            strokeWidth = 2.6f
        )
        drawLine(
            color = railColor.copy(alpha = railColor.alpha * 1.25f),
            start = Offset(0f, trackBottomY - 12f),
            end = Offset(w, trackBottomY - 12f),
            strokeWidth = 3.2f
        )
    }
}

@Composable
private fun TopFloatingGlassBar(
    glassInput: HazeInput,
    isDarkMode: Boolean,
    nightProgress: Float,
    onMenuClick: () -> Unit,
    onToggleDarkMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val controlShape = remember { RoundedCornerShape(50) }

    // Same clear material & tint state across all siblings inside hazeGlassContainer
    val targetTint = if (isDarkMode) {
        Color(0xFF141D2E).copy(alpha = 0.42f)
    } else {
        Color.White.copy(alpha = 0.34f)
    }
    val animatedTint = animateColorAsState(
        targetValue = targetTint,
        animationSpec = ColorMotionSpring,
        label = "topBarGlassTint"
    )
    val animatedEdge = animateColorAsState(
        targetValue = if (isDarkMode) palette.nightGlow.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.65f),
        animationSpec = ColorMotionSpring,
        label = "topBarGlassEdge"
    )

    val clearGlassStyle = remember(controlShape) {
        GlassStyle.clear.then {
            tint(animatedTint.value)
            shape(controlShape)
        }
    }

    Row(
        modifier = modifier.hazeGlassContainer(mergeDistance = GlassMergeDistance),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Hamburger Button
        Box(
            modifier = Modifier
                .size(44.dp)
                .hazeGlass(input = glassInput, style = clearGlassStyle)
                .border(width = 0.75.dp, color = animatedEdge.value, shape = controlShape)
                .clip(controlShape)
                .clickable(onClick = onMenuClick),
            contentAlignment = Alignment.Center
        ) {
            HamburgerIcon(
                color = palette.inkPrimary,
                modifier = Modifier.size(18.dp)
            )
        }

        // Centered minimalist tracked-out RAIL FINDER title pill
        Box(
            modifier = Modifier
                .height(44.dp)
                .hazeGlass(input = glassInput, style = clearGlassStyle)
                .border(width = 0.75.dp, color = animatedEdge.value, shape = controlShape)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "RAIL FINDER",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 3.2.sp
                ),
                color = palette.inkPrimary,
                maxLines = 1
            )
        }

        // Right-aligned animated Day/Night (Sun/Moon) pill toggle
        DayNightTogglePill(
            glassInput = glassInput,
            glassStyle = clearGlassStyle,
            edgeColor = animatedEdge.value,
            shape = controlShape,
            isDarkMode = isDarkMode,
            nightProgress = nightProgress,
            onToggle = onToggleDarkMode
        )
    }
}

@Composable
private fun DayNightTogglePill(
    glassInput: HazeInput,
    glassStyle: GlassStyle,
    edgeColor: Color,
    shape: RoundedCornerShape,
    isDarkMode: Boolean,
    nightProgress: Float,
    onToggle: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val thumbBg by animateColorAsState(
        targetValue = if (isDarkMode) Color(0xFF1D2A44) else Color(0xFFFFF4D2),
        animationSpec = ColorMotionSpring,
        label = "dayNightThumbBg"
    )
    val thumbBorder by animateColorAsState(
        targetValue = if (isDarkMode) palette.nightGlow.copy(alpha = 0.52f) else Color(0xFFF59E0B).copy(alpha = 0.55f),
        animationSpec = ColorMotionSpring,
        label = "dayNightThumbBorder"
    )

    val pillWidth = 72.dp
    val pillHeight = 44.dp
    val thumbSize = 34.dp
    val padding = 5.dp
    val maxTravelPx = with(LocalDensity.current) { (pillWidth - thumbSize - padding * 2).toPx() }

    Box(
        modifier = Modifier
            .width(pillWidth)
            .height(pillHeight)
            .hazeGlass(input = glassInput, style = glassStyle)
            .border(width = 0.75.dp, color = edgeColor, shape = shape)
            .clip(shape)
            .clickable(onClick = onToggle)
            .padding(padding),
        contentAlignment = Alignment.CenterStart
    ) {
        // Subtle inner sun/moon guide icons on opposite sides
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SunMoonGlyph(
                isMoon = false,
                color = palette.inkSecondary.copy(alpha = (0.35f * nightProgress).coerceIn(0f, 1f)),
                modifier = Modifier.size(12.dp)
            )
            SunMoonGlyph(
                isMoon = true,
                color = palette.inkSecondary.copy(alpha = (0.35f * (1f - nightProgress)).coerceIn(0f, 1f)),
                modifier = Modifier.size(12.dp)
            )
        }

        // Animated sliding thumb (translation inside parent only — glass node itself has zero transform)
        Box(
            modifier = Modifier
                .offset { IntOffset(x = (maxTravelPx * nightProgress).roundToInt(), y = 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(thumbBg)
                .border(width = 0.9.dp, color = thumbBorder, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            MorphingSunMoonIcon(
                nightProgress = nightProgress,
                sunColor = Color(0xFFD97706),
                moonColor = palette.nightGlow,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BottomFloatingGlassSwitcher(
    selectedMode: RouteViewMode,
    glassInput: HazeInput,
    onModeSelected: (RouteViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val pillShape = remember { RoundedCornerShape(50) }

    val isLiveSelected = selectedMode == RouteViewMode.LIVE_TRACK
    val isTableSelected = selectedMode == RouteViewMode.TABLE

    val selectedTintTarget = if (palette.isDark) {
        blendColors(palette.glassTint, palette.primary, 0.44f).copy(alpha = 0.72f)
    } else {
        blendColors(Color.White, palette.primary, 0.22f).copy(alpha = 0.74f)
    }
    val inactiveTintTarget = if (palette.isDark) {
        palette.glassTint.copy(alpha = 0.44f)
    } else {
        Color.White.copy(alpha = 0.42f)
    }

    val liveTint = animateColorAsState(
        targetValue = if (isLiveSelected) selectedTintTarget else inactiveTintTarget,
        animationSpec = ColorMotionSpring,
        label = "liveSegmentTint"
    )
    val tableTint = animateColorAsState(
        targetValue = if (isTableSelected) selectedTintTarget else inactiveTintTarget,
        animationSpec = ColorMotionSpring,
        label = "tableSegmentTint"
    )

    // Both merging children use exact same HazeInput & GlassStyle.regular material,
    // no rotation or scale transforms, spaced at 6.dp (< half of mergeDistance = 16.dp)
    // so Haze 2.3.0 bridges and morphs them into a single unified glass object.
    val liveStyle = remember(pillShape) {
        GlassStyle.regular.then {
            tint(liveTint.value)
            shape(pillShape)
        }
    }
    val tableStyle = remember(pillShape) {
        GlassStyle.regular.then {
            tint(tableTint.value)
            shape(pillShape)
        }
    }

    val activeBorder = if (palette.isDark) palette.nightGlow.copy(alpha = 0.42f) else palette.primary.copy(alpha = 0.34f)
    val idleBorder = palette.glassEdge.copy(alpha = if (palette.isDark) 0.24f else 0.56f)

    Row(
        modifier = modifier.hazeGlassContainer(mergeDistance = GlassMergeDistance),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SwitcherPillSegment(
            label = "Live Track",
            selected = isLiveSelected,
            glassInput = glassInput,
            glassStyle = liveStyle,
            shape = pillShape,
            borderColor = if (isLiveSelected) activeBorder else idleBorder,
            isTrackIcon = true,
            onClick = { onModeSelected(RouteViewMode.LIVE_TRACK) }
        )
        SwitcherPillSegment(
            label = "Table View",
            selected = isTableSelected,
            glassInput = glassInput,
            glassStyle = tableStyle,
            shape = pillShape,
            borderColor = if (isTableSelected) activeBorder else idleBorder,
            isTrackIcon = false,
            onClick = { onModeSelected(RouteViewMode.TABLE) }
        )
    }
}

@Composable
private fun SwitcherPillSegment(
    label: String,
    selected: Boolean,
    glassInput: HazeInput,
    glassStyle: GlassStyle,
    shape: RoundedCornerShape,
    borderColor: Color,
    isTrackIcon: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val contentColor by animateColorAsState(
        targetValue = when {
            selected && palette.isDark -> palette.nightGlow
            selected -> palette.primary
            else -> palette.inkSecondary
        },
        animationSpec = ColorMotionSpring,
        label = "segmentContentColor"
    )
    val animatedBorder by animateColorAsState(
        targetValue = borderColor,
        animationSpec = ColorMotionSpring,
        label = "segmentBorderColor"
    )

    Row(
        modifier = Modifier
            .hazeGlass(input = glassInput, style = glassStyle)
            .border(width = if (selected) 1.dp else 0.75.dp, color = animatedBorder, shape = shape)
            .clip(shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isTrackIcon) {
            LiveTrackGlyph(
                color = contentColor,
                modifier = Modifier.size(16.dp)
            )
        } else {
            TableRowsGlyph(
                color = contentColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 13.sp,
                letterSpacing = 0.2.sp
            ),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun StatusGlassBanner(
    message: String,
    isError: Boolean,
    glassInput: HazeInput,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiveryPalette.current
    val shape = remember { RoundedCornerShape(16.dp) }
    val targetTint = if (palette.isDark) {
        if (isError) Color(0xFF2D171C).copy(alpha = 0.72f) else Color(0xFF142034).copy(alpha = 0.68f)
    } else {
        if (isError) Color(0xFFFFF1F2).copy(alpha = 0.80f) else Color.White.copy(alpha = 0.74f)
    }
    val animatedTint = animateColorAsState(
        targetValue = targetTint,
        animationSpec = ColorMotionSpring,
        label = "statusBannerTint"
    )
    val accentColor = if (isError) palette.delayHighColor else palette.delayMinorColor
    val bannerStyle = remember(shape) {
        GlassStyle.regular.then {
            tint(animatedTint.value)
            shape(shape)
        }
    }

    Row(
        modifier = modifier
            .hazeGlass(input = glassInput, style = bannerStyle)
            .border(
                width = 0.75.dp,
                color = accentColor.copy(alpha = if (palette.isDark) 0.45f else 0.35f),
                shape = shape
            )
            .clip(shape)
            .clickable(onClick = onDismiss)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = palette.inkPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        CloseCrossIcon(
            color = palette.inkSecondary,
            modifier = Modifier
                .size(10.dp)
                .padding(1.dp)
        )
    }
}

@Composable
private fun FrostedGlassDrawerOverlay(
    uiState: RailFinderUiState,
    activeLivery: TrainLivery,
    glassInput: HazeInput,
    drawerProgress: Float,
    onDismiss: () -> Unit,
    onSelectRoute: (Int) -> Unit,
    onSelectLivery: (TrainLivery) -> Unit,
    onToggleDarkMode: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchTrain: (String) -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val palette = LocalLiveryPalette.current
    val density = LocalDensity.current
    val drawerShape = remember { RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp) }
    val targetDrawerTint = if (palette.isDark) {
        Color(0xFF0D1422).copy(alpha = 0.72f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }
    val animatedDrawerTint = animateColorAsState(
        targetValue = targetDrawerTint,
        animationSpec = ColorMotionSpring,
        label = "drawerGlassTint"
    )
    val drawerStyle = remember(drawerShape) {
        GlassStyle.regular.then {
            tint(animatedDrawerTint.value)
            shape(drawerShape)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val drawerWidth = (maxWidth * 0.84f).coerceAtMost(332.dp)
        val drawerWidthPx = with(density) { drawerWidth.toPx() }

        // Dimming scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = (0.42f * drawerProgress).coerceIn(0f, 1f)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        // Sliding frosted-glass sheet (pure translation offset — zero rotation/scale)
        Box(
            modifier = Modifier
                .width(drawerWidth)
                .fillMaxHeight()
                .align(Alignment.CenterStart)
                .offset {
                    IntOffset(
                        x = ((-1f + drawerProgress) * drawerWidthPx).roundToInt(),
                        y = 0
                    )
                }
                .hazeGlass(input = glassInput, style = drawerStyle)
                .border(
                    width = 0.85.dp,
                    color = palette.glassEdge.copy(alpha = if (palette.isDark) 0.34f else 0.72f),
                    shape = drawerShape
                )
                .clip(drawerShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(WindowInsets.safeDrawing.asPaddingValues())
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                // Drawer header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "RAIL FINDER",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 3.sp
                            ),
                            color = palette.inkPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Live search, trains & liveries",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.inkPrimary.copy(alpha = if (palette.isDark) 0.12f else 0.06f))
                            .border(
                                width = 0.6.dp,
                                color = palette.glassEdge.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        CloseCrossIcon(
                            color = palette.inkPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(
                    color = palette.inkSecondary.copy(alpha = 0.18f),
                    thickness = 0.75.dp
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Section 0: Live Train Search
                Text(
                    text = "LIVE TRAIN SEARCH",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))

                val accentColor = if (palette.isDark) palette.nightGlow else palette.primary
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.inkPrimary.copy(alpha = if (palette.isDark) 0.10f else 0.05f))
                        .border(
                            width = 0.85.dp,
                            color = if (uiState.searchError != null) {
                                palette.delayHighColor.copy(alpha = 0.65f)
                            } else {
                                palette.glassEdge.copy(alpha = if (palette.isDark) 0.36f else 0.60f)
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (uiState.searchQuery.isEmpty()) {
                            Text(
                                text = "e.g. 22301, 12951, 12002",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = palette.inkSecondary.copy(alpha = 0.72f),
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = palette.inkPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.8.sp
                            ),
                            cursorBrush = SolidColor(accentColor),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboardController?.hide()
                                    onSearchTrain(uiState.searchQuery)
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (uiState.searchQuery.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .clickable { onSearchQueryChange("") },
                            contentAlignment = Alignment.Center
                        ) {
                            CloseCrossIcon(
                                color = palette.inkSecondary,
                                modifier = Modifier.size(9.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.primary.copy(alpha = if (palette.isDark) 0.78f else 0.90f))
                            .clickable {
                                keyboardController?.hide()
                                onSearchTrain(uiState.searchQuery)
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Track",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                if (!uiState.searchError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = uiState.searchError,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.delayHighColor
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("22301", "12951", "12002").forEach { suggestion ->
                        val isActive = uiState.trackedTrainNumber.equals(suggestion, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isActive) {
                                        palette.primary.copy(alpha = if (palette.isDark) 0.34f else 0.14f)
                                    } else {
                                        palette.inkPrimary.copy(alpha = if (palette.isDark) 0.08f else 0.045f)
                                    }
                                )
                                .border(
                                    width = 0.7.dp,
                                    color = if (isActive) {
                                        accentColor.copy(alpha = 0.55f)
                                    } else {
                                        palette.inkSecondary.copy(alpha = 0.18f)
                                    },
                                    shape = RoundedCornerShape(50)
                                )
                                .clickable {
                                    keyboardController?.hide()
                                    onSearchQueryChange(suggestion)
                                    onSearchTrain(suggestion)
                                }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isActive) accentColor else palette.inkSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Section 1: Sample Trains
                Text(
                    text = "SAMPLE TRAINS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.6.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = palette.inkSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.routes.forEachIndexed { index, route ->
                        DrawerTrainCard(
                            route = route,
                            selected = uiState.trackedTrainNumber.equals(route.trainNumber, ignoreCase = true),
                            onClick = { onSelectRoute(index) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Section 2: Manual Livery Switcher (all 4 liveries)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVERY THEME",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            letterSpacing = 1.6.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = palette.inkSecondary
                    )
                    if (uiState.activeLiveryOverride != null) {
                        Text(
                            text = "Manual",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = if (palette.isDark) palette.nightGlow else palette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrainLivery.entries.forEach { livery ->
                        DrawerLiveryCard(
                            livery = livery,
                            selected = livery == activeLivery,
                            onClick = { onSelectLivery(livery) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
                HorizontalDivider(
                    color = palette.inkSecondary.copy(alpha = 0.18f),
                    thickness = 0.75.dp
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Atmosphere toggle row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.inkPrimary.copy(alpha = if (palette.isDark) 0.10f else 0.05f))
                        .border(
                            width = 0.75.dp,
                            color = palette.glassEdge.copy(alpha = 0.30f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable(onClick = onToggleDarkMode)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MorphingSunMoonIcon(
                            nightProgress = if (uiState.isDarkMode) 1f else 0f,
                            sunColor = Color(0xFFD97706),
                            moonColor = palette.nightGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (uiState.isDarkMode) "Night Glow Mode" else "Daylight Mode",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = "Tap to toggle atmosphere",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                    Text(
                        text = if (uiState.isDarkMode) "DARK" else "LIGHT",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        fontWeight = FontWeight.Bold,
                        color = if (palette.isDark) palette.nightGlow else palette.primary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun DrawerTrainCard(
    route: TrainRoute,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val liveryPrimary = Color(route.livery.primaryColorHex)
    val liveryGlow = Color(route.livery.nightGlowHex)
    val bgColor = when {
        selected && palette.isDark -> liveryPrimary.copy(alpha = 0.28f)
        selected -> liveryPrimary.copy(alpha = 0.12f)
        else -> palette.inkPrimary.copy(alpha = if (palette.isDark) 0.06f else 0.035f)
    }
    val borderColor = when {
        selected && palette.isDark -> liveryGlow.copy(alpha = 0.65f)
        selected -> liveryPrimary.copy(alpha = 0.65f)
        else -> palette.inkSecondary.copy(alpha = 0.16f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(width = if (selected) 1.1.dp else 0.7.dp, color = borderColor, shape = RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .width(5.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(liveryPrimary)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = route.trainNumber,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                Text(
                    text = "${route.originCode} → ${route.destinationCode}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkSecondary
                )
            }
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = route.trainName,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (palette.isDark) liveryGlow else liveryPrimary)
            )
        }
    }
}

@Composable
private fun DrawerLiveryCard(
    livery: TrainLivery,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLiveryPalette.current
    val primary = Color(livery.primaryColorHex)
    val secondary = Color(livery.secondaryColorHex)
    val accent = Color(livery.accentColorHex ?: livery.primaryColorHex)
    val nightGlow = Color(livery.nightGlowHex)

    val bgColor = when {
        selected && palette.isDark -> primary.copy(alpha = 0.28f)
        selected -> primary.copy(alpha = 0.12f)
        else -> palette.inkPrimary.copy(alpha = if (palette.isDark) 0.06f else 0.035f)
    }
    val borderColor = when {
        selected && palette.isDark -> nightGlow.copy(alpha = 0.70f)
        selected -> primary.copy(alpha = 0.70f)
        else -> palette.inkSecondary.copy(alpha = 0.16f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(width = if (selected) 1.1.dp else 0.7.dp, color = borderColor, shape = RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Horizontal color swatch bar representing the livery palette
        Box(
            modifier = Modifier
                .width(38.dp)
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(primary, secondary, accent)
                    )
                )
                .border(
                    width = 0.6.dp,
                    color = Color.White.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(7.dp)
                )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = livery.displayName,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.5.sp),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = livery.name,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    letterSpacing = 0.6.sp
                ),
                color = palette.inkSecondary.copy(alpha = 0.80f),
                maxLines = 1
            )
        }
        // Night glow preview dot
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(nightGlow)
                .border(
                    width = if (selected) 1.6.dp else 0.6.dp,
                    color = if (selected) primary else Color.Black.copy(alpha = 0.16f),
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun HamburgerIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 1.9.dp.toPx()
        val inset = size.width * 0.08f
        val topY = size.height * 0.24f
        val midY = size.height * 0.50f
        val botY = size.height * 0.76f
        drawLine(color, Offset(inset, topY), Offset(size.width - inset, topY), stroke, StrokeCap.Round)
        drawLine(color, Offset(inset, midY), Offset(size.width - inset * 2.1f, midY), stroke, StrokeCap.Round)
        drawLine(color, Offset(inset, botY), Offset(size.width - inset, botY), stroke, StrokeCap.Round)
    }
}

@Composable
private fun CloseCrossIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 1.9.dp.toPx()
        drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), stroke, StrokeCap.Round)
    }
}

@Composable
private fun LiveTrackGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 1.7.dp.toPx()
        val railY = size.height * 0.72f
        drawLine(color, Offset(size.width * 0.05f, railY), Offset(size.width * 0.95f, railY), stroke, StrokeCap.Round)
        drawCircle(color, radius = size.minDimension * 0.16f, center = Offset(size.width * 0.50f, size.height * 0.34f))
        drawCircle(
            color = color.copy(alpha = 0.45f),
            radius = size.minDimension * 0.29f,
            center = Offset(size.width * 0.50f, size.height * 0.34f),
            style = Stroke(width = 1.1.dp.toPx())
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.50f, size.height * 0.50f),
            end = Offset(size.width * 0.50f, railY),
            strokeWidth = 1.3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun TableRowsGlyph(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val barHeight = size.height * 0.18f
        val radius = CornerRadius(barHeight / 2f, barHeight / 2f)
        val yPositions = listOf(size.height * 0.14f, size.height * 0.42f, size.height * 0.70f)
        yPositions.forEachIndexed { idx, y ->
            drawRoundRect(
                color = color,
                topLeft = Offset(0f, y),
                size = Size(size.width * 0.24f, barHeight),
                cornerRadius = radius
            )
            drawRoundRect(
                color = color.copy(alpha = if (idx == 1) 1f else 0.72f),
                topLeft = Offset(size.width * 0.34f, y),
                size = Size(size.width * 0.66f, barHeight),
                cornerRadius = radius
            )
        }
    }
}

@Composable
private fun SunMoonGlyph(
    isMoon: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (color.alpha <= 0.01f) return@Canvas
        val center = Offset(size.width / 2f, size.height / 2f)
        if (!isMoon) {
            drawCircle(color = color, radius = size.minDimension * 0.28f, center = center)
        } else {
            val moonPath = Path().apply {
                addOval(Rect(center = center, radius = size.minDimension * 0.36f))
            }
            drawPath(moonPath, color = color, style = Stroke(width = 1.3.dp.toPx()))
        }
    }
}

@Composable
private fun MorphingSunMoonIcon(
    nightProgress: Float,
    sunColor: Color,
    moonColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val iconColor = lerp(sunColor, moonColor, nightProgress)
        val sunAlpha = (1f - nightProgress).coerceIn(0f, 1f)
        val moonAlpha = nightProgress.coerceIn(0f, 1f)

        // Sun core + rotating rays fading out cleanly
        if (sunAlpha > 0.02f) {
            val coreRadius = size.minDimension * lerpFloat(0.24f, 0.16f, nightProgress)
            drawCircle(
                color = sunColor.copy(alpha = sunAlpha),
                radius = coreRadius,
                center = Offset(cx, cy)
            )
            val rayCount = 8
            val rotationOffset = nightProgress * (PI.toFloat() / 3f)
            val innerR = size.minDimension * 0.33f
            val outerR = size.minDimension * 0.46f
            for (i in 0 until rayCount) {
                val angle = (i * (2.0 * PI / rayCount)).toFloat() + rotationOffset
                drawLine(
                    color = sunColor.copy(alpha = sunAlpha),
                    start = Offset(cx + cos(angle) * innerR, cy + sin(angle) * innerR),
                    end = Offset(cx + cos(angle) * outerR, cy + sin(angle) * outerR),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Crescent moon fading in cleanly
        if (moonAlpha > 0.02f) {
            val r = size.minDimension * 0.34f
            val crescent = Path().apply {
                moveTo(cx + r * 0.25f, cy - r * 0.92f)
                cubicTo(
                    cx - r * 0.98f, cy - r * 0.72f,
                    cx - r * 0.96f, cy + r * 0.88f,
                    cx + r * 0.38f, cy + r * 0.92f
                )
                cubicTo(
                    cx + r * 0.78f, cy + r * 0.76f,
                    cx + r * 0.95f, cy + r * 0.42f,
                    cx + r * 0.92f, cy + r * 0.16f
                )
                cubicTo(
                    cx + r * 0.24f, cy + r * 0.56f,
                    cx - r * 0.36f, cy - r * 0.18f,
                    cx + r * 0.25f, cy - r * 0.92f
                )
                close()
            }
            drawPath(
                path = crescent,
                color = iconColor.copy(alpha = moonAlpha)
            )
            // Tiny star spark beside the crescent
            drawCircle(
                color = moonColor.copy(alpha = moonAlpha * 0.85f),
                radius = 1.3.dp.toPx(),
                center = Offset(cx + r * 0.78f, cy - r * 0.56f)
            )
        }
    }
}

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)

private fun blendColors(first: Color, second: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    val inv = 1f - t
    return Color(
        red = first.red * inv + second.red * t,
        green = first.green * inv + second.green * t,
        blue = first.blue * inv + second.blue * t,
        alpha = 1f
    )
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
private fun RailFinderScreenDayPreview() {
    val state = RailFinderUiState(isDarkMode = false)
    RailFinderTheme(livery = state.activeLivery, darkTheme = false) {
        RailFinderScreen(
            uiState = state,
            onSelectRoute = {},
            onSelectStop = {},
            onViewModeChange = {},
            onToggleDarkMode = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
private fun RailFinderScreenNightPreview() {
    val state = RailFinderUiState(
        selectedRouteIndex = 3,
        viewMode = RouteViewMode.TABLE,
        isDarkMode = true
    )
    RailFinderTheme(livery = state.activeLivery, darkTheme = true) {
        RailFinderScreen(
            uiState = state,
            onSelectRoute = {},
            onSelectStop = {},
            onViewModeChange = {},
            onToggleDarkMode = {}
        )
    }
}
