package com.railfinder.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.railfinder.domain.model.TrainLivery
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Photorealistic side-profile Jetpack Compose [Canvas] depicting an Indian Railways
 * aerodynamic front coach, articulated pantograph riding an overhead catenary wire,
 * accordion vestibule bellows, partial trailing coach, rotating underbody bogies,
 * and smooth speed-driven parallax for track sleepers and OHE electric poles.
 *
 * Distinct livery artwork is modeled directly from the four TrainLivery variants:
 * - [TrainLivery.VANDE_BHARAT]: Sloped white nose cone with sweeping royal blue trim,
 *   continuous dark flush window band, thin blue waist stripe, and blue vertical door accents.
 * - [TrainLivery.TEJAS_RAJDHANI]: Golden-saffron body gradient with flowing sinusoidal
 *   burnt-orange wave lines, silver roof, and spaced rounded-rectangle windows.
 * - [TrainLivery.SHATABDI]: Two-tone metallic silver-grey roof and lower skirt with a
 *   bright sky-blue upper window band and evenly spaced rounded-rectangle windows.
 * - [TrainLivery.MAHARAJAS_EXPRESS]: Deep royal maroon body with subtle gold crown motifs,
 *   5 crisp horizontal gold pinstripes on the lower skirt, small circular gold emblem,
 *   and wide brass-framed windows with warm golden night glow.
 */
@Composable
fun RealisticTrainCanvas(
    livery: TrainLivery,
    isNightMode: Boolean,
    speedKmh: Float = 110f,
    modifier: Modifier = Modifier
) {
    val animatedSpeed by animateFloatAsState(
        targetValue = speedKmh.coerceAtLeast(0f),
        animationSpec = tween(durationMillis = 900),
        label = "trainSpeedSmooth"
    )
    val currentSpeed by rememberUpdatedState(animatedSpeed)

    var sleeperPhase by remember { mutableFloatStateOf(0f) }
    var polePhase by remember { mutableFloatStateOf(0f) }
    var wheelAngleDeg by remember { mutableFloatStateOf(0f) }
    var motionTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val dt = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val speedFactor = currentSpeed / 100f
                    if (speedFactor > 0.005f) {
                        // Foreground sleepers move fastest; distant OHE poles move slower for depth parallax
                        sleeperPhase = (sleeperPhase + dt * 3.1f * speedFactor) % 1f
                        polePhase = (polePhase + dt * 0.42f * speedFactor) % 1f
                        wheelAngleDeg = (wheelAngleDeg + dt * 420f * speedFactor) % 360f
                        motionTime += dt * (0.8f + speedFactor * 1.4f)
                    }
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    val nightCabinGlow = remember(livery) { livery.resolveNightCabinGlow() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Scene vertical anchor grid (proportional to canvas size)
        val contactWireY = h * 0.135f
        val messengerWireY = h * 0.055f
        val roofY = h * 0.34f
        val bodyBottomY = h * 0.725f
        val wheelRadius = h * 0.058f
        val railTopY = h * 0.855f
        val wheelCenterY = railTopY - wheelRadius
        val ballastBottomY = h

        // Subtle high-speed suspension micro-bounce (amplitude capped cleanly)
        val bounce = if (currentSpeed > 0f) sin(motionTime * 9.5f) * h * 0.0022f else 0f
        val pantoBounce = if (currentSpeed > 0f) sin(motionTime * 13f) * h * 0.003f else 0f

        // Scene horizontal key coordinates (train faces RIGHT)
        val trailingEndX = w * 0.158f
        val bellowsStartX = trailingEndX
        val bellowsEndX = w * 0.205f
        val frontStartX = bellowsEndX
        val cabTransitionX = w * 0.655f
        val noseTipX = w * 0.838f
        val noseHeadlightX = w * 0.812f
        val noseHeadlightY = roofY + (bodyBottomY - roofY) * 0.70f + bounce

        // 1. Sky / atmospheric backdrop
        drawSkyBackdrop(
            w = w,
            h = h,
            horizonY = railTopY,
            livery = livery,
            isNightMode = isNightMode
        )

        // 2. Parallax distant OHE masts & overhead catenary wires
        drawOheSystem(
            w = w,
            h = h,
            messengerWireY = messengerWireY,
            contactWireY = contactWireY,
            groundY = railTopY + h * 0.03f,
            polePhase = polePhase,
            isNightMode = isNightMode
        )

        // 3. Ballast bed, animated sleepers, and steel rail
        drawTrackAndParallaxSleepers(
            w = w,
            h = h,
            railTopY = railTopY,
            ballastBottomY = ballastBottomY,
            sleeperPhase = sleeperPhase,
            isNightMode = isNightMode,
            noseTipX = noseTipX,
            nightCabinGlow = nightCabinGlow
        )

        // 4. Soft underbody ground shadow grounding the entire rake
        drawUnderbodyGroundShadow(
            startX = -w * 0.02f,
            endX = noseTipX + w * 0.01f,
            railTopY = railTopY,
            h = h,
            isNightMode = isNightMode
        )

        // 5. Underbody equipment cabinets & bogies with rolling flanged wheels
        drawUnderbodyEquipment(
            frontStartX = frontStartX,
            cabTransitionX = cabTransitionX,
            bodyBottomY = bodyBottomY + bounce,
            railTopY = railTopY,
            wheelCenterY = wheelCenterY,
            w = w,
            h = h,
            isNightMode = isNightMode
        )

        // Trailing coach partial bogie
        drawBogieAssembly(
            centerX = w * 0.068f,
            wheelCenterY = wheelCenterY,
            wheelRadius = wheelRadius,
            railTopY = railTopY,
            bodyBottomY = bodyBottomY + bounce,
            wheelAngleDeg = wheelAngleDeg,
            isNightMode = isNightMode
        )
        // Front coach rear bogie
        drawBogieAssembly(
            centerX = w * 0.305f,
            wheelCenterY = wheelCenterY,
            wheelRadius = wheelRadius,
            railTopY = railTopY,
            bodyBottomY = bodyBottomY + bounce,
            wheelAngleDeg = wheelAngleDeg,
            isNightMode = isNightMode
        )
        // Front coach lead bogie
        drawBogieAssembly(
            centerX = w * 0.635f,
            wheelCenterY = wheelCenterY,
            wheelRadius = wheelRadius,
            railTopY = railTopY,
            bodyBottomY = bodyBottomY + bounce,
            wheelAngleDeg = wheelAngleDeg,
            isNightMode = isNightMode
        )

        // 6. Articulated Pantograph riding the overhead contact wire
        drawArticulatedPantograph(
            baseCenterX = w * 0.325f,
            roofY = roofY + bounce,
            contactWireY = contactWireY + pantoBounce * 0.25f,
            w = w,
            h = h,
            isNightMode = isNightMode,
            sparkAlpha = if (isNightMode && currentSpeed > 20f) {
                val pulse = sin(motionTime * 27f) * sin(motionTime * 7.3f)
                ((pulse - 0.80f) * 5f).coerceIn(0f, 1f)
            } else {
                0f
            }
        )

        // 7. Accordion vestibule bellows between trailing and front coaches
        drawAccordionVestibule(
            startX = bellowsStartX,
            endX = bellowsEndX,
            topY = roofY + h * 0.032f + bounce,
            bottomY = bodyBottomY - h * 0.01f + bounce,
            isNightMode = isNightMode
        )

        // 8. Build coach silhouette paths
        val trailingCoachPath = buildTrailingCoachPath(
            endX = trailingEndX,
            roofY = roofY + bounce,
            bottomY = bodyBottomY + bounce,
            h = h
        )
        val frontCoachPath = buildFrontCoachPath(
            startX = frontStartX,
            cabTransitionX = cabTransitionX,
            noseTipX = noseTipX,
            roofY = roofY + bounce,
            bottomY = bodyBottomY + bounce,
            h = h,
            isBulletNose = livery == TrainLivery.VANDE_BHARAT
        )

        // 9. Render trailing coach with livery detailing
        drawCoachWithLivery(
            path = trailingCoachPath,
            coachLeftX = -w * 0.28f,
            coachRightX = trailingEndX,
            roofY = roofY + bounce,
            bottomY = bodyBottomY + bounce,
            livery = livery,
            isFrontCoach = false,
            cabTransitionX = cabTransitionX,
            noseTipX = noseTipX,
            w = w,
            h = h,
            isNightMode = isNightMode,
            nightCabinGlow = nightCabinGlow
        )

        // 10. Render front aerodynamic coach with livery detailing
        drawCoachWithLivery(
            path = frontCoachPath,
            coachLeftX = frontStartX,
            coachRightX = noseTipX,
            roofY = roofY + bounce,
            bottomY = bodyBottomY + bounce,
            livery = livery,
            isFrontCoach = true,
            cabTransitionX = cabTransitionX,
            noseTipX = noseTipX,
            w = w,
            h = h,
            isNightMode = isNightMode,
            nightCabinGlow = nightCabinGlow
        )

        // 11. Front coupler & nose aerodynamic spoiler lip
        drawFrontCouplerSpoiler(
            noseTipX = noseTipX,
            cabTransitionX = cabTransitionX,
            bottomY = bodyBottomY + bounce,
            h = h,
            livery = livery,
            isNightMode = isNightMode
        )

        // 12. Headlight housing & Night volumetric LED beam cone
        drawHeadlightAndBeam(
            headlightX = noseHeadlightX,
            headlightY = noseHeadlightY,
            canvasWidth = w,
            railTopY = railTopY,
            h = h,
            livery = livery,
            isNightMode = isNightMode,
            nightCabinGlow = nightCabinGlow
        )
    }
}

private fun TrainLivery.resolveNightCabinGlow(): Color = when (this) {
    TrainLivery.MAHARAJAS_EXPRESS -> Color(0xFFFFD97D)
    TrainLivery.TEJAS_RAJDHANI -> Color(0xFFFFE4B5)
    TrainLivery.SHATABDI -> Color(0xFFDCEEFF)
    TrainLivery.VANDE_BHARAT -> Color(0xFFE8F4FF)
}

private fun DrawScope.drawSkyBackdrop(
    w: Float,
    h: Float,
    horizonY: Float,
    livery: TrainLivery,
    isNightMode: Boolean
) {
    val skyBrush = if (isNightMode) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF070B14),
                Color(0xFF0D1424),
                Color(0xFF172238),
                Color(0xFF1D2434)
            ),
            startY = 0f,
            endY = horizonY
        )
    } else {
        val tintTop = when (livery) {
            TrainLivery.VANDE_BHARAT -> Color(0xFFB7D0EC)
            TrainLivery.TEJAS_RAJDHANI -> Color(0xFFC8D7E8)
            TrainLivery.SHATABDI -> Color(0xFFB2D1EE)
            TrainLivery.MAHARAJAS_EXPRESS -> Color(0xFFC7CDD9)
        }
        Brush.verticalGradient(
            colors = listOf(
                tintTop,
                Color(0xFFDDE8F4),
                Color(0xFFF2ECE6)
            ),
            startY = 0f,
            endY = horizonY
        )
    }
    drawRect(brush = skyBrush, size = Size(w, horizonY + h * 0.04f))

    if (isNightMode) {
        // Subtle crisp starlight specks in upper sky
        val starCoords = listOf(
            0.09f to 0.08f, 0.21f to 0.12f, 0.34f to 0.06f, 0.49f to 0.11f,
            0.61f to 0.07f, 0.74f to 0.15f, 0.88f to 0.09f, 0.94f to 0.22f,
            0.14f to 0.24f, 0.42f to 0.22f, 0.56f to 0.20f, 0.81f to 0.25f
        )
        starCoords.forEachIndexed { idx, (sx, sy) ->
            drawCircle(
                color = Color(0xFFEAF2FF).copy(alpha = if (idx % 3 == 0) 0.55f else 0.28f),
                radius = if (idx % 4 == 0) 1.6f else 1.0f,
                center = Offset(sx * w, sy * h)
            )
        }
    } else {
        // Soft sunlit horizon atmospheric haze
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.52f),
                    Color.Transparent
                ),
                center = Offset(w * 0.86f, h * 0.28f),
                radius = w * 0.40f
            ),
            center = Offset(w * 0.86f, h * 0.28f),
            radius = w * 0.40f
        )
    }
}

