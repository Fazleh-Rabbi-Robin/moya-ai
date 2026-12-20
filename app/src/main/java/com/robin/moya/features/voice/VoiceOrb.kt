package com.robin.moya.features.voice

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.robin.moya.core.ui.theme.MoyaCyan
import com.robin.moya.core.ui.theme.MoyaError
import com.robin.moya.core.ui.theme.MoyaPrimary
import com.robin.moya.core.ui.theme.MoyaWarn
import com.robin.moya.domain.models.VoiceState

@Composable
fun VoiceOrb(
    state: VoiceState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    orbSize: Dp = 240.dp,
) {
    val transition = rememberInfiniteTransition(label = "orb")
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
        ),
        label = "spin",
    )

    val c1: Color
    val c2: Color
    when (state) {
        VoiceState.Listening -> { c1 = MoyaCyan; c2 = MoyaPrimary }
        VoiceState.Speaking -> { c1 = MoyaPrimary; c2 = MoyaCyan }
        VoiceState.ConfirmationRequired -> { c1 = MoyaWarn; c2 = MoyaPrimary }
        VoiceState.Error -> { c1 = MoyaError; c2 = MoyaPrimary }
        else -> { c1 = MoyaPrimary; c2 = MoyaCyan }
    }
    val breathing = state == VoiceState.Listening || state == VoiceState.Speaking
    val scale = if (breathing) pulse else 1f

    Box(
        modifier = modifier
            .size(orbSize)
            .semantics { contentDescription = "Microphone. ${state.title}" }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val ctr = center

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = 0.40f), Color.Transparent),
                    center = ctr,
                    radius = r,
                ),
                radius = r * scale,
                center = ctr,
            )

            val coreR = r * 0.62f * scale
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(c1, c2),
                    start = Offset(ctr.x - coreR, ctr.y - coreR),
                    end = Offset(ctr.x + coreR, ctr.y + coreR),
                ),
                radius = coreR,
                center = ctr,
            )

            if (state == VoiceState.Processing || state == VoiceState.ActionPending) {
                val ringR = coreR * 1.18f
                drawArc(
                    color = Color.White.copy(alpha = 0.9f),
                    startAngle = spin,
                    sweepAngle = 80f,
                    useCenter = false,
                    topLeft = Offset(ctr.x - ringR, ctr.y - ringR),
                    size = Size(ringR * 2f, ringR * 2f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            drawMic(ctr, coreR, Color.White)
        }
    }
}

private fun DrawScope.drawMic(center: Offset, unit: Float, color: Color) {
    val bodyW = unit * 0.40f
    val bodyH = unit * 0.70f
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - bodyW / 2f, center.y - unit * 0.47f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(bodyW / 2f, bodyW / 2f),
    )
    val line = Stroke(width = unit * 0.07f, cap = StrokeCap.Round)
    val arcR = unit * 0.33f
    drawArc(
        color = color,
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(center.x - arcR, center.y + unit * 0.02f - arcR),
        size = Size(arcR * 2f, arcR * 2f),
        style = line,
    )
    drawLine(
        color = color,
        start = Offset(center.x, center.y + unit * 0.35f),
        end = Offset(center.x, center.y + unit * 0.50f),
        strokeWidth = unit * 0.07f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(center.x - unit * 0.14f, center.y + unit * 0.50f),
        end = Offset(center.x + unit * 0.14f, center.y + unit * 0.50f),
        strokeWidth = unit * 0.07f,
        cap = StrokeCap.Round,
    )
}
