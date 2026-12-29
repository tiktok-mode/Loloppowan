package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import com.example.data.GameHudState
import com.example.data.LaserColorOption
import com.example.data.TargetBox
import com.example.ui.theme.CoralGlow
import com.example.ui.theme.CoralPulse
import com.example.ui.theme.SolarAmber
import kotlin.math.min
import kotlin.math.sin

@Composable
fun ArOverlayCanvas(
    hudState: GameHudState,
    laserColorOption: LaserColorOption,
    modifier: Modifier = Modifier,
) {
    val popupPaint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            setShadowLayer(12f, 0f, 0f, android.graphics.Color.BLACK)
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val beamColor = laserColorOption.beamColor
        val beamGlow = laserColorOption.glowColor
        val recoilOffset = hudState.recoilAmount * 14f

        // 1. Subtle tactical corner frame brackets for AR viewport
        drawViewportFrame(w, h, beamColor.copy(alpha = 0.35f))

        // 2. Hit confirmation vignette pulse
        if (hudState.hitFlashAlpha > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, CoralPulse.copy(alpha = hudState.hitFlashAlpha)),
                    center = Offset(w * 0.5f, h * 0.46f),
                    radius = min(w, h) * 0.72f,
                ),
                size = size,
            )
        }

        // 3. Draw active targets (real detected people OR training holographic rings)
        for (target in hudState.targets) {
            if (target.isTrainingRing) {
                drawTrainingDrone(target, beamColor, beamGlow)
            } else {
                drawPersonHoloLock(target, beamColor)
            }
        }

        // 4. Center tactical crosshair reticle
        val reticleCenter = Offset(w * 0.5f, h * 0.46f - recoilOffset * 0.5f)
        drawReticle(
            center = reticleCenter,
            isLocked = hudState.isTargetLocked,
            primaryColor = beamColor,
            recoil = hudState.recoilAmount,
        )

        // 5. Dual-core glowing laser beams from bottom emitter
        val emitterOrigin = Offset(w * 0.5f, h * 0.90f + recoilOffset)
        for (beam in hudState.beams) {
            val targetPt = Offset(beam.targetX, beam.targetY)
            val color = if (beam.isHit) CoralPulse else beamColor
            // Outer energy aura
            drawLine(
                color = color.copy(alpha = 0.32f * beam.life),
                start = emitterOrigin,
                end = targetPt,
                strokeWidth = 34f * beam.life,
                cap = StrokeCap.Round,
            )
            // Mid beam
            drawLine(
                color = color.copy(alpha = 0.85f * beam.life),
                start = emitterOrigin,
                end = targetPt,
                strokeWidth = 14f * beam.life,
                cap = StrokeCap.Round,
            )
            // White hot core
            drawLine(
                color = Color.White.copy(alpha = 0.96f * beam.life),
                start = emitterOrigin,
                end = targetPt,
                strokeWidth = 5f * beam.life,
                cap = StrokeCap.Round,
            )
            // Muzzle flare
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = beam.life), color.copy(alpha = 0.5f * beam.life), Color.Transparent),
                    center = emitterOrigin,
                    radius = 72f * beam.life,
                ),
                radius = 72f * beam.life,
                center = emitterOrigin,
            )
            // Impact flare
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = beam.life), color.copy(alpha = 0.65f * beam.life), Color.Transparent),
                    center = targetPt,
                    radius = (if (beam.isHit) 92f else 48f) * beam.life,
                ),
                radius = (if (beam.isHit) 92f else 48f) * beam.life,
                center = targetPt,
            )
        }

        // 6. Shockwave rings
        for (ring in hudState.rings) {
            val ringColor = if (ring.isHit) CoralPulse else beamGlow
            drawCircle(
                color = ringColor.copy(alpha = ring.life * 0.85f),
                radius = ring.radius,
                center = Offset(ring.x, ring.y),
                style = Stroke(width = (if (ring.isHit) 6f else 3f) * ring.life),
            )
        }

        // 7. Sparks
        for (spark in hudState.sparks) {
            drawCircle(
                color = spark.color.copy(alpha = spark.life),
                radius = spark.size * spark.life,
                center = Offset(spark.x, spark.y),
            )
        }

        // 8. Floating score popups
        for (popup in hudState.popups) {
            popupPaint.textSize = if (popup.isCombo) 62f else 50f
            popupPaint.color = android.graphics.Color.argb(
                (popup.life * 255).toInt().coerceIn(0, 255),
                if (popup.isCombo) 255 else 122,
                if (popup.isCombo) 196 else 247,
                if (popup.isCombo) 0 else 255,
            )
            drawContext.canvas.nativeCanvas.drawText(
                popup.label,
                popup.x,
                popup.y,
                popupPaint,
            )
        }
    }
}

private fun DrawScope.drawViewportFrame(w: Float, h: Float, color: Color) {
    val margin = 32f
    val len = 54f
    val stroke = 4f
    // Top-left
    drawLine(color, Offset(margin, margin), Offset(margin + len, margin), stroke, StrokeCap.Round)
    drawLine(color, Offset(margin, margin), Offset(margin, margin + len), stroke, StrokeCap.Round)
    // Top-right
    drawLine(color, Offset(w - margin, margin), Offset(w - margin - len, margin), stroke, StrokeCap.Round)
    drawLine(color, Offset(w - margin, margin), Offset(w - margin, margin + len), stroke, StrokeCap.Round)
    // Bottom-left
    drawLine(color, Offset(margin, h - margin), Offset(margin + len, h - margin), stroke, StrokeCap.Round)
    drawLine(color, Offset(margin, h - margin), Offset(margin, h - margin - len), stroke, StrokeCap.Round)
    // Bottom-right
    drawLine(color, Offset(w - margin, h - margin), Offset(w - margin - len, h - margin), stroke, StrokeCap.Round)
    drawLine(color, Offset(w - margin, h - margin), Offset(w - margin, h - margin - len), stroke, StrokeCap.Round)
}