private fun DrawScope.drawOheSystem(
    w: Float,
    h: Float,
    messengerWireY: Float,
    contactWireY: Float,
    groundY: Float,
    polePhase: Float,
    isNightMode: Boolean
) {
    val wireColor = if (isNightMode) Color(0xFF6B7B94) else Color(0xFF3E4652)
    val poleMetalLight = if (isNightMode) Color(0xFF3A4557) else Color(0xFF8C97A4)
    val poleMetalDark = if (isNightMode) Color(0xFF1D2430) else Color(0xFF535D6B)
    val insulatorColor = if (isNightMode) Color(0xFF473732) else Color(0xFF6D4C41)

    val poleSpacing = w * 0.42f
    val poleCount = 4
    val baseOffset = -polePhase * poleSpacing

    // Draw poles behind the catenary wires
    for (i in 0..poleCount) {
        val px = baseOffset + i * poleSpacing
        if (px < -w * 0.12f || px > w * 1.12f) continue

        val mastWidth = (w * 0.011f).coerceAtLeast(3.5f)
        val mastTopY = messengerWireY - h * 0.028f

        // Steel H-beam vertical mast
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(poleMetalDark, poleMetalLight, poleMetalDark),
                startX = px - mastWidth / 2f,
                endX = px + mastWidth / 2f
            ),
            topLeft = Offset(px - mastWidth / 2f, mastTopY),
            size = Size(mastWidth, groundY - mastTopY)
        )

        // Subtle steel flange rivets / lattice ticks
        val tickStep = h * 0.06f
        var ty = mastTopY + tickStep
        while (ty < groundY - tickStep * 0.5f) {
            drawLine(
                color = poleMetalDark.copy(alpha = 0.45f),
                start = Offset(px - mastWidth * 0.55f, ty),
                end = Offset(px + mastWidth * 0.55f, ty),
                strokeWidth = 1f
            )
            ty += tickStep
        }

        // Cantilever horizontal arm + diagonal brace strut
        val armTipX = px + w * 0.048f
        drawLine(
            color = poleMetalLight,
            start = Offset(px, messengerWireY + h * 0.008f),
            end = Offset(armTipX, messengerWireY + h * 0.002f),
            strokeWidth = 2.2f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = poleMetalDark,
            start = Offset(px, contactWireY + h * 0.08f),
            end = Offset(armTipX - w * 0.008f, messengerWireY + h * 0.004f),
            strokeWidth = 1.9f,
            cap = StrokeCap.Round
        )
        // Registration steady arm reaching contact wire
        drawLine(
            color = wireColor,
            start = Offset(px + w * 0.012f, contactWireY + h * 0.055f),
            end = Offset(armTipX - w * 0.005f, contactWireY),
            strokeWidth = 1.4f
        )

        // Ribbed ceramic insulators
        for (d in 0..2) {
            drawRoundRect(
                color = insulatorColor,
                topLeft = Offset(px + w * 0.008f + d * 3.5f, messengerWireY - 1.5f),
                size = Size(2.4f, 6.2f),
                cornerRadius = CornerRadius(1.2f, 1.2f)
            )
        }
    }

    // Sagging upper messenger wire between poles
    val messengerPath = Path()
    val sagDepth = h * 0.036f
    for (i in -1..poleCount) {
        val x0 = baseOffset + i * poleSpacing + w * 0.048f
        val x1 = x0 + poleSpacing
        if (i == -1) messengerPath.moveTo(x0, messengerWireY)
        messengerPath.quadraticTo(
            (x0 + x1) * 0.5f,
            messengerWireY + sagDepth,
            x1,
            messengerWireY
        )

        // Vertical dropper wires from messenger to flat contact wire
        val droppers = 5
        for (d in 1 until droppers) {
            val t = d.toFloat() / droppers.toFloat()
            val dx = x0 + (x1 - x0) * t
            if (dx in -4f..(w + 4f)) {
                val dy = messengerWireY + 4f * sagDepth * t * (1f - t)
                drawLine(
                    color = wireColor.copy(alpha = 0.58f),
                    start = Offset(dx, dy),
                    end = Offset(dx, contactWireY),
                    strokeWidth = 0.9f
                )
            }
        }
    }
    drawPath(
        path = messengerPath,
        color = wireColor.copy(alpha = 0.85f),
        style = Stroke(width = 1.4f)
    )

    // Flat energized contact wire
    drawLine(
        color = wireColor,
        start = Offset(0f, contactWireY),
        end = Offset(w, contactWireY),
        strokeWidth = 1.85f
    )
    // Specular metallic gleam line on contact wire
    drawLine(
        color = if (isNightMode) Color(0xFFAABBD6).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.45f),
        start = Offset(0f, contactWireY - 0.8f),
        end = Offset(w, contactWireY - 0.8f),
        strokeWidth = 0.7f
    )
}

private fun DrawScope.drawTrackAndParallaxSleepers(
    w: Float,
    h: Float,
    railTopY: Float,
    ballastBottomY: Float,
    sleeperPhase: Float,
    isNightMode: Boolean,
    noseTipX: Float,
    nightCabinGlow: Color
) {
    val railHeight = (h * 0.028f).coerceAtLeast(3.8f)
    val sleeperTopY = railTopY + railHeight * 0.72f
    val sleeperHeight = (h * 0.044f).coerceAtLeast(5.5f)

    // Crushed stone ballast embankment
    drawRect(
        brush = Brush.verticalGradient(
            colors = if (isNightMode) {
                listOf(Color(0xFF171B22), Color(0xFF111419), Color(0xFF0B0D11))
            } else {
                listOf(Color(0xFF7D7872), Color(0xFF635E58), Color(0xFF4C4742))
            },
            startY = railTopY,
            endY = ballastBottomY
        ),
        topLeft = Offset(0f, railTopY),
        size = Size(w, ballastBottomY - railTopY)
    )

    // Parallax concrete sleepers (ties) scrolling smoothly right-to-left
    val sleeperSpacing = w * 0.048f
    val sleeperWidth = sleeperSpacing * 0.42f
    val sleeperOffset = -sleeperPhase * sleeperSpacing
    val sleeperCount = (w / sleeperSpacing).toInt() + 3

    for (i in -1..sleeperCount) {
        val sx = sleeperOffset + i * sleeperSpacing
        if (sx + sleeperWidth < 0f || sx > w) continue

        val isLitAhead = isNightMode && sx > noseTipX - w * 0.01f
        val topColor = when {
            isLitAhead -> Color(0xFF565E6B)
            isNightMode -> Color(0xFF282D36)
            else -> Color(0xFFA09990)
        }
        val sideColor = when {
            isLitAhead -> Color(0xFF333944)
            isNightMode -> Color(0xFF181C22)
            else -> Color(0xFF6B655D)
        }

        // Trapezoidal sleeper block silhouette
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
                colors = listOf(topColor, sideColor),
                startY = sleeperTopY,
                endY = sleeperTopY + sleeperHeight
            )
        )

        // Subtle Pandrol clip fastener nubs
        drawRect(
            color = if (isNightMode) Color(0xFF14181F) else Color(0xFF423C36),
            topLeft = Offset(sx + sleeperWidth * 0.34f, sleeperTopY - railHeight * 0.18f),
            size = Size(sleeperWidth * 0.32f, railHeight * 0.34f)
        )
    }

    // Fine scrolling ballast gravel stones near bottom edge for motion texture
    val gravelSpacing = w * 0.036f
    val gravelOffset = -sleeperPhase * sleeperSpacing
    val gravelCount = (w / gravelSpacing).toInt() + 4
    val stoneColor = if (isNightMode) Color(0xFF2A313D) else Color(0xFF8E8880)
    for (i in -1..gravelCount) {
        val gx = gravelOffset + i * gravelSpacing
        val gy = sleeperTopY + sleeperHeight + ((i * 17) % 5) * (h * 0.011f)
        if (gx in -4f..(w + 4f) && gy < ballastBottomY) {
            drawOval(
                color = stoneColor.copy(alpha = 0.42f),
                topLeft = Offset(gx, gy),
                size = Size(3.6f, 2.0f)
            )
        }
    }

    // Steel rail base & web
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

    // Bright polished rail head specular strip
    drawLine(
        color = if (isNightMode) Color(0xFF8E9CB2).copy(alpha = 0.65f) else Color(0xFFF0F4F8),
        start = Offset(0f, railTopY + 0.6f),
        end = Offset(w, railTopY + 0.6f),
        strokeWidth = 1.6f
    )

    // At night, reflect the volumetric LED headlight along the railhead ahead of the nose
    if (isNightMode) {
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    nightCabinGlow.copy(alpha = 0.92f),
                    nightCabinGlow.copy(alpha = 0.45f),
                    Color.Transparent
                ),
                startX = noseTipX - w * 0.02f,
                endX = w
            ),
            start = Offset(noseTipX - w * 0.02f, railTopY + 0.6f),
            end = Offset(w, railTopY + 0.6f),
            strokeWidth = 2.6f
        )
    }
}

private fun DrawScope.drawUnderbodyGroundShadow(
    startX: Float,
    endX: Float,
    railTopY: Float,
    h: Float,
    isNightMode: Boolean
) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = if (isNightMode) 0.55f else 0.34f),
                Color.Transparent
            ),
            startY = railTopY,
            endY = railTopY + h * 0.06f
        ),
        topLeft = Offset(startX, railTopY),
        size = Size(endX - startX, h * 0.06f)
    )
}

