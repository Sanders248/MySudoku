package com.example.mysudoku.ui.game

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal data class RecordColors(val container: Color, val ink: Color, val accent: Color)

@Composable
internal fun victoryRecordColors(): RecordColors = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
    RecordColors(Color(0xFF493620), Color(0xFFFFE2AE), Color(0xFFFFBD6A))
} else {
    RecordColors(Color(0xFFFFEBC8), Color(0xFF604012), Color(0xFFAE681E))
}

internal fun Float.phase(start: Float, end: Float): Float = ((this - start) / (end - start)).coerceIn(0f, 1f)

@Composable
internal fun VictoryHero(
    gameId: String,
    newRecord: Boolean,
    hasAchievements: Boolean,
    recordColors: RecordColors,
    progress: () -> Float,
) {
    val colors = MaterialTheme.colorScheme
    val fill = if (newRecord) recordColors.container else colors.primaryContainer
    val ink = if (newRecord) recordColors.ink else colors.onPrimaryContainer
    val accent = if (newRecord) recordColors.accent else colors.primary
    val confettiColors = listOf(colors.primary, lerp(colors.primary, colors.surface, 0.4f), recordColors.accent, colors.secondary)
    val confetti = remember(gameId, hasAchievements) {
        if (hasAchievements) generateConfetti(Random(gameId.hashCode())) else emptyList()
    }

    Canvas(Modifier.fillMaxWidth().height(110.dp).clipToBounds()) {
        val frame = progress()
        val reveal = FastOutSlowInEasing.transform(frame.phase(0f, 0.27f))
        val rebound = sin(frame.phase(0.06f, 0.48f) * PI).toFloat() * 0.07f
        val baseRadius = 34.dp.toPx()
        val radius = baseRadius * (0.77f + reveal * 0.23f + rebound)
        val pulse = frame.phase(0.04f, 0.72f)
        if (pulse in 0.001f..0.999f) {
            drawCircle(accent.copy(alpha = 0.36f * (1f - pulse)), radius + 17.dp.toPx() * pulse, style = Stroke(1.5.dp.toPx()))
        }

        for (particle in confetti) {
            val age = frame.phase(particle.start, particle.end)
            if (age <= 0f || age >= 1f) continue
            val distance = 1f - (1f - age) * (1f - age)
            val x = particle.direction.x * (baseRadius + (size.width * 0.45f - baseRadius) * distance * particle.reach)
            val y = particle.direction.y * (baseRadius + size.height * 0.16f * distance * particle.reach) + 10.dp.toPx() * age * age
            val position = center + Offset(x, y)
            val alpha = age.phase(0f, 0.13f) * (1f - age.phase(0.52f, 1f))
            val color = confettiColors[particle.colorIndex].copy(alpha = alpha)
            val width = particle.width.dp.toPx()
            if (particle.round) {
                drawCircle(color, width * 0.55f, position)
            } else {
                rotate(particle.spin * age, position) {
                    drawRoundRect(color, position - Offset(width / 2f, width), Size(width, width * 2f), CornerRadius(width * 0.25f))
                }
            }
        }

        drawCircle(fill, radius)
        val glyph = FastOutSlowInEasing.transform(frame.phase(0.06f, 0.56f))
        when {
            newRecord -> {
                val rim = radius + 6.dp.toPx()
                drawCircle(accent.copy(alpha = 0.23f), rim, style = Stroke(1.dp.toPx()))
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * glyph,
                    useCenter = false,
                    topLeft = center - Offset(rim, rim),
                    size = Size(rim * 2f, rim * 2f),
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
                )
                drawStopwatch(center, radius, glyph, ink)
                if (hasAchievements) {
                    val badge = 13.dp.toPx() * FastOutSlowInEasing.transform(frame.phase(0.29f, 0.54f))
                    val anchor = center + Offset(radius * 0.84f, radius * 0.72f)
                    if (badge > 0f) {
                        drawCircle(colors.surface, badge + 2.dp.toPx(), anchor)
                        drawCircle(colors.primaryContainer, badge, anchor)
                        drawStar(colors.onPrimaryContainer, anchor, badge * 0.57f)
                    }
                }
            }
            hasAchievements -> drawStar(ink, center, radius * (0.35f + 0.24f * glyph))
            else -> drawCheck(ink, center, radius, glyph)
        }
    }
}

private data class ConfettiParticle(
    val direction: Offset,
    val reach: Float,
    val start: Float,
    val end: Float,
    val width: Float,
    val spin: Float,
    val colorIndex: Int,
    val round: Boolean,
)

private fun generateConfetti(random: Random): List<ConfettiParticle> {
    val count = 30
    return List(count) { index ->
        val angle = (index + random.nextFloat() * 0.8) * (2 * PI / count)
        val start = 0.16f + random.nextFloat() * 0.14f
        ConfettiParticle(
            direction = Offset(cos(angle).toFloat(), sin(angle).toFloat()),
            reach = 0.5f + random.nextFloat() * 0.5f,
            start = start,
            end = start + 0.44f + random.nextFloat() * 0.23f,
            width = 2.3f + random.nextFloat() * 1.5f,
            spin = (random.nextFloat() - 0.5f) * 540f,
            colorIndex = index % 4,
            round = index % 3 == 0,
        )
    }
}

private fun DrawScope.drawCheck(color: Color, center: Offset, radius: Float, progress: Float) {
    val start = center + Offset(-radius * 0.43f, radius * 0.03f)
    val middle = center + Offset(-radius * 0.13f, radius * 0.31f)
    val finish = center + Offset(radius * 0.43f, -radius * 0.31f)
    val stroke = 3.5.dp.toPx()
    if (progress > 0f) drawLine(color, start, lerp(start, middle, progress.phase(0f, 0.38f)), stroke, StrokeCap.Round)
    if (progress > 0.38f) drawLine(color, middle, lerp(middle, finish, progress.phase(0.38f, 1f)), stroke, StrokeCap.Round)
}

private fun DrawScope.drawStopwatch(center: Offset, radius: Float, progress: Float, color: Color) {
    val dial = center + Offset(0f, radius * 0.09f)
    val face = radius * 0.46f
    val stroke = 2.4.dp.toPx()
    drawCircle(color, face, dial, style = Stroke(stroke))
    drawLine(color, dial - Offset(0f, face), center - Offset(0f, radius * 0.65f), stroke, StrokeCap.Round)
    drawLine(color, center + Offset(-radius * 0.16f, -radius * 0.65f), center + Offset(radius * 0.16f, -radius * 0.65f), stroke, StrokeCap.Round)
    drawLine(color, dial + Offset(face * 0.71f, -face * 0.71f), dial + Offset(face * 0.92f, -face * 0.92f), stroke, StrokeCap.Round)
    val angle = (-0.75 + progress * 2.25) * PI
    val hand = Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (face * 0.65f)
    drawLine(color, dial, dial + hand, stroke, StrokeCap.Round)
}

private fun DrawScope.drawStar(color: Color, center: Offset, radius: Float) {
    val path = Path().apply {
        for (point in 0 until 10) {
            val angle = point * PI / 5 - PI / 2
            val reach = if (point % 2 == 0) radius else radius * 0.46f
            val x = center.x + cos(angle).toFloat() * reach
            val y = center.y + sin(angle).toFloat() * reach
            if (point == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
    drawPath(path, color)
}
