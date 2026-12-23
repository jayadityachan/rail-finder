package com.railfinder.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.railfinder.ui.theme.LocalLiveryPalette
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass

/**
 * Reusable iOS-style liquid glass container powered by Haze 2.3.0 (`haze-glass`).
 *
 * Uses [HazeInput.Sources] against the root atmospheric backdrop tagged with `hazeSource`.
 * Haze automatically provides graceful fallbacks on older Android APIs (API 28–30)
 * and full shader refraction + depth blur on newer hardware.
 */
@Composable
fun LiquidGlassCard(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    tintOverride: Color? = null,
    clearStyle: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalLiveryPalette.current
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val tint = tintOverride ?: palette.glassTint
    val edge = palette.glassEdge

    val style = remember(tint, edge, shape, clearStyle, palette.isDark) {
        val base = if (clearStyle) GlassStyle.clear else GlassStyle.regular
        base.then {
            tint(tint)
            shape(shape)
            specularIntensity(if (palette.isDark) 0.52f else 0.65f)
            ambientResponse(if (palette.isDark) 0.24f else 0.18f)
            edgeOutline(
                color = if (palette.isDark) edge else Color.White.copy(alpha = 0.55f),
                width = 0.8.dp,
                topAndBottomStrength = 0.7f
            )
            rimHighlight(
                intensity = if (palette.isDark) 0.45f else 0.75f,
                width = 1.dp,
                sides = 0.35f
            )
        }
    }

    Box(
        modifier = modifier
            .hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = style
            )
            .border(
                width = 0.75.dp,
                color = edge.copy(alpha = if (palette.isDark) 0.36f else 0.52f),
                shape = shape
            ),
        content = content
    )
}