private fun DrawScope.drawUnderbodyEquipment(
    frontStartX: Float,
    cabTransitionX: Float,
    bodyBottomY: Float,
    railTopY: Float,
    wheelCenterY: Float,
    w: Float,
    h: Float,
    isNightMode: Boolean
) {
    val boxTopY = bodyBottomY - h * 0.01f
    val boxBottomY = wheelCenterY + h * 0.012f
    val boxHeight = (boxBottomY - boxTopY).coerceAtLeast(4f)

    // Recessed dark underframe chassis beam spanning whole front coach
    drawRect(
        color = if (isNightMode) Color(0xFF0A0D12) else Color(0xFF1F242B),
        topLeft = Offset(frontStartX - w * 0.01f, boxTopY),
        size = Size(cabTransitionX - frontStartX + w * 0.14f, boxHeight * 0.42f)
    )

    val boxDark = if (isNightMode) Color(0xFF12161D) else Color(0xFF2B313A)
    val boxMid = if (isNightMode) Color(0xFF1D232E) else Color(0xFF47505C)
    val boxHighlight = if (isNightMode) Color(0xFF2E3645) else Color(0xFF6B7685)

    // Center battery / inverter cabinet
    val cabLeft = w * 0.39f
    val cabWidth = w * 0.105f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(boxHighlight, boxMid, boxDark),
            startY = boxTopY,
            endY = boxBottomY
        ),
        topLeft = Offset(cabLeft, boxTopY + boxHeight * 0.16f),
        size = Size(cabWidth, boxHeight * 0.78f),
        cornerRadius = CornerRadius(2.5f, 2.5f)
    )
    // Cooling louver slats
    for (s in 0..3) {
        val ly = boxTopY + boxHeight * (0.30f + s * 0.13f)
        drawLine(
            color = boxDark.copy(alpha = 0.7f),
            start = Offset(cabLeft + cabWidth * 0.14f, ly),
            end = Offset(cabLeft + cabWidth * 0.56f, ly),
            strokeWidth = 1.1f
        )
    }

    // Horizontal cylindrical air reservoir tanks
    val tankLeft = w * 0.506f
    val tankWidth = w * 0.056f
    val tankHeight = boxHeight * 0.44f
    val tankTop = boxTopY + boxHeight * 0.24f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(boxDark, boxHighlight, boxMid, boxDark),
            startY = tankTop,
            endY = tankTop + tankHeight
        ),
        topLeft = Offset(tankLeft, tankTop),
        size = Size(tankWidth, tankHeight),
        cornerRadius = CornerRadius(tankHeight / 2f, tankHeight / 2f)
    )

    // Secondary junction box on trailing coach side
    val trailBoxLeft = w * 0.108f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(boxHighlight, boxMid, boxDark),
            startY = boxTopY,
            endY = boxBottomY
        ),
        topLeft = Offset(trailBoxLeft, boxTopY + boxHeight * 0.18f),
        size = Size(w * 0.044f, boxHeight * 0.68f),
        cornerRadius = CornerRadius(2f, 2f)
    )
}

private fun DrawScope.drawBogieAssembly(
    centerX: Float,
    wheelCenterY: Float,
    wheelRadius: Float,
    railTopY: Float,
    bodyBottomY: Float,
    wheelAngleDeg: Float,
    isNightMode: Boolean
) {
    val halfWheelbase = wheelRadius * 2.55f
    val leftWheelX = centerX - halfWheelbase
    val rightWheelX = centerX + halfWheelbase

    // Rear shadow backing behind wheels
    drawRoundRect(
        color = Color.Black.copy(alpha = if (isNightMode) 0.72f else 0.48f),
        topLeft = Offset(centerX - halfWheelbase * 1.18f, bodyBottomY - wheelRadius * 0.35f),
        size = Size(halfWheelbase * 2.36f, wheelCenterY - bodyBottomY + wheelRadius * 0.65f),
        cornerRadius = CornerRadius(3f, 3f)
    )

    // Draw both flanged steel wheels
    drawFlangedWheel(leftWheelX, wheelCenterY, wheelRadius, wheelAngleDeg, isNightMode)
    drawFlangedWheel(rightWheelX, wheelCenterY, wheelRadius, wheelAngleDeg, isNightMode)

    // Steel H-frame sidebeam spanning between axleboxes
    val frameLight = if (isNightMode) Color(0xFF394252) else Color(0xFF6B7582)
    val frameMid = if (isNightMode) Color(0xFF222833) else Color(0xFF424A56)
    val frameDark = if (isNightMode) Color(0xFF10141A) else Color(0xFF22272F)

    val frameTop = wheelCenterY - wheelRadius * 0.92f
    val frameBottom = wheelCenterY + wheelRadius * 0.08f
    val beamPath = Path().apply {
        moveTo(leftWheelX - wheelRadius * 0.75f, frameTop + wheelRadius * 0.16f)
        lineTo(rightWheelX + wheelRadius * 0.75f, frameTop + wheelRadius * 0.16f)
        lineTo(rightWheelX + wheelRadius * 0.62f, frameBottom)
        lineTo(centerX + wheelRadius * 0.85f, frameBottom)
        lineTo(centerX + wheelRadius * 0.62f, frameBottom - wheelRadius * 0.28f)
        lineTo(centerX - wheelRadius * 0.62f, frameBottom - wheelRadius * 0.28f)
        lineTo(centerX - wheelRadius * 0.85f, frameBottom)
        lineTo(leftWheelX - wheelRadius * 0.62f, frameBottom)
        close()
    }
    drawPath(
        path = beamPath,
        brush = Brush.verticalGradient(
            colors = listOf(frameLight, frameMid, frameDark),
            startY = frameTop,
            endY = frameBottom
        )
    )

    // Central secondary air-spring bolster
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(frameLight, frameDark),
            startY = bodyBottomY - wheelRadius * 0.15f,
            endY = frameTop + wheelRadius * 0.45f
        ),
        topLeft = Offset(centerX - wheelRadius * 0.78f, bodyBottomY - wheelRadius * 0.15f),
        size = Size(wheelRadius * 1.56f, (frameTop + wheelRadius * 0.45f) - (bodyBottomY - wheelRadius * 0.15f)),
        cornerRadius = CornerRadius(2.5f, 2.5f)
    )

    // Primary coil springs above each axlebox
    listOf(leftWheelX, rightWheelX).forEach { ax ->
        val springW = wheelRadius * 0.68f
        val springTop = bodyBottomY + wheelRadius * 0.02f
        val springBot = wheelCenterY - wheelRadius * 0.36f
        val coils = 4
        val step = (springBot - springTop) / coils
        for (c in 0..coils) {
            val cy = springTop + c * step
            drawLine(
                color = if (isNightMode) Color(0xFF475266) else Color(0xFF838E9C),
                start = Offset(ax - springW * 0.48f, cy),
                end = Offset(ax + springW * 0.48f, cy - step * 0.35f),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round
            )
        }

        // Cast steel axlebox cap
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(frameLight, frameDark),
                startY = wheelCenterY - wheelRadius * 0.36f,
                endY = wheelCenterY + wheelRadius * 0.36f
            ),
            topLeft = Offset(ax - wheelRadius * 0.42f, wheelCenterY - wheelRadius * 0.32f),
            size = Size(wheelRadius * 0.84f, wheelRadius * 0.64f),
            cornerRadius = CornerRadius(2.5f, 2.5f)
        )
    }

    // Horizontal hydraulic yaw damper
    drawLine(
        color = if (isNightMode) Color(0xFF435066) else Color(0xFF7B8796),
        start = Offset(centerX - wheelRadius * 1.45f, frameTop + wheelRadius * 0.30f),
        end = Offset(centerX + wheelRadius * 0.35f, frameTop + wheelRadius * 0.30f),
        strokeWidth = 2.3f,
        cap = StrokeCap.Round
    )
    // Specular edge glint on top rail of bogie
    drawLine(
        color = Color.White.copy(alpha = if (isNightMode) 0.14f else 0.35f),
        start = Offset(leftWheelX - wheelRadius * 0.68f, frameTop + wheelRadius * 0.19f),
        end = Offset(rightWheelX + wheelRadius * 0.68f, frameTop + wheelRadius * 0.19f),
        strokeWidth = 0.8f
    )

    // Subtle tiny brake pad shadow touching wheel horizon
    drawLine(
        color = Color.Black.copy(alpha = 0.45f),
        start = Offset(leftWheelX - wheelRadius * 0.9f, railTopY),
        end = Offset(rightWheelX + wheelRadius * 0.9f, railTopY),
        strokeWidth = 1.1f
    )
}

private fun DrawScope.drawFlangedWheel(
    cx: Float,
    cy: Float,
    radius: Float,
    angleDeg: Float,
    isNightMode: Boolean
) {
    // Inner dark wheel flange peeking slightly below rail head shadow
    drawCircle(
        color = if (isNightMode) Color(0xFF14181F) else Color(0xFF282E36),
        radius = radius * 1.07f,
        center = Offset(cx, cy)
    )
    // Outer brushed steel wheel tread rim
    drawCircle(
        brush = Brush.radialGradient(
            colors = if (isNightMode) {
                listOf(Color(0xFF181D26), Color(0xFF2C3442), Color(0xFF667387))
            } else {
                listOf(Color(0xFF2A313A), Color(0xFF47505C), Color(0xFFC2CBD6))
            },
            center = Offset(cx, cy),
            radius = radius
        ),
        radius = radius,
        center = Offset(cx, cy)
    )
    // Dark recessed steel web plate
    drawCircle(
        color = if (isNightMode) Color(0xFF12161E) else Color(0xFF2B313B),
        radius = radius * 0.72f,
        center = Offset(cx, cy)
    )
    // Rotating hub bolts & subtle spoke sheen so motion feels genuinely alive
    rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
        for (i in 0 until 4) {
            val rad = i * (PI / 2.0)
            val bx = cx + cos(rad).toFloat() * radius * 0.48f
            val by = cy + sin(rad).toFloat() * radius * 0.48f
            drawCircle(
                color = if (isNightMode) Color(0xFF4D586B) else Color(0xFF8C97A6),
                radius = radius * 0.11f,
                center = Offset(bx, by)
            )
        }
        drawLine(
            color = Color.White.copy(alpha = if (isNightMode) 0.16f else 0.35f),
            start = Offset(cx - radius * 0.62f, cy),
            end = Offset(cx + radius * 0.62f, cy),
            strokeWidth = 1.0f
        )
    }
}