private fun DrawScope.drawPersonHoloLock(target: TargetBox, idleColor: Color) {
    val pulse = 0.5f + 0.5f * sin(target.pulsePhase)
    val mainColor = if (target.isLocked) CoralPulse else idleColor
    val halfW = target.width * 0.5f
    val halfH = target.height * 0.5f
    val left = target.centerX - halfW
    val top = target.centerY - halfH
    val right = target.centerX + halfW
    val bottom = target.centerY + halfH

    // Soft holographic torso shield tint
    drawRoundRect(
        color = mainColor.copy(alpha = 0.08f + target.hitFlash * 0.38f + (if (target.isLocked) 0.07f * pulse else 0f)),
        topLeft = Offset(left, top),
        size = Size(target.width, target.height),
        cornerRadius = CornerRadius(24f, 24f),
    )

    // Sharp corner lock brackets
    val corner = min(target.width, target.height) * 0.22f
    val strokeW = if (target.isLocked) 8f else 5.5f
    val bracketColor = if (target.hitFlash > 0.1f) Color.White else mainColor

    // Top-left
    drawPath(
        Path().apply {
            moveTo(left, top + corner)
            lineTo(left, top)
            lineTo(left + corner, top)
        },
        color = bracketColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )
    // Top-right
    drawPath(
        Path().apply {
            moveTo(right - corner, top)
            lineTo(right, top)
            lineTo(right, top + corner)
        },
        color = bracketColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )
    // Bottom-left
    drawPath(
        Path().apply {
            moveTo(left, bottom - corner)
            lineTo(left, bottom)
            lineTo(left + corner, bottom)
        },
        color = bracketColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )
    // Bottom-right
    drawPath(
        Path().apply {
            moveTo(right - corner, bottom)
            lineTo(right, bottom)
            lineTo(right, bottom - corner)
        },
        color = bracketColor,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )

    // Glowing center bullseye pip on torso
    val coreRadius = (min(target.width, target.height) * 0.12f) * (1f + 0.12f * pulse)
    drawCircle(
        color = mainColor.copy(alpha = if (target.isLocked) 0.9f else 0.55f),
        radius = coreRadius,
        center = Offset(target.centerX, target.centerY),
        style = Stroke(width = 3.5f),
    )
    drawCircle(
        color = if (target.isLocked) CoralGlow else mainColor,
        radius = if (target.isLocked) 9f else 6f,
        center = Offset(target.centerX, target.centerY),
    )
}

private fun DrawScope.drawTrainingDrone(target: TargetBox, idleColor: Color, glowColor: Color) {
    val pulse = 0.5f + 0.5f * sin(target.pulsePhase)
    val mainColor = if (target.isLocked) CoralPulse else idleColor
    val r = target.width * 0.5f
    val center = Offset(target.centerX, target.centerY)

    // Outer ambient aura
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(mainColor.copy(alpha = 0.34f + 0.15f * pulse), Color.Transparent),
            center = center,
            radius = r * 1.35f,
        ),
        radius = r * 1.35f,
        center = center,
    )
    // Outer ring
    drawCircle(
        color = mainColor,
        radius = r,
        center = center,
        style = Stroke(width = if (target.isLocked) 8f else 5.5f),
    )
    // Inner dashed-feel segmented arcs
    drawCircle(
        color = glowColor.copy(alpha = 0.8f),
        radius = r * 0.62f,
        center = center,
        style = Stroke(width = 4f),
    )
    // Bullseye
    drawCircle(
        color = if (target.isLocked) SolarAmber else Color.White,
        radius = r * (0.20f + 0.04f * pulse),
        center = center,
    )
}

private fun DrawScope.drawReticle(
    center: Offset,
    isLocked: Boolean,
    primaryColor: Color,
    recoil: Float,
) {
    val color = if (isLocked) CoralPulse else primaryColor
    val radius = (if (isLocked) 54f else 44f) + recoil * 18f
    val tick = if (isLocked) 22f else 15f
    val gap = radius * 0.42f

    // Soft glow ring
    drawCircle(
        color = color.copy(alpha = if (isLocked) 0.25f else 0.12f),
        radius = radius + 12f,
        center = center,
        style = Stroke(width = 10f),
    )
    // Crisp ring
    drawCircle(
        color = color.copy(alpha = 0.92f),
        radius = radius,
        center = center,
        style = Stroke(width = if (isLocked) 5.5f else 3.5f),
    )
    // Cross ticks
    drawLine(color, Offset(center.x - radius - tick, center.y), Offset(center.x - gap, center.y), 4.5f, StrokeCap.Round)
    drawLine(color, Offset(center.x + gap, center.y), Offset(center.x + radius + tick, center.y), 4.5f, StrokeCap.Round)
    drawLine(color, Offset(center.x, center.y - radius - tick), Offset(center.x, center.y - gap), 4.5f, StrokeCap.Round)
    drawLine(color, Offset(center.x, center.y + gap), Offset(center.x, center.y + radius + tick), 4.5f, StrokeCap.Round)
    // Center dot
    drawCircle(
        color = if (isLocked) Color.White else color,
        radius = if (isLocked) 6.5f else 4.5f,
        center = center,
    )
}
