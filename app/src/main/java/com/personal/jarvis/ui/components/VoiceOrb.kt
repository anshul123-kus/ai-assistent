package com.personal.jarvis.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicNone
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.personal.jarvis.core.ai.LiveSessionState
import com.personal.jarvis.service.ServiceMode

@Composable
fun VoiceOrb(
    serviceMode: ServiceMode,
    liveState: LiveSessionState,
    amplitude: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "orbPulse")
    val breath by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )

    val ampScale by animateFloatAsState(
        targetValue = 1f + (amplitude * 0.35f),
        animationSpec = tween(90),
        label = "amp"
    )

    val (c1, c2) = when {
        serviceMode == ServiceMode.STOPPED -> Color(0xFF334155) to Color(0xFF1E293B)
        serviceMode == ServiceMode.STANDBY_WAKE_WORD -> Color(0xFF0EA5E9) to Color(0xFF1D4ED8)
        liveState == LiveSessionState.SPEAKING -> Color(0xFF10B981) to Color(0xFF059669)
        liveState == LiveSessionState.EXECUTING_SKILL -> Color(0xFFF59E0B) to Color(0xFFD97706)
        liveState == LiveSessionState.CONNECTING -> Color(0xFF6366F1) to Color(0xFF4F46E5)
        liveState == LiveSessionState.ERROR -> Color(0xFFEF4444) to Color(0xFFB91C1C)
        else -> Color(0xFF38BDF8) to Color(0xFFA855F7)
    }

    val scale = if (serviceMode == ServiceMode.LIVE_ACTIVE) breath * ampScale else breath

    Box(
        modifier = modifier
            .size(190.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(190.dp)) {
            val baseRadius = size.minDimension / 2.9f
            // Outer glow ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c1.copy(alpha = 0.42f), Color.Transparent),
                    center = center,
                    radius = baseRadius * 1.65f * scale
                ),
                radius = baseRadius * 1.65f * scale,
                center = center
            )
            // Mid ring
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(c2.copy(alpha = 0.55f), c1.copy(alpha = 0.12f)),
                    center = center,
                    radius = baseRadius * 1.25f * scale
                ),
                radius = baseRadius * 1.25f * scale,
                center = center
            )
            // Core glowing sphere
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(c1, c2),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                ),
                radius = baseRadius * scale,
                center = center
            )
        }

        val icon = when {
            serviceMode == ServiceMode.LIVE_ACTIVE -> Icons.Rounded.GraphicEq
            serviceMode == ServiceMode.STANDBY_WAKE_WORD -> Icons.Rounded.Mic
            else -> Icons.Rounded.MicNone
        }
        Icon(
            imageVector = icon,
            contentDescription = "Toggle Live Mode",
            tint = Color.White,
            modifier = Modifier.size(44.dp)
        )
    }
}