private fun DrawScope.drawArticulatedPantograph(
    baseCenterX: Float,
    roofY: Float,
    contactWireY: Float,
    w: Float,
    h: Float,
    isNightMode: Boolean,
    sparkAlpha: Float
) {
    val frameLight = if (isNightMode) Color(0xFF6A778C) else Color(0xFFA0AAB8)
    val frameDark = if (isNightMode) Color(0xFF2A3240) else Color(0xFF3E4652)
    val accentRed = if (isNightMode) Color(0xFF7D2E2E) else Color(0xFFB53B36)

    // Roof recess fairing bed
    val wellLeft = baseCenterX - w * 0.044f
    val wellWidth = w * 0.088f
    val baseTopY = roofY - h * 0.022f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(frameLight, frameDark),
            startY = baseTopY,
            endY = roofY + 2f
        ),
        topLeft = Offset(wellLeft, baseTopY + h * 0.008f),
        size = Size(wellWidth, h * 0.024f),
        cornerRadius = CornerRadius(3f, 3f)
    )

    // Ceramic standoff insulators
    val insPositions = listOf(-0.028f, 0.0f, 0.028f)
    insPositions.forEach { offsetFrac ->
        val ix = baseCenterX + w * offsetFrac
        drawRoundRect(
            color = if (isNightMode) Color(0xFF534039) else Color(0xFF785348),
            topLeft = Offset(ix - 2.2f, baseTopY - h * 0.012f),
            size = Size(4.4f, h * 0.024f),
            cornerRadius = CornerRadius(1.2f, 1.2f)
        )
    }

    // Articulated single-arm Z-type pantograph geometry
    val pivot = Offset(baseCenterX + w * 0.018f, baseTopY - h * 0.01f)
    val knee = Offset(baseCenterX - w * 0.048f, (baseTopY + contactWireY) * 0.50f)
    val headCenter = Offset(baseCenterX + w * 0.014f, contactWireY + h * 0.008f)

    // Lower arm + hydraulic damper
    drawLine(
        color = frameDark,
        start = pivot,
        end = knee,
        strokeWidth = 3.2f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = frameLight,
        start = pivot,
        end = knee,
        strokeWidth = 1.4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = accentRed,
        start = Offset(pivot.x - w * 0.018f, pivot.y),
        end = Offset((pivot.x + knee.x) * 0.52f, (pivot.y + knee.y) * 0.52f),
        strokeWidth = 2.0f,
        cap = StrokeCap.Round
    )

    // Upper push arm + parallel guide rod
    drawLine(
        color = frameDark,
        start = knee,
        end = headCenter,
        strokeWidth = 2.4f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = frameLight.copy(alpha = 0.8f),
        start = Offset(knee.x + 2f, knee.y - 3f),
        end = Offset(headCenter.x - 1f, headCenter.y - 2f),
        strokeWidth = 1.1f,
        cap = StrokeCap.Round
    )

    // Pivot knee joint pin
    drawCircle(color = frameDark, radius = 3.0f, center = knee)
    drawCircle(color = frameLight, radius = 1.3f, center = knee)

    // Dual-strip carbon collector head pan with down-curved horns
    val panHalfW = w * 0.036f
    val hornPath = Path().apply {
        moveTo(headCenter.x - panHalfW - w * 0.010f, contactWireY + h * 0.018f)
        quadraticTo(
            headCenter.x - panHalfW,
            contactWireY + h * 0.001f,
            headCenter.x - panHalfW * 0.72f,
            contactWireY + h * 0.002f
        )
        lineTo(headCenter.x + panHalfW * 0.72f, contactWireY + h * 0.002f)
        quadraticTo(
            headCenter.x + panHalfW,
            contactWireY + h * 0.001f,
            headCenter.x + panHalfW + w * 0.010f,
            contactWireY + h * 0.018f
        )
    }
    drawPath(
        path = hornPath,
        color = frameDark,
        style = Stroke(width = 2.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Bright top collector carbon strip touching the contact wire
    drawLine(
        color = if (isNightMode) Color(0xFF9EB0C9) else Color(0xFF20252C),
        start = Offset(headCenter.x - panHalfW * 0.65f, contactWireY + 0.8f),
        end = Offset(headCenter.x + panHalfW * 0.65f, contactWireY + 0.8f),
        strokeWidth = 2.0f,
        cap = StrokeCap.Round
    )

    // Tiny subtle electric arc glint on contact wire at night during high-speed travel
    if (sparkAlpha > 0.01f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = sparkAlpha * 0.95f),
                    Color(0xFF9ED5FF).copy(alpha = sparkAlpha * 0.65f),
                    Color.Transparent
                ),
                center = Offset(headCenter.x, contactWireY),
                radius = h * 0.055f
            ),
            center = Offset(headCenter.x, contactWireY),
            radius = h * 0.055f
        )
    }
}

private fun DrawScope.drawAccordionVestibule(
    startX: Float,
    endX: Float,
    topY: Float,
    bottomY: Float,
    isNightMode: Boolean
) {
    val bellowsWidth = endX - startX
    val height = bottomY - topY

    // Deep shadowed rubber core
    drawRect(
        color = if (isNightMode) Color(0xFF0A0C10) else Color(0xFF1A1E24),
        topLeft = Offset(startX, topY),
        size = Size(bellowsWidth, height)
    )

    // Steel end-frames on both adjacent coach walls
    val frameColor = if (isNightMode) Color(0xFF262D38) else Color(0xFF47505C)
    drawRect(color = frameColor, topLeft = Offset(startX - 1f, topY - 1f), size = Size(2.2f, height + 2f))
    drawRect(color = frameColor, topLeft = Offset(endX - 1.2f, topY - 1f), size = Size(2.2f, height + 2f))

    // 7 folded accordion pleats with alternating crease-to-ridge metallic rubber gradients
    val pleats = 7
    val pleatW = bellowsWidth / pleats
    for (p in 0 until pleats) {
        val px = startX + p * pleatW
        val ridgeColor = if (isNightMode) Color(0xFF2A313D) else Color(0xFF4D5562)
        val troughColor = if (isNightMode) Color(0xFF090B0E) else Color(0xFF161A1F)
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(troughColor, ridgeColor, troughColor),
                startX = px,
                endX = px + pleatW
            ),
            topLeft = Offset(px, topY + height * 0.015f),
            size = Size(pleatW, height * 0.97f)
        )
        // Subtle vertical specular highlight on outer fold crest
        drawLine(
            color = Color.White.copy(alpha = if (isNightMode) 0.08f else 0.16f),
            start = Offset(px + pleatW * 0.48f, topY + height * 0.04f),
            end = Offset(px + pleatW * 0.48f, bottomY - height * 0.04f),
            strokeWidth = 0.7f
        )
    }

    // Upper curved rubber rain-hood cap
    drawRoundRect(
        color = if (isNightMode) Color(0xFF1D222B) else Color(0xFF2E3540),
        topLeft = Offset(startX - 1.5f, topY - height * 0.028f),
        size = Size(bellowsWidth + 3f, height * 0.045f),
        cornerRadius = CornerRadius(2f, 2f)
    )

    // Draping pneumatic brake hoses & HEP jumper cables beneath the bellows
    val hoseColor = if (isNightMode) Color(0xFF1B2029) else Color(0xFF252B33)
    val midX = (startX + endX) * 0.5f
    val cable1 = Path().apply {
        moveTo(startX + bellowsWidth * 0.12f, bottomY - height * 0.02f)
        quadraticTo(midX, bottomY + height * 0.14f, endX - bellowsWidth * 0.12f, bottomY - height * 0.02f)
    }
    val cable2 = Path().apply {
        moveTo(startX + bellowsWidth * 0.24f, bottomY - height * 0.01f)
        quadraticTo(midX, bottomY + height * 0.09f, endX - bellowsWidth * 0.24f, bottomY - height * 0.01f)
    }
    drawPath(cable1, color = hoseColor, style = Stroke(width = 2.0f, cap = StrokeCap.Round))
    drawPath(cable2, color = hoseColor.copy(alpha = 0.85f), style = Stroke(width = 1.4f, cap = StrokeCap.Round))
}

private fun buildTrailingCoachPath(
    endX: Float,
    roofY: Float,
    bottomY: Float,
    h: Float
): Path = Path().apply {
    val startX = -h * 2.5f
    moveTo(startX, roofY)
    lineTo(endX - h * 0.015f, roofY)
    quadraticTo(endX, roofY + h * 0.004f, endX, roofY + h * 0.028f)
    lineTo(endX, bottomY - h * 0.012f)
    quadraticTo(endX, bottomY, endX - h * 0.012f, bottomY)
    lineTo(startX, bottomY)
    close()
}

private fun buildFrontCoachPath(
    startX: Float,
    cabTransitionX: Float,
    noseTipX: Float,
    roofY: Float,
    bottomY: Float,
    h: Float,
    isBulletNose: Boolean
): Path = Path().apply {
    val coachH = bottomY - roofY
    val noseSpan = noseTipX - cabTransitionX

    moveTo(startX, roofY + h * 0.026f)
    quadraticTo(startX, roofY + h * 0.004f, startX + h * 0.018f, roofY)
    lineTo(cabTransitionX, roofY)

    if (isBulletNose) {
        // Vande Bharat signature sculpted low-drag aerodynamic bullet nose
        cubicTo(
            cabTransitionX + noseSpan * 0.34f, roofY + coachH * 0.01f,
            cabTransitionX + noseSpan * 0.62f, roofY + coachH * 0.25f,
            cabTransitionX + noseSpan * 0.82f, roofY + coachH * 0.50f
        )
        cubicTo(
            cabTransitionX + noseSpan * 0.96f, roofY + coachH * 0.68f,
            noseTipX + noseSpan * 0.02f, roofY + coachH * 0.84f,
            noseTipX - noseSpan * 0.05f, bottomY
        )
    } else {
        // Sleek aerodynamic front express coach nose profile
        cubicTo(
            cabTransitionX + noseSpan * 0.30f, roofY + coachH * 0.015f,
            cabTransitionX + noseSpan * 0.56f, roofY + coachH * 0.22f,
            cabTransitionX + noseSpan * 0.78f, roofY + coachH * 0.54f
        )
        cubicTo(
            cabTransitionX + noseSpan * 0.92f, roofY + coachH * 0.73f,
            noseTipX + noseSpan * 0.01f, roofY + coachH * 0.88f,
            noseTipX - noseSpan * 0.04f, bottomY
        )
    }

    lineTo(startX + h * 0.012f, bottomY)
    quadraticTo(startX, bottomY, startX, bottomY - h * 0.012f)
    close()
}

private fun DrawScope.drawCoachWithLivery(
    path: Path,
    coachLeftX: Float,
    coachRightX: Float,
    roofY: Float,
    bottomY: Float,
    livery: TrainLivery,
    isFrontCoach: Boolean,
    cabTransitionX: Float,
    noseTipX: Float,
    w: Float,
    h: Float,
    isNightMode: Boolean,
    nightCabinGlow: Color
) {
    val coachH = bottomY - roofY
    val roofBandBottom = roofY + coachH * 0.165f

    clipPath(path) {
        when (livery) {
            TrainLivery.VANDE_BHARAT -> drawVandeBharatBody(
                coachLeftX, coachRightX, roofY, roofBandBottom, bottomY, coachH,
                isFrontCoach, cabTransitionX, noseTipX, w, h, isNightMode, nightCabinGlow
            )

            TrainLivery.TEJAS_RAJDHANI -> drawTejasRajdhaniBody(
                coachLeftX, coachRightX, roofY, roofBandBottom, bottomY, coachH,
                isFrontCoach, cabTransitionX, noseTipX, w, h, isNightMode, nightCabinGlow
            )

            TrainLivery.SHATABDI -> drawShatabdiBody(
                coachLeftX, coachRightX, roofY, roofBandBottom, bottomY, coachH,
                isFrontCoach, cabTransitionX, noseTipX, w, h, isNightMode, nightCabinGlow
            )

            TrainLivery.MAHARAJAS_EXPRESS -> drawMaharajasExpressBody(
                coachLeftX, coachRightX, roofY, roofBandBottom, bottomY, coachH,
                isFrontCoach, cabTransitionX, noseTipX, w, h, isNightMode, nightCabinGlow
            )
        }

        // Cylindrical metallic specular sheen & lower belly curve across entire coach
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = if (isNightMode) 0.10f else 0.34f),
                    0.11f to Color.White.copy(alpha = if (isNightMode) 0.04f else 0.16f),
                    0.22f to Color.Transparent,
                    0.56f to Color.Transparent,
                    0.82f to Color.Black.copy(alpha = 0.09f),
                    1.00f to Color.Black.copy(alpha = 0.28f)
                ),
                startY = roofY,
                endY = bottomY
            ),
            topLeft = Offset(coachLeftX, roofY),
            size = Size(coachRightX - coachLeftX + w * 0.05f, coachH)
        )

        // Subtle roof cantrail shadow crease separating roof fairing from sidewall
        drawLine(
            color = Color.Black.copy(alpha = if (isNightMode) 0.35f else 0.20f),
            start = Offset(coachLeftX, roofBandBottom),
            end = Offset(coachRightX, roofBandBottom),
            strokeWidth = 1.2f
        )

        // Ambient night darkening glaze so lit cabin windows & headlight gleam authentically
        if (isNightMode) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF060A14).copy(alpha = 0.56f),
                        Color(0xFF0A101E).copy(alpha = 0.38f),
                        Color(0xFF050810).copy(alpha = 0.52f)
                    ),
                    startY = roofY,
                    endY = bottomY
                ),
                topLeft = Offset(coachLeftX, roofY),
                size = Size(coachRightX - coachLeftX + w * 0.05f, coachH)
            )
        }
    }

    // Re-draw luminous night cabin glow OVER ambient darkening so windows truly glow!
    if (isNightMode) {
        drawNightWindowGlows(
            livery = livery,
            isFrontCoach = isFrontCoach,
            coachLeftX = coachLeftX,
            coachRightX = coachRightX,
            cabTransitionX = cabTransitionX,
            noseTipX = noseTipX,
            roofY = roofY,
            bottomY = bottomY,
            w = w,
            nightCabinGlow = nightCabinGlow
        )
    }

    // Crisp outer silhouette edge highlight & rim stroke
    drawPath(
        path = path,
        color = if (isNightMode) Color(0xFF9EB3D1).copy(alpha = 0.26f) else Color.Black.copy(alpha = 0.22f),
        style = Stroke(width = 1.2f)
    )
}

