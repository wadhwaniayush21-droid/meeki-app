package com.example.ui.oled

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.core.OledExpression
import com.example.ui.theme.OledBezel
import com.example.ui.theme.OledBezelRim
import com.example.ui.theme.OledBlack
import com.example.ui.theme.OledWhite
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 1:1 128x64 monochrome OLED pet display renderer inside a subtle rounded hardware bezel.
 * Supports gentle idle blinking across gallery cards plus full expressive animation when
 * active/tapped (`fullAnimate = true` or `animationBurstKey` changes).
 */
@Composable
fun OledFaceDisplay(
    expression: OledExpression,
    modifier: Modifier = Modifier,
    fullAnimate: Boolean = false,
    animationBurstKey: Int = 0,
    showBezel: Boolean = true,
    accentRim: Color? = null,
    blinkPhaseOffset: Float = 0f
) {
    val infinite = rememberInfiniteTransition(label = "oled_idle")
    val idleCycle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "idle_cycle"
    )
    val motionPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "motion_phase"
    )

    // Brief full-animation burst whenever a face card is tapped
    var burstActive by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animationBurstKey) {
        if (animationBurstKey > 0) {
            burstActive = 1f
            delay(1800L)
            burstActive = 0f
        }
    }

    val shifted = (idleCycle + blinkPhaseOffset) % 1f
    val blinkFactor = when {
        shifted in 0.90f..0.93f -> (shifted - 0.90f) / 0.03f
        shifted in 0.93f..0.96f -> 1f - ((shifted - 0.93f) / 0.03f)
        else -> 0f
    }
    val animateIntensity = if (fullAnimate || burstActive > 0f) 1f else 0f

    val containerModifier = if (showBezel) {
        modifier
            .aspectRatio(2f)
            .clip(RoundedCornerShape(18.dp))
            .background(OledBezel)
            .border(
                width = 1.5.dp,
                color = accentRim ?: OledBezelRim.copy(alpha = 0.65f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(OledBlack)
            .semantics { contentDescription = "OLED face preview: ${expression.label}" }
    } else {
        modifier
            .aspectRatio(2f)
            .clip(RoundedCornerShape(14.dp))
            .background(OledBlack)
            .semantics { contentDescription = "OLED face preview: ${expression.label}" }
    }

    Box(modifier = containerModifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width / 128f
            val sy = size.height / 64f
            scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
                val bobY = if (animateIntensity > 0f) (motionPhase - 0.5f) * 2.2f else 0f
                translate(left = 0f, top = bobY) {
                    drawExpression(
                        expression = expression,
                        blink = blinkFactor,
                        phase = if (animateIntensity > 0f) motionPhase else 0.5f,
                        animated = animateIntensity > 0f
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawExpression(
    expression: OledExpression,
    blink: Float,
    phase: Float,
    animated: Boolean
) {
    // Pure black OLED canvas
    drawRect(color = OledBlack, size = Size(128f, 64f))

    val lx = 43f
    val rx = 85f
    val ey = 26f

    when (expression) {
        OledExpression.HAPPY -> {
            drawOpenEye(lx, ey, w = 20f, h = 23f, pupilOffsetX = 0f, pupilOffsetY = 0f, blink = blink)
            drawOpenEye(rx, ey, w = 20f, h = 23f, pupilOffsetX = 0f, pupilOffsetY = 0f, blink = blink)
            drawCheeks(28f, 100f, 39f)
            drawNoseAndWMouth()
            drawWhiskers()
        }

        OledExpression.PET -> {
            drawHappyArcEye(lx, ey + 2f, r = 10f)
            drawHappyArcEye(rx, ey + 2f, r = 10f)
            drawCheeks(26f, 102f, 39f)
            drawNoseAndWMouth()
            drawWhiskers()
            val twinkle = if (animated) 0.7f + 0.55f * phase else 1f
            drawSparkle(16f, 16f, 4.8f * twinkle)
            drawSparkle(112f, 16f, 4.8f * twinkle)
            drawSparkle(22f, 48f, 3.0f * (1.25f - twinkle * 0.4f))
            drawSparkle(106f, 48f, 3.0f * (1.25f - twinkle * 0.4f))
        }

        OledExpression.LOVE -> {
            val pulse = if (animated) 0.90f + 0.16f * phase else 1f
            drawHeart(lx, ey + 1f, 19f * pulse, OledWhite)
            drawHeart(rx, ey + 1f, 19f * pulse, OledWhite)
            drawCheeks(27f, 101f, 40f)
            drawNoseAndWMouth()
            val floatUp = if (animated) -3.5f * phase else 0f
            drawHeart(16f, 19f + floatUp, 7f, OledWhite)
            drawHeart(112f, 22f - floatUp * 0.7f, 6.5f, OledWhite)
        }

        OledExpression.WINK -> {
            drawHappyArcEye(lx, ey + 2f, r = 10f)
            drawOpenEye(rx, ey, w = 20f, h = 23f, pupilOffsetX = -1f, pupilOffsetY = 0f, blink = blink * 0.4f)
            drawOval(color = OledWhite, topLeft = Offset(23f, 36f), size = Size(9f, 5f))
            drawNoseAndWMouth()
            drawWhiskers()
        }

        OledExpression.PLAY -> {
            drawOpenEye(lx, ey, w = 20f, h = 23f, pupilOffsetX = 1f, pupilOffsetY = 0f, blink = blink * 0.4f)
            drawHappyArcEye(rx, ey + 2f, r = 10f)
            drawCheeks(27f, 101f, 39f)
            drawNose()
            drawWMouth(withTongue = true)
            drawWhiskers()
        }

        OledExpression.CURIOUS -> {
            drawOpenEye(lx - 1f, ey, w = 21f, h = 24f, pupilOffsetX = 1.5f, pupilOffsetY = -1.5f, blink = blink)
            drawOpenEye(rx, ey - 3f, w = 15f, h = 16f, pupilOffsetX = 1f, pupilOffsetY = -1f, blink = blink)
            drawNose()
            drawCircle(color = OledWhite, radius = 3.6f, center = Offset(64f, 46f), style = Stroke(width = 2.4f))
            drawWhiskers()
            drawQuestionMark(109f, 16f + if (animated) (phase - 0.5f) * 3f else 0f)
        }

        OledExpression.SURPRISE -> {
            val scalePulse = if (animated) 1f + 0.06f * phase else 1f
            drawOpenEye(lx, ey - 1f, w = 22f * scalePulse, h = 22f * scalePulse, pupilRadius = 2.8f, blink = 0f)
            drawOpenEye(rx, ey - 1f, w = 22f * scalePulse, h = 22f * scalePulse, pupilRadius = 2.8f, blink = 0f)
            drawNose()
            drawOval(
                color = OledWhite,
                topLeft = Offset(58.5f, 41f),
                size = Size(11f, 14f),
                style = Stroke(width = 2.6f)
            )
            drawExclamation(111f, 19f + if (animated) -2f * phase else 0f)
        }

        OledExpression.SHY -> {
            val glance = if (animated) 2.5f + 1.2f * phase else 2.8f
            drawOpenEye(lx, ey + 2f, w = 17f, h = 18f, pupilOffsetX = glance, pupilOffsetY = 1.5f, blink = blink)
            drawOpenEye(rx, ey + 2f, w = 17f, h = 18f, pupilOffsetX = glance, pupilOffsetY = 1.5f, blink = blink)
            drawHatchedBlush(23f, 39f)
            drawHatchedBlush(93f, 39f)
            drawNoseAndWMouth()
        }

        OledExpression.GIGGLE -> {
            drawChevronEye(lx, ey + 1f, pointingRight = true)
            drawChevronEye(rx, ey + 1f, pointingRight = false)
            drawCheeks(26f, 102f, 39f)
            val mouthPath = Path().apply {
                moveTo(51f, 41f)
                lineTo(77f, 41f)
                quadraticTo(64f, 56f + if (animated) 2f * phase else 0f, 51f, 41f)
                close()
            }
            drawPath(mouthPath, color = OledWhite)
            drawWhiskers()
        }

        OledExpression.STARRY -> {
            drawStarEye(lx, ey, blink = blink, phase = phase, animated = animated)
            drawStarEye(rx, ey, blink = blink, phase = phase, animated = animated)
            drawCheeks(26f, 102f, 39f)
            drawNoseAndWMouth()
            val s = if (animated) 0.8f + 0.4f * phase else 1f
            drawSparkle(16f, 15f, 4.5f * s)
            drawSparkle(112f, 15f, 4.5f * s)
        }

        OledExpression.SMUG -> {
            drawHalfLidEye(lx, ey + 1f, glanceX = 3f)
            drawHalfLidEye(rx, ey + 1f, glanceX = 3f)
            drawNose()
            val smirk = Path().apply {
                moveTo(56f, 46f)
                quadraticTo(67f, 48f, 75f, 40f + if (animated) -1.5f * phase else 0f)
            }
            drawPath(smirk, color = OledWhite, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
            drawWhiskers()
        }

        OledExpression.DIZZY -> {
            val spin = if (animated) phase * 180f else 0f
            drawSpiralEye(lx, ey, spinDeg = spin)
            drawSpiralEye(rx, ey, spinDeg = -spin)
            val zigzag = Path().apply {
                moveTo(50f, 46f)
                lineTo(55f, 42f)
                lineTo(60f, 47f)
                lineTo(64f, 42f)
                lineTo(69f, 47f)
                lineTo(74f, 42f)
                lineTo(78f, 46f)
            }
            drawPath(zigzag, color = OledWhite, style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val ang = if (animated) phase * 2f * PI.toFloat() else 0f
            drawSparkle(18f + cos(ang) * 2.5f, 18f + sin(ang) * 2.5f, 3.6f)
            drawSparkle(110f - cos(ang) * 2.5f, 18f - sin(ang) * 2.5f, 3.6f)
        }

        OledExpression.YAWN -> {
            drawDroopingArcEye(lx, ey + 3f)
            drawDroopingArcEye(rx, ey + 3f)
            // Tiny tear drop on left eye
            drawCircle(color = OledWhite, radius = 2.1f, center = Offset(31f, 32f + if (animated) 2f * phase else 0f))
            // Tall stretching oval mouth with tongue
            val stretch = if (animated) 2.5f * phase else 0f
            drawOval(
                color = OledWhite,
                topLeft = Offset(55f, 38f - stretch * 0.4f),
                size = Size(18f, 19f + stretch)
            )
            drawOval(
                color = OledBlack,
                topLeft = Offset(58f, 41f - stretch * 0.3f),
                size = Size(12f, 13f + stretch * 0.7f)
            )
            drawOval(
                color = OledWhite,
                topLeft = Offset(60f, 49f + stretch * 0.2f),
                size = Size(8f, 4.5f)
            )
        }

        OledExpression.GRUMPY -> {
            drawAngryEye(lx, ey + 2f, isLeft = true)
            drawAngryEye(rx, ey + 2f, isLeft = false)
            val frown = Path().apply {
                moveTo(52f, 49f)
                quadraticTo(64f, 39f, 76f, 49f)
            }
            drawPath(frown, color = OledWhite, style = Stroke(width = 2.8f, cap = StrokeCap.Round))
            // Anime cross-vein anger mark upper right
            val veinPulse = if (animated) 0.85f + 0.3f * phase else 1f
            drawCrossVein(108f, 14f, 5.5f * veinPulse)
        }

        OledExpression.COOL -> {
            drawSunglasses(phase = phase, animated = animated)
            val smirk = Path().apply {
                moveTo(56f, 47f)
                quadraticTo(67f, 49f, 74f, 42f)
            }
            drawPath(smirk, color = OledWhite, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
            drawWhiskers()
        }

        OledExpression.EXCITED -> {
            drawOpenEye(lx, ey - 1f, w = 22f, h = 24f, pupilRadius = 5.2f, blink = blink * 0.3f)
            drawOpenEye(rx, ey - 1f, w = 22f, h = 24f, pupilRadius = 5.2f, blink = blink * 0.3f)
            drawCircle(color = OledBlack, radius = 1.8f, center = Offset(lx + 4f, ey + 4f))
            drawCircle(color = OledBlack, radius = 1.8f, center = Offset(rx + 4f, ey + 4f))
            drawCheeks(24f, 104f, 36f)
            // Wide open happy D-mouth with tongue
            val dPath = Path().apply {
                moveTo(50f, 40f)
                lineTo(78f, 40f)
                quadraticTo(64f, 58f, 50f, 40f)
                close()
            }
            drawPath(dPath, color = OledWhite)
            drawOval(color = OledBlack, topLeft = Offset(55f, 42.5f), size = Size(18f, 8.5f))
            drawOval(color = OledWhite, topLeft = Offset(59f, 46.5f), size = Size(10f, 4.5f))
            val sp = if (animated) 0.75f + 0.45f * phase else 1f
            drawSparkle(14f, 14f, 4.2f * sp)
            drawSparkle(114f, 14f, 4.2f * sp)
            drawSparkle(14f, 48f, 3.6f * sp)
            drawSparkle(114f, 48f, 3.6f * sp)
        }

        OledExpression.THINK -> {
            drawOpenEye(lx - 2f, ey, w = 19f, h = 21f, pupilOffsetX = 3.5f, pupilOffsetY = -4f, blink = blink * 0.5f)
            // Right squinted pill eye
            drawRoundRect(
                color = OledWhite,
                topLeft = Offset(rx - 9f, ey - 2f),
                size = Size(18f, 7f),
                cornerRadius = CornerRadius(3.5f, 3.5f)
            )
            // Slanted flat line mouth
            drawLine(
                color = OledWhite,
                start = Offset(54f, 47f),
                end = Offset(74f, 43f),
                strokeWidth = 2.6f,
                cap = StrokeCap.Round
            )
            val rise = if (animated) -2f * phase else 0f
            drawCircle(color = OledWhite, radius = 2.2f, center = Offset(98f, 24f + rise * 0.5f))
            drawCircle(color = OledWhite, radius = 3.2f, center = Offset(104f, 17f + rise * 0.8f))
            drawCircle(color = OledWhite, radius = 4.8f, center = Offset(112f, 10f + rise))
        }

        OledExpression.SLEEPY -> {
            drawDroopingArcEye(lx, ey + 3f)
            drawDroopingArcEye(rx, ey + 3f)
            drawLine(
                color = OledWhite,
                start = Offset(59f, 45f),
                end = Offset(69f, 45f),
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
            drawWhiskers()
            val floatZ = if (animated) -2.8f * phase else 0f
            drawLetterZ(98f, 20f + floatZ * 0.6f, size = 5.5f)
            drawLetterZ(108f, 10f + floatZ, size = 8.0f)
        }
    }
}

private fun DrawScope.drawOpenEye(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    pupilRadius: Float = 4.8f,
    pupilOffsetX: Float = 0f,
    pupilOffsetY: Float = 0f,
    blink: Float = 0f
) {
    val currentH = (h * (1f - blink * 0.88f)).coerceAtLeast(3.2f)
    drawRoundRect(
        color = OledWhite,
        topLeft = Offset(cx - w / 2f, cy - currentH / 2f),
        size = Size(w, currentH),
        cornerRadius = CornerRadius(w * 0.45f, currentH * 0.48f)
    )
    if (blink < 0.55f) {
        val px = cx + pupilOffsetX
        val py = cy + pupilOffsetY
        drawCircle(color = OledBlack, radius = pupilRadius, center = Offset(px, py))
        // Crisp top-left glint
        drawCircle(color = OledWhite, radius = 2.1f, center = Offset(px - pupilRadius * 0.45f, py - pupilRadius * 0.45f))
    }
}

private fun DrawScope.drawHappyArcEye(cx: Float, cy: Float, r: Float) {
    val path = Path().apply {
        moveTo(cx - r, cy + 2f)
        quadraticTo(cx, cy - r * 1.15f, cx + r, cy + 2f)
    }
    drawPath(path, color = OledWhite, style = Stroke(width = 4.2f, cap = StrokeCap.Round))
}

private fun DrawScope.drawDroopingArcEye(cx: Float, cy: Float) {
    val path = Path().apply {
        moveTo(cx - 10f, cy - 2f)
        quadraticTo(cx, cy + 8f, cx + 10f, cy - 2f)
    }
    drawPath(path, color = OledWhite, style = Stroke(width = 3.6f, cap = StrokeCap.Round))
}

private fun DrawScope.drawChevronEye(cx: Float, cy: Float, pointingRight: Boolean) {
    val dir = if (pointingRight) 1f else -1f
    val path = Path().apply {
        moveTo(cx - 7f * dir, cy - 7f)
        lineTo(cx + 6f * dir, cy)
        lineTo(cx - 7f * dir, cy + 7f)
    }
    drawPath(path, color = OledWhite, style = Stroke(width = 4.0f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawStarEye(cx: Float, cy: Float, blink: Float, phase: Float, animated: Boolean) {
    val h = (23f * (1f - blink * 0.85f)).coerceAtLeast(3.5f)
    drawRoundRect(
        color = OledWhite,
        topLeft = Offset(cx - 10f, cy - h / 2f),
        size = Size(20f, h),
        cornerRadius = CornerRadius(9f, 9f)
    )
    if (blink < 0.55f) {
        val sr = 6.2f * (if (animated) 0.88f + 0.24f * phase else 1f)
        drawFourPointStar(cx, cy, sr, OledBlack)
    }
}

private fun DrawScope.drawHalfLidEye(cx: Float, cy: Float, glanceX: Float) {
    drawRoundRect(
        color = OledWhite,
        topLeft = Offset(cx - 10f, cy - 4f),
        size = Size(20f, 12f),
        cornerRadius = CornerRadius(5.5f, 5.5f)
    )
    drawCircle(color = OledBlack, radius = 3.6f, center = Offset(cx + glanceX, cy + 1f))
    // Flat heavy upper lid line
    drawLine(
        color = OledWhite,
        start = Offset(cx - 11.5f, cy - 4f),
        end = Offset(cx + 11.5f, cy - 4f),
        strokeWidth = 3.0f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawSpiralEye(cx: Float, cy: Float, spinDeg: Float) {
    drawCircle(color = OledWhite, radius = 10f, center = Offset(cx, cy), style = Stroke(width = 2.6f))
    drawCircle(color = OledWhite, radius = 5.4f, center = Offset(cx, cy), style = Stroke(width = 2.4f))
    val rad = spinDeg * (PI / 180.0)
    val dx = cos(rad).toFloat() * 11f
    val dy = sin(rad).toFloat() * 11f
    drawLine(color = OledBlack, start = Offset(cx - dx, cy - dy), end = Offset(cx + dx, cy + dy), strokeWidth = 2.2f)
}

private fun DrawScope.drawAngryEye(cx: Float, cy: Float, isLeft: Boolean) {
    val tilt = if (isLeft) 1f else -1f
    val path = Path().apply {
        moveTo(cx - 10f, cy - 6f * tilt)
        lineTo(cx + 10f, cy + 6f * tilt)
        lineTo(cx + 9f, cy + 8f)
        lineTo(cx - 9f, cy + 8f)
        close()
    }
    drawPath(path, color = OledWhite)
    drawCircle(color = OledBlack, radius = 2.6f, center = Offset(cx, cy + 3f))
}

private fun DrawScope.drawSunglasses(phase: Float, animated: Boolean) {
    // Left and right temples (arms)
    drawLine(color = OledWhite, start = Offset(10f, 22f), end = Offset(24f, 22f), strokeWidth = 3.2f, cap = StrokeCap.Round)
    drawLine(color = OledWhite, start = Offset(104f, 22f), end = Offset(118f, 22f), strokeWidth = 3.2f, cap = StrokeCap.Round)
    // Nose bridge
    drawLine(color = OledWhite, start = Offset(55f, 23f), end = Offset(73f, 23f), strokeWidth = 3.4f)
    // Bold frames
    drawRoundRect(
        color = OledWhite,
        topLeft = Offset(24f, 16f),
        size = Size(32f, 19f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = OledWhite,
        topLeft = Offset(72f, 16f),
        size = Size(32f, 19f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    // Dark lenses
    drawRoundRect(
        color = OledBlack,
        topLeft = Offset(27.5f, 19f),
        size = Size(25f, 13f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = OledBlack,
        topLeft = Offset(75.5f, 19f),
        size = Size(25f, 13f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    // Diagonal white shine stripes
    val shift = if (animated) (phase - 0.5f) * 6f else 0f
    drawLine(color = OledWhite, start = Offset(33f + shift, 30f), end = Offset(41f + shift, 21f), strokeWidth = 2.6f, cap = StrokeCap.Round)
    drawLine(color = OledWhite, start = Offset(41f + shift, 30f), end = Offset(45f + shift, 25f), strokeWidth = 1.6f, cap = StrokeCap.Round)
    drawLine(color = OledWhite, start = Offset(81f + shift, 30f), end = Offset(89f + shift, 21f), strokeWidth = 2.6f, cap = StrokeCap.Round)
    drawLine(color = OledWhite, start = Offset(89f + shift, 30f), end = Offset(93f + shift, 25f), strokeWidth = 1.6f, cap = StrokeCap.Round)
}

private fun DrawScope.drawCheeks(lx: Float, rx: Float, y: Float) {
    drawOval(color = OledWhite, topLeft = Offset(lx - 5f, y - 2.4f), size = Size(10f, 4.8f))
    drawOval(color = OledWhite, topLeft = Offset(rx - 5f, y - 2.4f), size = Size(10f, 4.8f))
}

private fun DrawScope.drawHatchedBlush(x: Float, y: Float) {
    for (i in 0..2) {
        val sx = x + i * 4.5f
        drawLine(
            color = OledWhite,
            start = Offset(sx, y + 4.5f),
            end = Offset(sx + 3f, y - 1f),
            strokeWidth = 1.8f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawNose() {
    drawOval(color = OledWhite, topLeft = Offset(61f, 36.5f), size = Size(6f, 3.8f))
}

private fun DrawScope.drawWMouth(withTongue: Boolean = false) {
    val path = Path().apply {
        moveTo(54f, 43f)
        quadraticTo(59f, 48.5f, 64f, 42.5f)
        quadraticTo(69f, 48.5f, 74f, 43f)
    }
    drawPath(path, color = OledWhite, style = Stroke(width = 2.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (withTongue) {
        drawOval(color = OledWhite, topLeft = Offset(61f, 45f), size = Size(6f, 5.2f))
    }
}

private fun DrawScope.drawNoseAndWMouth() {
    drawNose()
    drawWMouth(withTongue = false)
}

private fun DrawScope.drawWhiskers() {
    val stroke = 2.0f
    // Left 2 symmetric whiskers
    drawLine(color = OledWhite, start = Offset(18f, 39f), end = Offset(8f, 36.5f), strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(color = OledWhite, start = Offset(18f, 44.5f), end = Offset(8f, 47f), strokeWidth = stroke, cap = StrokeCap.Round)
    // Right 2 symmetric whiskers
    drawLine(color = OledWhite, start = Offset(110f, 39f), end = Offset(120f, 36.5f), strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(color = OledWhite, start = Offset(110f, 44.5f), end = Offset(120f, 47f), strokeWidth = stroke, cap = StrokeCap.Round)
}

private fun DrawScope.drawSparkle(cx: Float, cy: Float, r: Float) {
    drawLine(color = OledWhite, start = Offset(cx - r, cy), end = Offset(cx + r, cy), strokeWidth = 1.9f, cap = StrokeCap.Round)
    drawLine(color = OledWhite, start = Offset(cx, cy - r), end = Offset(cx, cy + r), strokeWidth = 1.9f, cap = StrokeCap.Round)
}

private fun DrawScope.drawFourPointStar(cx: Float, cy: Float, r: Float, color: Color) {
    val inner = r * 0.28f
    val path = Path().apply {
        moveTo(cx, cy - r)
        lineTo(cx + inner, cy - inner)
        lineTo(cx + r, cy)
        lineTo(cx + inner, cy + inner)
        lineTo(cx, cy + r)
        lineTo(cx - inner, cy + inner)
        lineTo(cx - r, cy)
        lineTo(cx - inner, cy - inner)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawHeart(cx: Float, cy: Float, size: Float, color: Color) {
    val w = size
    val h = size * 0.88f
    val path = Path().apply {
        moveTo(cx, cy + h * 0.55f)
        cubicTo(
            cx - w * 0.65f, cy + h * 0.1f,
            cx - w * 0.55f, cy - h * 0.6f,
            cx, cy - h * 0.16f
        )
        cubicTo(
            cx + w * 0.55f, cy - h * 0.6f,
            cx + w * 0.65f, cy + h * 0.1f,
            cx, cy + h * 0.55f
        )
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawQuestionMark(cx: Float, cy: Float) {
    val p = Path().apply {
        moveTo(cx - 3.5f, cy - 3.5f)
        quadraticTo(cx, cy - 9f, cx + 4f, cy - 4f)
        quadraticTo(cx + 4.5f, cy - 0.5f, cx, cy + 1.5f)
        lineTo(cx, cy + 4f)
    }
    drawPath(p, color = OledWhite, style = Stroke(width = 2.2f, cap = StrokeCap.Round))
    drawCircle(color = OledWhite, radius = 1.4f, center = Offset(cx, cy + 7.5f))
}

private fun DrawScope.drawExclamation(cx: Float, cy: Float) {
    drawLine(color = OledWhite, start = Offset(cx, cy - 9f), end = Offset(cx, cy + 2f), strokeWidth = 2.8f, cap = StrokeCap.Round)
    drawCircle(color = OledWhite, radius = 1.7f, center = Offset(cx, cy + 6.5f))
}

private fun DrawScope.drawCrossVein(cx: Float, cy: Float, r: Float) {
    val stroke = 2.0f
    drawPath(Path().apply { moveTo(cx - r, cy - 1.5f); quadraticTo(cx - 1.5f, cy - 1.5f, cx - 1.5f, cy - r) }, OledWhite, style = Stroke(stroke, cap = StrokeCap.Round))
    drawPath(Path().apply { moveTo(cx + r, cy - 1.5f); quadraticTo(cx + 1.5f, cy - 1.5f, cx + 1.5f, cy - r) }, OledWhite, style = Stroke(stroke, cap = StrokeCap.Round))
    drawPath(Path().apply { moveTo(cx - r, cy + 1.5f); quadraticTo(cx - 1.5f, cy + 1.5f, cx - 1.5f, cy + r) }, OledWhite, style = Stroke(stroke, cap = StrokeCap.Round))
    drawPath(Path().apply { moveTo(cx + r, cy + 1.5f); quadraticTo(cx + 1.5f, cy + 1.5f, cx + 1.5f, cy + r) }, OledWhite, style = Stroke(stroke, cap = StrokeCap.Round))
}

private fun DrawScope.drawLetterZ(x: Float, y: Float, size: Float) {
    val path = Path().apply {
        moveTo(x, y)
        lineTo(x + size, y)
        lineTo(x, y + size)
        lineTo(x + size, y + size)
    }
    drawPath(path, color = OledWhite, style = Stroke(width = 1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
