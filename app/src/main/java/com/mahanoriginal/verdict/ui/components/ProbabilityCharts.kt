package com.mahanoriginal.verdict.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mahanoriginal.verdict.ui.theme.TabularNumberStyle
import com.mahanoriginal.verdict.ui.theme.VerdictColors
import kotlin.math.roundToInt

private val VerdictEaseOutCubic = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun AnimatedProbabilityBar(
    label: String,
    probability: Double,
    accentColor: Color,
    isWinner: Boolean,
    subtext: String? = null,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val target = probability.coerceIn(0.0, 1.0).toFloat()
    val progress = remember(target, reducedMotion) { Animatable(if (reducedMotion) target else 0f) }

    LaunchedEffect(target, reducedMotion) {
        if (reducedMotion) progress.snapTo(target)
        else progress.animateTo(target, tween(durationMillis = 600, easing = VerdictEaseOutCubic))
    }

    val shownPct = (progress.value * 100f).roundToInt()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isWinner) VerdictColors.TextBone else VerdictColors.TextSecondary,
                modifier = Modifier.weight(1f)
            )
            LtrText(
                text = "$shownPct%",
                style = TabularNumberStyle.copy(fontSize = if (isWinner) 17.sp else 15.sp),
                color = if (isWinner) accentColor else VerdictColors.TextSecondary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = VerdictColors.ProbabilityTrack, size = size, cornerRadius = radius)
            val fillWidth = (size.width * progress.value).coerceAtLeast(if (target > 0f) size.height else 0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = if (isWinner) accentColor else VerdictColors.TextMuted,
                    size = Size(fillWidth, size.height),
                    cornerRadius = radius
                )
            }
        }
        if (!subtext.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = subtext, style = MaterialTheme.typography.bodyMedium, color = VerdictColors.TextMuted)
        }
    }
}

@Composable
fun NoulSplitBar(
    yesProbability: Double,
    yesColor: Color,
    yesLabel: String,
    noLabel: String,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val target = yesProbability.coerceIn(0.0, 1.0).toFloat()
    val anim = remember(target, reducedMotion) { Animatable(if (reducedMotion) target else 0.5f) }

    LaunchedEffect(target, reducedMotion) {
        if (reducedMotion) anim.snapTo(target)
        else anim.animateTo(target, tween(durationMillis = 620, easing = VerdictEaseOutCubic))
    }

    val yesPct = (anim.value * 100f).roundToInt()
    val noPct = 100 - yesPct

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(text = yesLabel, style = MaterialTheme.typography.labelMedium, color = VerdictColors.TextSecondary)
                LtrText(text = "$yesPct%", style = TabularNumberStyle.copy(fontSize = 36.sp), color = yesColor)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(text = noLabel, style = MaterialTheme.typography.labelMedium, color = VerdictColors.TextMuted)
                LtrText(text = "$noPct%", style = TabularNumberStyle.copy(fontSize = 20.sp), color = VerdictColors.TextSecondary)
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(14.dp)) {
            val radius = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = VerdictColors.ProbabilityTrack, size = size, cornerRadius = radius)
            val yesWidth = (size.width * anim.value).coerceIn(0f, size.width)
            if (yesWidth > 0f) {
                drawRoundRect(color = yesColor, size = Size(yesWidth, size.height), cornerRadius = radius)
            }
            drawLine(
                color = VerdictColors.Ink,
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
    }
}

@Composable
fun ScoreRubricTrack(
    score: Double,
    levelsCount: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val maxIdx = (levelsCount - 1).coerceAtLeast(1)
    val ratioTarget = (score / maxIdx.toDouble()).coerceIn(0.0, 1.0).toFloat()
    val reducedMotion = rememberReducedMotion()
    val anim = remember(ratioTarget, reducedMotion) { Animatable(if (reducedMotion) ratioTarget else 0f) }

    LaunchedEffect(ratioTarget, reducedMotion) {
        if (reducedMotion) anim.snapTo(ratioTarget)
        else anim.animateTo(ratioTarget, tween(620, easing = VerdictEaseOutCubic))
    }

    Canvas(modifier = modifier.fillMaxWidth().height(32.dp)) {
        val cy = size.height / 2f
        val pad = 12.dp.toPx()
        val trackWidth = (size.width - pad * 2f).coerceAtLeast(1f)
        val trackHeight = 10.dp.toPx()
        val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)

        drawRoundRect(
            color = VerdictColors.ProbabilityTrack,
            topLeft = Offset(pad, cy - trackHeight / 2f),
            size = Size(trackWidth, trackHeight),
            cornerRadius = radius
        )
        val fillW = trackWidth * anim.value
        if (fillW > 0f) {
            drawRoundRect(
                color = accentColor.copy(alpha = 0.85f),
                topLeft = Offset(pad, cy - trackHeight / 2f),
                size = Size(fillW, trackHeight),
                cornerRadius = radius
            )
        }
        for (i in 0..maxIdx) {
            val x = pad + trackWidth * (i.toFloat() / maxIdx.toFloat())
            drawCircle(color = VerdictColors.Ink, radius = 3.dp.toPx(), center = Offset(x, cy))
        }
        val markerX = pad + fillW
        drawCircle(color = VerdictColors.Ink, radius = 10.dp.toPx(), center = Offset(markerX, cy))
        drawCircle(color = accentColor, radius = 7.dp.toPx(), center = Offset(markerX, cy))
    }
}

@Composable
fun VoiceAmplitudeRings(amplitude: Float, isActive: Boolean, modifier: Modifier = Modifier) {
    val clamped = if (isActive) amplitude.coerceIn(0f, 1f) else 0f
    Canvas(modifier = modifier) {
        if (!isActive) return@Canvas
        val center = Offset(size.width / 2f, size.height / 2f)
        val baseRadius = size.minDimension * 0.34f
        val ring1 = baseRadius + (size.minDimension * 0.10f * (0.3f + clamped * 0.7f))
        val ring2 = baseRadius + (size.minDimension * 0.18f * (0.2f + clamped * 0.8f))
        drawCircle(color = VerdictColors.Lime.copy(alpha = 0.28f), radius = ring1, center = center, style = Stroke(width = 2.dp.toPx()))
        drawCircle(color = VerdictColors.Lime.copy(alpha = 0.12f), radius = ring2, center = center, style = Stroke(width = 1.5.dp.toPx()))
    }
}

@Composable
fun CompactLevelMeter(history: List<Float>, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.fillMaxWidth().height(34.dp)) {
        val bars = 28
        val barWidth = (size.width / (bars * 1.8f)).coerceAtLeast(2.dp.toPx())
        val step = size.width / bars
        val cy = size.height / 2f
        for (i in 0 until bars) {
            val sample = history.getOrElse(history.size - bars + i) { 0.08f }.coerceIn(0.08f, 1f)
            val barH = size.height * sample
            val x = i * step + step / 2f - barWidth / 2f
            drawRoundRect(
                color = if (sample > 0.25f) VerdictColors.Lime else VerdictColors.Border,
                topLeft = Offset(x, cy - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun MiniProbabilityBar(probability: Double, accentColor: Color, modifier: Modifier = Modifier) {
    val ratio = probability.coerceIn(0.0, 1.0).toFloat()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(VerdictColors.ProbabilityTrack)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(ratio.coerceAtLeast(0.06f))
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(accentColor)
        )
    }
}