private fun DrawScope.drawVandeBharatBody(
    coachLeftX: Float,
    coachRightX: Float,
    roofY: Float,
    roofBandBottom: Float,
    bottomY: Float,
    coachH: Float,
    isFrontCoach: Boolean,
    cabTransitionX: Float,
    noseTipX: Float,
    w: Float,
    h: Float,
    isNightMode: Boolean,
    nightCabinGlow: Color
) {
    val royalBlue = Color(0xFF123B8A)
    val royalBlueBright = Color(0xFF1E56BA)
    val royalBlueDark = Color(0xFF0A2254)
    val glassDark = Color(0xFF181E26)

    // Pearl-white metallic body base
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFFFFFFF), Color(0xFFF5F7FA), Color(0xFFE7ECF3), Color(0xFFD1DAE6)),
            startY = roofY,
            endY = bottomY
        ),
        topLeft = Offset(coachLeftX, roofY),
        size = Size(coachRightX - coachLeftX + w * 0.05f, coachH)
    )

    // Subtle cool-silver roof band
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFF7F9FC), Color(0xFFDCE3EC)),
            startY = roofY,
            endY = roofBandBottom
        ),
        topLeft = Offset(coachLeftX, roofY),
        size = Size(coachRightX - coachLeftX + w * 0.05f, roofBandBottom - roofY)
    )

    // Continuous dark flush window band (exact Vande Bharat signature ribbon)
    val winBandTop = roofY + coachH * 0.26f
    val winBandBottom = roofY + coachH * 0.59f
    val winBandEndX = if (isFrontCoach) cabTransitionX - w * 0.068f else coachRightX - w * 0.056f
    val winBandStartX = if (isFrontCoach) coachLeftX + w * 0.068f else coachLeftX
    val winBandRect = RoundRect(
        left = winBandStartX,
        top = winBandTop,
        right = winBandEndX,
        bottom = winBandBottom,
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawGlassSurface(winBandRect, glassDark, isNightMode, nightCabinGlow, showVerticalDividers = true)

    // Thin royal blue waist stripe running beneath window band
    val stripeTop = roofY + coachH * 0.675f
    val stripeH = coachH * 0.042f
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(royalBlueBright, royalBlue, royalBlueDark),
            startY = stripeTop,
            endY = stripeTop + stripeH
        ),
        topLeft = Offset(coachLeftX, stripeTop),
        size = Size((if (isFrontCoach) cabTransitionX + w * 0.025f else coachRightX) - coachLeftX, stripeH)
    )

    // Subtle royal blue upper cantrail pinstripe
    drawRect(
        color = royalBlue,
        topLeft = Offset(coachLeftX, roofBandBottom - coachH * 0.012f),
        size = Size((if (isFrontCoach) cabTransitionX + w * 0.02f else coachRightX) - coachLeftX, coachH * 0.024f)
    )

    // Blue vertical plug-door accents framing doors (reference photo detail)
    if (isFrontCoach) {
        drawVandeBharatDoor(coachLeftX + w * 0.018f, roofY + coachH * 0.19f, w * 0.036f, coachH * 0.77f, royalBlue, glassDark, isNightMode, nightCabinGlow)
        drawVandeBharatDoor(cabTransitionX - w * 0.054f, roofY + coachH * 0.19f, w * 0.036f, coachH * 0.77f, royalBlue, glassDark, isNightMode, nightCabinGlow)

        // Sweeping royal blue nose cone trim wrapping from roof over front nose to lower skirt
        val noseSpan = noseTipX - cabTransitionX
        val blueSweep = Path().apply {
            moveTo(cabTransitionX - w * 0.008f, roofY)
            cubicTo(
                cabTransitionX + noseSpan * 0.34f, roofY + coachH * 0.01f,
                cabTransitionX + noseSpan * 0.62f, roofY + coachH * 0.25f,
                cabTransitionX + noseSpan * 0.82f, roofY + coachH * 0.50f
            )
            cubicTo(
                cabTransitionX + noseSpan * 0.96f, roofY + coachH * 0.68f,
                noseTipX + noseSpan * 0.02f, roofY + coachH * 0.84f,
                noseTipX - noseSpan * 0.05f, bottomY
            )
            lineTo(noseTipX - noseSpan * 0.32f, bottomY)
            cubicTo(
                noseTipX - noseSpan * 0.19f, roofY + coachH * 0.78f,
                cabTransitionX + noseSpan * 0.64f, roofY + coachH * 0.54f,
                cabTransitionX + noseSpan * 0.36f, roofY + coachH * 0.24f
            )
            cubicTo(
                cabTransitionX + noseSpan * 0.20f, roofY + coachH * 0.11f,
                cabTransitionX + noseSpan * 0.06f, roofY + coachH * 0.06f,
                cabTransitionX - w * 0.008f, roofY + coachH * 0.06f
            )
            close()
        }
        drawPath(
            path = blueSweep,
            brush = Brush.linearGradient(
                colors = listOf(royalBlueBright, royalBlue, royalBlueDark),
                start = Offset(cabTransitionX, roofY),
                end = Offset(noseTipX, bottomY)
            )
        )

        // Small sweeping white inner cheek highlight along the blue nose edge
        val cheekLine = Path().apply {
            moveTo(cabTransitionX - w * 0.008f, roofY + coachH * 0.065f)
            cubicTo(
                cabTransitionX + noseSpan * 0.28f, roofY + coachH * 0.11f,
                cabTransitionX + noseSpan * 0.66f, roofY + coachH * 0.52f,
                noseTipX - noseSpan * 0.28f, bottomY
            )
        }
        drawPath(cheekLine, color = Color.White.copy(alpha = 0.70f), style = Stroke(width = 1.6f))

        // Angled flush driver cab side window
        val cabWinPath = Path().apply {
            moveTo(cabTransitionX - w * 0.010f, winBandTop + coachH * 0.02f)
            lineTo(cabTransitionX + noseSpan * 0.26f, winBandTop + coachH * 0.04f)
            lineTo(cabTransitionX + noseSpan * 0.42f, winBandBottom - coachH * 0.02f)
            lineTo(cabTransitionX - w * 0.010f, winBandBottom - coachH * 0.02f)
            close()
        }
        drawPath(cabWinPath, color = glassDark)
        clipPath(cabWinPath) {
            drawDiagonalGlassReflection(
                left = cabTransitionX - w * 0.012f,
                top = winBandTop,
                right = cabTransitionX + noseSpan * 0.44f,
                bottom = winBandBottom,
                isNightMode = isNightMode
            )
        }

        // Front windshield glass profile on sloped nose forehead
        val windshieldPath = Path().apply {
            moveTo(cabTransitionX + noseSpan * 0.30f, roofY + coachH * 0.09f)
            lineTo(cabTransitionX + noseSpan * 0.46f, roofY + coachH * 0.14f)
            lineTo(cabTransitionX + noseSpan * 0.68f, roofY + coachH * 0.39f)
            lineTo(cabTransitionX + noseSpan * 0.55f, roofY + coachH * 0.41f)
            close()
        }
        drawPath(windshieldPath, color = Color(0xFF0E131B))
        drawLine(
            color = Color.White.copy(alpha = 0.38f),
            start = Offset(cabTransitionX + noseSpan * 0.36f, roofY + coachH * 0.15f),
            end = Offset(cabTransitionX + noseSpan * 0.58f, roofY + coachH * 0.35f),
            strokeWidth = 2.2f
        )
        // Subtle wiper blade
        drawLine(
            color = Color(0xFF2B323C),
            start = Offset(cabTransitionX + noseSpan * 0.57f, roofY + coachH * 0.39f),
            end = Offset(cabTransitionX + noseSpan * 0.44f, roofY + coachH * 0.22f),
            strokeWidth = 1.4f
        )

        // Recessed lower white-silver aerodynamic cheek contour panel seam
        drawLine(
            color = Color(0xFFBAC5D4),
            start = Offset(cabTransitionX + noseSpan * 0.10f, stripeTop + stripeH),
            end = Offset(noseTipX - noseSpan * 0.34f, bottomY - coachH * 0.06f),
            strokeWidth = 1.0f
        )
    } else {
        drawVandeBharatDoor(coachRightX - w * 0.044f, roofY + coachH * 0.19f, w * 0.032f, coachH * 0.77f, royalBlue, glassDark, isNightMode, nightCabinGlow)
    }

    // Subtle tiny circular emblem centered on lower skirt below continuous window band
    if (isFrontCoach) {
        drawSmallEmblem(
            cx = (coachLeftX + cabTransitionX) * 0.50f,
            cy = roofY + coachH * 0.83f,
            radius = h * 0.017f,
            outerColor = royalBlue,
            innerColor = Color(0xFFD93829)
        )
    }
}

private fun DrawScope.drawVandeBharatDoor(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    royalBlue: Color,
    glassDark: Color,
    isNightMode: Boolean,
    nightCabinGlow: Color
) {
    // Blue vertical accent framing bar on left edge of plug door
    drawRect(
        color = royalBlue,
        topLeft = Offset(left, top),
        size = Size(width * 0.28f, height)
    )
    // Door panel hairline border
    drawRoundRect(
        color = Color(0xFFAEB9C8),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(2.5f, 2.5f),
        style = Stroke(width = 1.0f)
    )
    // Tall narrow glazed door window
    val doorWin = RoundRect(
        left = left + width * 0.38f,
        top = top + height * 0.12f,
        right = left + width * 0.82f,
        bottom = top + height * 0.56f,
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawGlassSurface(doorWin, glassDark, isNightMode, nightCabinGlow, showVerticalDividers = false)
}

private fun DrawScope.drawTejasRajdhaniBody(
    coachLeftX: Float,
    coachRightX: Float,
    roofY: Float,
    roofBandBottom: Float,
    bottomY: Float,
    coachH: Float,
    isFrontCoach: Boolean,
    cabTransitionX: Float,
    noseTipX: Float,
    w: Float,
    h: Float,
    isNightMode: Boolean,
    nightCabinGlow: Color
) {
    val saffron = Color(0xFFF28C18)
    val gold = Color(0xFFF9C53A)
    val burntOrange = Color(0xFFC85A0E)
    val roofSilver = Color(0xFFE6E8EB)

    // Golden-saffron metallic body gradient
    drawRect(
        brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to gold,
                0.28f to Color(0xFFF8B32A),
                0.55f to saffron,
                0.85f to Color(0xFFD96D12),
                1.00f to burntOrange
            ),
            startY = roofBandBottom,
            endY = bottomY
        ),
        topLeft = Offset(coachLeftX, roofY),
        size = Size(coachRightX - coachLeftX + w * 0.05f, coachH)
    )

    // Subtle horizontal sinusoidal burnt-orange wave lines across coach body (reference photo signature!)
    val waveStart = coachLeftX
    val waveEnd = coachRightX + w * 0.03f
    val waveCount = 13
    val waveBandTop = roofBandBottom + coachH * 0.03f
    val waveBandH = bottomY - waveBandTop - coachH * 0.04f
    val waveStepY = waveBandH / waveCount
    val wavelength = w * 0.092f
    val amplitude = h * 0.011f

    for (i in 0..waveCount) {
        val baseY = waveBandTop + i * waveStepY
        val phaseShift = i * 0.52f
        val wavePath = Path()
        var x = waveStart
        var first = true
        while (x <= waveEnd) {
            val y = baseY + sin((x / wavelength) * 2f * PI.toFloat() + phaseShift) * amplitude
            if (first) {
                wavePath.moveTo(x, y)
                first = false
            } else {
                wavePath.lineTo(x, y)
            }
            x += w * 0.015f
        }
        drawPath(
            path = wavePath,
            color = burntOrange.copy(alpha = if (i % 2 == 0) 0.42f else 0.24f),
            style = Stroke(width = if (i % 3 == 0) 1.7f else 1.1f)
        )
    }

    // Subtle warm golden sunburst sheen accent mid-coach (echoes reference photo highlight)
    if (isFrontCoach) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFE57F).copy(alpha = 0.26f), Color.Transparent),
                center = Offset(w * 0.46f, roofY + coachH * 0.60f),
                radius = w * 0.16f
            ),
            center = Offset(w * 0.46f, roofY + coachH * 0.60f),
            radius = w * 0.16f
        )
    }

    // Brushed metallic silver roof
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFF6F7F9), roofSilver, Color(0xFFBAC0C9)),
            startY = roofY,
            endY = roofBandBottom
        ),
        topLeft = Offset(coachLeftX, roofY),
        size = Size(coachRightX - coachLeftX + w * 0.05f, roofBandBottom - roofY)
    )

    // Thin burnt-orange lower skirt trim bar
    drawRect(
        color = burntOrange.copy(alpha = 0.85f),
        topLeft = Offset(coachLeftX, bottomY - coachH * 0.055f),
        size = Size(coachRightX - coachLeftX + w * 0.05f, coachH * 0.055f)
    )

    // Spaced rounded-rectangle windows
    val winTop = roofY + coachH * 0.28f
    val winBottom = roofY + coachH * 0.58f
    val windowXs = if (isFrontCoach) {
        computeSpacedWindows(
            startX = coachLeftX + w * 0.072f,
            endX = cabTransitionX - w * 0.068f,
            count = 5,
            gapRatio = 0.30f
        )
    } else {
        computeSpacedWindows(
            startX = coachLeftX + w * 0.01f,
            endX = coachRightX - w * 0.056f,
            count = 3,
            gapRatio = 0.30f
        )
    }
    windowXs.forEach { (wl, wr) ->
        val rr = RoundRect(wl, winTop, wr, winBottom, CornerRadius(4.5f, 4.5f))
        drawGlassSurface(rr, Color(0xFF1A222E), isNightMode, nightCabinGlow, showVerticalDividers = false)
        drawRoundRect(
            color = Color(0xFF231914),
            topLeft = Offset(wl, winTop),
            size = Size(wr - wl, winBottom - winTop),
            cornerRadius = CornerRadius(4.5f, 4.5f),
            style = Stroke(width = 1.6f)
        )
    }

    // Coach end doors & nose cab glass
    if (isFrontCoach) {
        drawStandardDoor(coachLeftX + w * 0.016f, roofY + coachH * 0.22f, w * 0.036f, coachH * 0.74f, burntOrange, isNightMode, nightCabinGlow)
        drawStandardDoor(cabTransitionX - w * 0.052f, roofY + coachH * 0.22f, w * 0.036f, coachH * 0.74f, burntOrange, isNightMode, nightCabinGlow)
        drawAerodynamicCabGlass(cabTransitionX, noseTipX, roofY, coachH, isNightMode, trimColor = burntOrange)
    } else {
        drawStandardDoor(coachRightX - w * 0.044f, roofY + coachH * 0.22f, w * 0.034f, coachH * 0.74f, burntOrange, isNightMode, nightCabinGlow)
    }
}

private fun DrawScope.drawShatabdiBody(
    coachLeftX: Float,
    coachRightX: Float,
    roofY: Float,
    roofBandBottom: Float,
    bottomY: Float,
    coachH: Float,
    isFrontCoach: Boolean,
    cabTransitionX: Float,
    noseTipX: Float,
    w: Float,
    h: Float,
    isNightMode: Boolean,
    nightCabinGlow: Color
) {
    val skyBlue = Color(0xFF3A9AD9)
    val skyBlueBright = Color(0xFF5CB6F0)
    val skyBlueDeep = Color(0xFF2372A8)
    val greySkirt = Color(0xFF9AA3AC)
    val greyRoof = Color(0xFFB4BCC4)

    val bandBottomY = roofY + coachH * 0.655f

    // Bright sky-blue upper window band
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(skyBlueBright, skyBlue, skyBlueDeep),
            startY = roofBandBottom,
            endY = bandBottomY
        ),
        topLeft = Offset(coachLeftX, roofY),
        size = Size(coachRightX - coachLeftX + w * 0.05f, bandBottomY - roofY)
    )

    // Metallic silver-grey roof
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFDDE3EA), greyRoof, Color(0xFF8B95A1)),
            startY = roofY,
            endY = roofBandBottom
        ),
        topLeft = Offset(coachLeftX, roofY),
        size = Size(coachRightX - coachLeftX + w * 0.05f, roofBandBottom - roofY)
    )

    // Metallic silver-grey lower skirt
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFC0C8D1), greySkirt, Color(0xFF707985)),
            startY = bandBottomY,
            endY = bottomY
        ),
        topLeft = Offset(coachLeftX, bandBottomY),
        size = Size(coachRightX - coachLeftX + w * 0.05f, bottomY - bandBottomY)
    )

    // Crisp horizontal highlight line along the two-tone seam
    drawLine(
        color = Color.White.copy(alpha = 0.55f),
        start = Offset(coachLeftX, bandBottomY + 0.8f),
        end = Offset(coachRightX + w * 0.04f, bandBottomY + 0.8f),
        strokeWidth = 1.2f
    )

    // Evenly spaced rounded-rectangle windows
    val winTop = roofY + coachH * 0.285f
    val winBottom = roofY + coachH * 0.575f
    val windowXs = if (isFrontCoach) {
        computeSpacedWindows(
            startX = coachLeftX + w * 0.072f,
            endX = cabTransitionX - w * 0.068f,
            count = 5,
            gapRatio = 0.29f
        )
    } else {
        computeSpacedWindows(
            startX = coachLeftX + w * 0.01f,
            endX = coachRightX - w * 0.056f,
            count = 3,
            gapRatio = 0.29f
        )
    }
    windowXs.forEach { (wl, wr) ->
        val rr = RoundRect(wl, winTop, wr, winBottom, CornerRadius(4.2f, 4.2f))
        drawGlassSurface(rr, Color(0xFF1A2533), isNightMode, nightCabinGlow, showVerticalDividers = false)
        drawRoundRect(
            color = Color(0xFF202A36),
            topLeft = Offset(wl, winTop),
            size = Size(wr - wl, winBottom - winTop),
            cornerRadius = CornerRadius(4.2f, 4.2f),
            style = Stroke(width = 1.4f)
        )
    }

    // Recessed silver-grey doors & nose cab glass
    if (isFrontCoach) {
        drawStandardDoor(coachLeftX + w * 0.016f, roofY + coachH * 0.20f, w * 0.036f, coachH * 0.76f, Color(0xFF697482), isNightMode, nightCabinGlow)
        drawStandardDoor(cabTransitionX - w * 0.052f, roofY + coachH * 0.20f, w * 0.036f, coachH * 0.76f, Color(0xFF697482), isNightMode, nightCabinGlow)
        drawSmallEmblem(
            cx = (coachLeftX + cabTransitionX) * 0.50f,
            cy = bandBottomY + (bottomY - bandBottomY) * 0.45f,
            radius = h * 0.017f,
            outerColor = Color(0xFFC4322A),
            innerColor = Color(0xFFF2D070)
        )
        drawAerodynamicCabGlass(cabTransitionX, noseTipX, roofY, coachH, isNightMode, trimColor = greyRoof)
    } else {
        drawStandardDoor(coachRightX - w * 0.044f, roofY + coachH * 0.20f, w * 0.034f, coachH * 0.76f, Color(0xFF697482), isNightMode, nightCabinGlow)
    }
}

private fun DrawScope.drawMaharajasExpressBody(
    coachLeftX: Float,
    coachRightX: Float,
    roofY: Float,
    roofBandBottom: Float,
    bottomY: Float,
    coachH: Float,
    isFrontCoach: Boolean,
    cabTransitionX: Float,
    noseTipX: Float,
    w: Float,
    h: Float,
    isNightMode: Boolean,
    nightCabinGlow: Color
) {
    val royalMaroon = Color(0xFF63101B)
    val maroonBright = Color(0xFF831B28)
    val maroonDeep = Color(0xFF3A070D)
    val gold = Color(0xFFE6C567)
    val goldLight = Color(0xFFF7E29C)
    val goldDark = Color(0xFFAB832A)
    val champagneRoof = Color(0xFFC8C3B8)

    // Deep royal maroon metallic body gradient
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(maroonBright, royalMaroon, Color(0xFF4D0A13), maroonDeep),
            startY = roofBandBottom,
            endY = bottomY
        ),
        topLeft = Offset(coachLeftX, roofY),
        size = Size(coachRightX - coachLeftX + w * 0.05f, coachH)
    )

    // Champagne-silver metallic roof
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color(0xFFEBE7DE), champagneRoof, Color(0xFF969084)),
            startY = roofY,
            endY = roofBandBottom
        ),
        topLeft = Offset(coachLeftX, roofY),
        size = Size(coachRightX - coachLeftX + w * 0.05f, roofBandBottom - roofY)
    )

    // Subtle thin gold cornice trim right under roof
    drawRect(
        brush = Brush.horizontalGradient(
            colors = listOf(goldDark, goldLight, gold, goldDark),
            startX = coachLeftX,
            endX = coachRightX
        ),
        topLeft = Offset(coachLeftX, roofBandBottom),
        size = Size(coachRightX - coachLeftX + w * 0.05f, coachH * 0.018f)
    )

    // 5 crisp horizontal gold pinstripes on lower skirt (reference photo signature!)
    val skirtStartY = roofY + coachH * 0.725f
    val stripeSpacing = coachH * 0.050f
    val stripeThickness = (coachH * 0.022f).coerceAtLeast(1.8f)

    // Subtle low-opacity repeating gold crown motifs on upper maroon wall (reference photo!)
    val motifSpacingX = w * 0.028f
    val motifSpacingY = coachH * 0.13f
    val motifRows = 4
    val motifStartY = roofBandBottom + coachH * 0.065f
    for (row in 0 until motifRows) {
        val my = motifStartY + row * motifSpacingY
        if (my > skirtStartY - h * 0.02f) continue
        val offsetX = if (row % 2 == 1) motifSpacingX * 0.5f else 0f
        var mx = coachLeftX + offsetX
        while (mx < coachRightX - w * 0.01f) {
            drawTinyGoldCrown(
                cx = mx,
                cy = my,
                size = h * 0.014f,
                color = gold.copy(alpha = 0.28f)
            )
            mx += motifSpacingX
        }
    }

    for (s in 0 until 5) {
        val sy = skirtStartY + s * stripeSpacing
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(goldLight, gold, goldDark),
                startY = sy,
                endY = sy + stripeThickness
            ),
            topLeft = Offset(coachLeftX, sy),
            size = Size(coachRightX - coachLeftX + w * 0.05f, stripeThickness)
        )
    }

    // Wide brass-framed windows (generous luxury suite proportions)
    val winTop = roofY + coachH * 0.265f
    val winBottom = roofY + coachH * 0.625f
    val windowXs = if (isFrontCoach) {
        computeSpacedWindows(
            startX = coachLeftX + w * 0.078f,
            endX = cabTransitionX - w * 0.088f,
            count = 3,
            gapRatio = 0.26f
        )
    } else {
        computeSpacedWindows(
            startX = coachLeftX + w * 0.01f,
            endX = coachRightX - w * 0.058f,
            count = 2,
            gapRatio = 0.26f
        )
    }
    windowXs.forEach { (wl, wr) ->
        val rr = RoundRect(wl, winTop, wr, winBottom, CornerRadius(4.0f, 4.0f))
        drawGlassSurface(rr, Color(0xFF1E1712), isNightMode, nightCabinGlow, showVerticalDividers = false, warmInterior = true)
        // Beveled outer brass/gold window frame
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(goldLight, gold, goldDark),
                startY = winTop,
                endY = winBottom
            ),
            topLeft = Offset(wl, winTop),
            size = Size(wr - wl, winBottom - winTop),
            cornerRadius = CornerRadius(4.0f, 4.0f),
            style = Stroke(width = 2.4f)
        )
        // Hairline inner dark frame shadow
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.55f),
            topLeft = Offset(wl + 1.4f, winTop + 1.4f),
            size = Size((wr - wl) - 2.8f, (winBottom - winTop) - 2.8f),
            cornerRadius = CornerRadius(3.0f, 3.0f),
            style = Stroke(width = 0.8f)
        )
    }

    // Small circular gold Maharajas' Express emblem medallion
    if (isFrontCoach) {
        drawMaharajaEmblem(
            cx = cabTransitionX - w * 0.068f,
            cy = roofY + coachH * 0.44f,
            radius = h * 0.036f,
            gold = gold,
            goldLight = goldLight,
            maroon = maroonDeep
        )
        drawStandardDoor(coachLeftX + w * 0.018f, roofY + coachH * 0.21f, w * 0.036f, coachH * 0.74f, gold, isNightMode, nightCabinGlow)
        drawAerodynamicCabGlass(cabTransitionX, noseTipX, roofY, coachH, isNightMode, trimColor = gold)
    } else {
        drawStandardDoor(coachRightX - w * 0.044f, roofY + coachH * 0.21f, w * 0.034f, coachH * 0.74f, gold, isNightMode, nightCabinGlow)
    }
}

private fun DrawScope.drawTinyGoldCrown(cx: Float, cy: Float, size: Float, color: Color) {
    val crown = Path().apply {
        moveTo(cx - size * 0.65f, cy + size * 0.35f)
        lineTo(cx - size * 0.78f, cy - size * 0.25f)
        lineTo(cx - size * 0.30f, cy + size * 0.04f)
        lineTo(cx, cy - size * 0.45f)
        lineTo(cx + size * 0.30f, cy + size * 0.04f)
        lineTo(cx + size * 0.78f, cy - size * 0.25f)
        lineTo(cx + size * 0.65f, cy + size * 0.35f)
        close()
    }
    drawPath(crown, color = color)
}

private fun DrawScope.drawMaharajaEmblem(
    cx: Float,
    cy: Float,
    radius: Float,
    gold: Color,
    goldLight: Color,
    maroon: Color
) {
    drawCircle(color = gold, radius = radius, center = Offset(cx, cy))
    drawCircle(color = maroon, radius = radius * 0.82f, center = Offset(cx, cy))
    drawCircle(
        color = goldLight,
        radius = radius * 0.68f,
        center = Offset(cx, cy),
        style = Stroke(width = 0.9f)
    )
    drawTinyGoldCrown(cx = cx, cy = cy - radius * 0.04f, size = radius * 0.56f, color = goldLight)
}

private fun DrawScope.drawSmallEmblem(
    cx: Float,
    cy: Float,
    radius: Float,
    outerColor: Color,
    innerColor: Color
) {
    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = radius * 1.1f, center = Offset(cx, cy))
    drawCircle(color = outerColor, radius = radius, center = Offset(cx, cy))
    drawCircle(color = innerColor, radius = radius * 0.52f, center = Offset(cx, cy))
}

private fun DrawScope.drawStandardDoor(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    accentTrim: Color,
    isNightMode: Boolean,
    nightCabinGlow: Color
) {
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.22f),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = CornerRadius(2f, 2f),
        style = Stroke(width = 1.2f)
    )
    // Narrow vertical door glass
    val rr = RoundRect(
        left = left + width * 0.28f,
        top = top + height * 0.14f,
        right = left + width * 0.72f,
        bottom = top + height * 0.54f,
        cornerRadius = CornerRadius(2.8f, 2.8f)
    )
    drawGlassSurface(rr, Color(0xFF19202B), isNightMode, nightCabinGlow, showVerticalDividers = false)
    // Stainless / trim vertical grab handle
    drawLine(
        color = accentTrim.copy(alpha = 0.85f),
        start = Offset(left + width * 0.14f, top + height * 0.42f),
        end = Offset(left + width * 0.14f, top + height * 0.78f),
        strokeWidth = 1.4f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawAerodynamicCabGlass(
    cabTransitionX: Float,
    noseTipX: Float,
    roofY: Float,
    coachH: Float,
    isNightMode: Boolean,
    trimColor: Color
) {
    val noseSpan = noseTipX - cabTransitionX
    val winTop = roofY + coachH * 0.25f
    val winBot = roofY + coachH * 0.53f

    // Driver side window
    val sideWin = Path().apply {
        moveTo(cabTransitionX - noseSpan * 0.02f, winTop)
        lineTo(cabTransitionX + noseSpan * 0.28f, winTop + coachH * 0.02f)
        lineTo(cabTransitionX + noseSpan * 0.40f, winBot)
        lineTo(cabTransitionX - noseSpan * 0.02f, winBot)
        close()
    }
    drawPath(sideWin, color = Color(0xFF121822))
    clipPath(sideWin) {
        drawDiagonalGlassReflection(
            left = cabTransitionX - noseSpan * 0.04f,
            top = winTop,
            right = cabTransitionX + noseSpan * 0.42f,
            bottom = winBot,
            isNightMode = isNightMode
        )
    }
    drawPath(sideWin, color = trimColor.copy(alpha = 0.75f), style = Stroke(width = 1.1f))

    // Sloped front windshield glass
    val frontGlass = Path().apply {
        moveTo(cabTransitionX + noseSpan * 0.34f, roofY + coachH * 0.13f)
        lineTo(cabTransitionX + noseSpan * 0.49f, roofY + coachH * 0.19f)
        lineTo(cabTransitionX + noseSpan * 0.67f, roofY + coachH * 0.43f)
        lineTo(cabTransitionX + noseSpan * 0.53f, roofY + coachH * 0.44f)
        close()
    }
    drawPath(frontGlass, color = Color(0xFF0E131B))
    drawLine(
        color = Color.White.copy(alpha = if (isNightMode) 0.18f else 0.42f),
        start = Offset(cabTransitionX + noseSpan * 0.39f, roofY + coachH * 0.18f),
        end = Offset(cabTransitionX + noseSpan * 0.58f, roofY + coachH * 0.37f),
        strokeWidth = 1.9f
    )
}

private fun DrawScope.drawGlassSurface(
    rect: RoundRect,
    baseColor: Color,
    isNightMode: Boolean,
    nightCabinGlow: Color,
    showVerticalDividers: Boolean,
    warmInterior: Boolean = false
) {
    val winPath = Path().apply { addRoundRect(rect) }
    val h = rect.bottom - rect.top

    // Base dark tinted glass gradient
    drawPath(
        path = winPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                baseColor.copy(alpha = 0.96f),
                Color(0xFF0D131A),
                baseColor.copy(alpha = 0.92f)
            ),
            startY = rect.top,
            endY = rect.bottom
        )
    )

    clipPath(winPath) {
        if (!isNightMode && warmInterior) {
            // Subtle warm interior wood/curtain depth for Maharajas' Express in daylight
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF423121).copy(alpha = 0.42f), Color.Transparent),
                    startY = rect.top,
                    endY = rect.bottom
                ),
                topLeft = Offset(rect.left, rect.top),
                size = Size(rect.width, h)
            )
        }

        // Diagonal tinted-glass sky reflections
        drawDiagonalGlassReflection(
            left = rect.left,
            top = rect.top,
            right = rect.right,
            bottom = rect.bottom,
            isNightMode = isNightMode
        )

        // Window bay mullions for continuous flush band (Vande Bharat)
        if (showVerticalDividers) {
            val bays = 6
            val bayW = rect.width / bays
            for (b in 1 until bays) {
                val bx = rect.left + b * bayW
                drawLine(
                    color = Color.Black.copy(alpha = 0.65f),
                    start = Offset(bx, rect.top),
                    end = Offset(bx, rect.bottom),
                    strokeWidth = 2.0f
                )
            }
        }
    }

    // Crisp rim highlight on upper edge of tinted glass
    drawPath(
        path = winPath,
        color = if (isNightMode) nightCabinGlow.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.26f),
        style = Stroke(width = 0.8f)
    )
}

private fun DrawScope.drawDiagonalGlassReflection(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    isNightMode: Boolean
) {
    val span = right - left
    val h = bottom - top
    val reflAlpha = if (isNightMode) 0.10f else 0.28f

    var x = left - h * 0.6f
    val step = (h * 1.45f).coerceAtLeast(18f)
    while (x < right + h * 0.6f) {
        val streak = Path().apply {
            moveTo(x, bottom)
            lineTo(x + h * 0.52f, top)
            lineTo(x + h * 0.72f, top)
            lineTo(x + h * 0.20f, bottom)
            close()
        }
        drawPath(streak, color = Color.White.copy(alpha = reflAlpha))

        val thinStreak = Path().apply {
            moveTo(x + h * 0.30f, bottom)
            lineTo(x + h * 0.82f, top)
            lineTo(x + h * 0.90f, top)
            lineTo(x + h * 0.38f, bottom)
            close()
        }
        drawPath(thinStreak, color = Color.White.copy(alpha = reflAlpha * 0.55f))
        x += step
        if (span <= 0f) break
    }
}

private fun DrawScope.drawNightWindowGlows(
    livery: TrainLivery,
    isFrontCoach: Boolean,
    coachLeftX: Float,
    coachRightX: Float,
    cabTransitionX: Float,
    noseTipX: Float,
    roofY: Float,
    bottomY: Float,
    w: Float,
    nightCabinGlow: Color
) {
    val coachH = bottomY - roofY
    val isLuxuryWarm = livery == TrainLivery.MAHARAJAS_EXPRESS

    val glowRects: List<RoundRect> = when (livery) {
        TrainLivery.VANDE_BHARAT -> {
            val top = roofY + coachH * 0.26f
            val bot = roofY + coachH * 0.59f
            val start = if (isFrontCoach) coachLeftX + w * 0.068f else coachLeftX
            val end = if (isFrontCoach) cabTransitionX - w * 0.068f else coachRightX - w * 0.056f
            val bays = 6
            computeSpacedWindows(start + 2f, end - 2f, bays, gapRatio = 0.07f).map { (l, r) ->
                RoundRect(l, top + 1.5f, r, bot - 1.5f, CornerRadius(3f, 3f))
            }
        }

        TrainLivery.TEJAS_RAJDHANI -> {
            val top = roofY + coachH * 0.28f
            val bot = roofY + coachH * 0.58f
            val pairs = if (isFrontCoach) {
                computeSpacedWindows(coachLeftX + w * 0.072f, cabTransitionX - w * 0.068f, 5, 0.30f)
            } else {
                computeSpacedWindows(coachLeftX + w * 0.01f, coachRightX - w * 0.056f, 3, 0.30f)
            }
            pairs.map { (l, r) -> RoundRect(l, top, r, bot, CornerRadius(4.5f, 4.5f)) }
        }

        TrainLivery.SHATABDI -> {
            val top = roofY + coachH * 0.285f
            val bot = roofY + coachH * 0.575f
            val pairs = if (isFrontCoach) {
                computeSpacedWindows(coachLeftX + w * 0.072f, cabTransitionX - w * 0.068f, 5, 0.29f)
            } else {
                computeSpacedWindows(coachLeftX + w * 0.01f, coachRightX - w * 0.056f, 3, 0.29f)
            }
            pairs.map { (l, r) -> RoundRect(l, top, r, bot, CornerRadius(4.2f, 4.2f)) }
        }

        TrainLivery.MAHARAJAS_EXPRESS -> {
            val top = roofY + coachH * 0.265f
            val bot = roofY + coachH * 0.625f
            val pairs = if (isFrontCoach) {
                computeSpacedWindows(coachLeftX + w * 0.078f, cabTransitionX - w * 0.088f, 3, 0.26f)
            } else {
                computeSpacedWindows(coachLeftX + w * 0.01f, coachRightX - w * 0.058f, 2, 0.26f)
            }
            pairs.map { (l, r) -> RoundRect(l, top, r, bot, CornerRadius(4.0f, 4.0f)) }
        }
    }

    glowRects.forEach { rr ->
        if (rr.right < 0f) return@forEach
        val center = Offset((rr.left + rr.right) * 0.5f, (rr.top + rr.bottom) * 0.5f)
        val haloRadius = maxOf(rr.width, rr.height) * (if (isLuxuryWarm) 1.15f else 0.92f)

        // Soft outer light spill halo around the glowing cabin window
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    nightCabinGlow.copy(alpha = if (isLuxuryWarm) 0.42f else 0.28f),
                    Color.Transparent
                ),
                center = center,
                radius = haloRadius
            ),
            center = center,
            radius = haloRadius
        )

        // Illuminated interior window core
        val corePath = Path().apply { addRoundRect(rr) }
        val innerColor = if (isLuxuryWarm) Color(0xFFFFF2C2) else Color.White.copy(alpha = 0.92f)
        drawPath(
            path = corePath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    nightCabinGlow.copy(alpha = 0.95f),
                    innerColor.copy(alpha = 0.88f),
                    if (isLuxuryWarm) Color(0xFFEFA53A).copy(alpha = 0.90f) else nightCabinGlow.copy(alpha = 0.82f)
                ),
                startY = rr.top,
                endY = rr.bottom
            )
        )

        // Delicate diagonal reflection retained even when illuminated at night
        clipPath(corePath) {
            if (isLuxuryWarm) {
                // Subtle warm interior suite wall silhouette
                drawLine(
                    color = Color(0xFFB37422).copy(alpha = 0.35f),
                    start = Offset(rr.left + rr.width * 0.62f, rr.top),
                    end = Offset(rr.left + rr.width * 0.62f, rr.bottom),
                    strokeWidth = 1.4f
                )
            }
            drawDiagonalGlassReflection(rr.left, rr.top, rr.right, rr.bottom, isNightMode = true)
        }
    }

    // Softly illuminated cab cockpit window glow on front coach
    if (isFrontCoach) {
        val noseSpan = noseTipX - cabTransitionX
        val cabCenter = Offset(cabTransitionX + noseSpan * 0.16f, roofY + coachH * 0.40f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(nightCabinGlow.copy(alpha = 0.36f), Color.Transparent),
                center = cabCenter,
                radius = coachH * 0.24f
            ),
            center = cabCenter,
            radius = coachH * 0.24f
        )
    }
}

private fun DrawScope.drawFrontCouplerSpoiler(
    noseTipX: Float,
    cabTransitionX: Float,
    bottomY: Float,
    h: Float,
    livery: TrainLivery,
    isNightMode: Boolean
) {
    val skirtColor = when (livery) {
        TrainLivery.VANDE_BHARAT -> if (isNightMode) Color(0xFF0A204C) else Color(0xFF123B8A)
        TrainLivery.TEJAS_RAJDHANI -> if (isNightMode) Color(0xFF4F2407) else Color(0xFF9E460A)
        TrainLivery.SHATABDI -> if (isNightMode) Color(0xFF333B46) else Color(0xFF6B7480)
        TrainLivery.MAHARAJAS_EXPRESS -> if (isNightMode) Color(0xFF28060B) else Color(0xFF4A0A13)
    }
    val spoilerPath = Path().apply {
        moveTo(cabTransitionX + (noseTipX - cabTransitionX) * 0.72f, bottomY)
        lineTo(noseTipX - (noseTipX - cabTransitionX) * 0.03f, bottomY)
        lineTo(noseTipX - (noseTipX - cabTransitionX) * 0.08f, bottomY + h * 0.056f)
        lineTo(cabTransitionX + (noseTipX - cabTransitionX) * 0.62f, bottomY + h * 0.056f)
        close()
    }
    drawPath(spoilerPath, color = skirtColor)
    drawLine(
        color = Color.White.copy(alpha = 0.22f),
        start = Offset(cabTransitionX + (noseTipX - cabTransitionX) * 0.72f, bottomY + 0.8f),
        end = Offset(noseTipX - (noseTipX - cabTransitionX) * 0.03f, bottomY + 0.8f),
        strokeWidth = 0.9f
    )
}

private fun DrawScope.drawHeadlightAndBeam(
    headlightX: Float,
    headlightY: Float,
    canvasWidth: Float,
    railTopY: Float,
    h: Float,
    livery: TrainLivery,
    isNightMode: Boolean,
    nightCabinGlow: Color
) {
    val beamTint = if (livery == TrainLivery.MAHARAJAS_EXPRESS) {
        Color(0xFFFFE59E)
    } else {
        nightCabinGlow
    }

    if (isNightMode) {
        // Wide soft volumetric outer scatter cone ahead of the nose
        val outerCone = Path().apply {
            moveTo(headlightX, headlightY - h * 0.015f)
            lineTo(canvasWidth, headlightY - h * 0.22f)
            lineTo(canvasWidth, railTopY + h * 0.06f)
            lineTo(headlightX, headlightY + h * 0.025f)
            close()
        }
        drawPath(
            path = outerCone,
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to beamTint.copy(alpha = 0.42f),
                    0.22f to beamTint.copy(alpha = 0.20f),
                    0.65f to beamTint.copy(alpha = 0.08f),
                    1.00f to Color.Transparent
                ),
                startX = headlightX,
                endX = canvasWidth
            )
        )

        // Focused brighter inner LED beam core
        val innerCone = Path().apply {
            moveTo(headlightX, headlightY - h * 0.006f)
            lineTo(canvasWidth, headlightY - h * 0.08f)
            lineTo(canvasWidth, headlightY + h * 0.14f)
            lineTo(headlightX, headlightY + h * 0.014f)
            close()
        }
        drawPath(
            path = innerCone,
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = 0.65f),
                    0.18f to beamTint.copy(alpha = 0.34f),
                    0.75f to beamTint.copy(alpha = 0.06f),
                    1.00f to Color.Transparent
                ),
                startX = headlightX,
                endX = canvasWidth
            )
        )

        // Glowing headlamp radial lens flare
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White,
                    beamTint.copy(alpha = 0.72f),
                    Color.Transparent
                ),
                center = Offset(headlightX, headlightY),
                radius = h * 0.072f
            ),
            center = Offset(headlightX, headlightY),
            radius = h * 0.072f
        )
    }

    // Recessed headlamp bezel housing
    drawOval(
        color = Color(0xFF14181F),
        topLeft = Offset(headlightX - h * 0.018f, headlightY - h * 0.026f),
        size = Size(h * 0.036f, h * 0.052f)
    )
    // Bright LED projector lens emitter
    drawOval(
        color = if (isNightMode) Color.White else Color(0xFFEAF2FA),
        topLeft = Offset(headlightX - h * 0.010f, headlightY - h * 0.015f),
        size = Size(h * 0.022f, h * 0.030f)
    )
}

private fun computeSpacedWindows(
    startX: Float,
    endX: Float,
    count: Int,
    gapRatio: Float
): List<Pair<Float, Float>> {
    if (count <= 0 || endX <= startX) return emptyList()
    val totalSpan = endX - startX
    val unitWidth = totalSpan / (count + (count - 1) * gapRatio)
    val gap = unitWidth * gapRatio
    return List(count) { i ->
        val left = startX + i * (unitWidth + gap)
        left to (left + unitWidth)
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 640)
@Composable
private fun RealisticTrainCanvasDayPreview() {
    Column {
        TrainLivery.entries.forEach { livery ->
            RealisticTrainCanvas(
                livery = livery,
                isNightMode = false,
                speedKmh = 110f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 640)
@Composable
private fun RealisticTrainCanvasNightPreview() {
    Column {
        TrainLivery.entries.forEach { livery ->
            RealisticTrainCanvas(
                livery = livery,
                isNightMode = true,
                speedKmh = 130f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
            )
        }
    }
}
