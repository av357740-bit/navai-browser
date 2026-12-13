package com.navai.browser.ui.mcp

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.navai.browser.mcp.McpConnectionState
import com.navai.browser.mcp.McpSessionUiState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Centered 50% Animated Blue-Cyan Flame HUD (v1.4.0).
 * Replaces the old full-width dark status bar with organic animated blue-cyan flame peaks
 * (#1E6BFF, #4DA3FF, #EAF4FF on #0A0F1A), 1-line English step text (NEVER "Thinking"),
 * a compact health dot, and an always-reachable red STOP control.
 */
@Composable
fun McpLiveOverlay(
    uiState: McpSessionUiState,
    onOpenSheet: () -> Unit,
    onEmergencyStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!uiState.isSessionActive) return

    val statusDotColor = when (uiState.connectionState) {
        McpConnectionState.PAUSED_FOR_HUMAN -> Color(0xFFF59E0B)
        McpConnectionState.CONNECTING -> Color(0xFFF59E0B)
        McpConnectionState.ERROR, McpConnectionState.BLOCKED -> Color(0xFFEF4444)
        else -> Color(0xFF10B981)
    }

    val rawMsg = uiState.liveActionMessage
        .replace(Regex("\\bthinking\\.{0,3}\\b", RegexOption.IGNORE_CASE), "")
        .trim()
    val message = rawMsg.ifBlank {
        if (uiState.isZeroMcpRunning) "Running offline action plan"
        else "Connected and ready"
    }

    val transition = rememberInfiniteTransition(label = "blueFlameHud")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "flamePhase"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Surface(
            onClick = onOpenSheet,
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFF0A0F1A),
            border = BorderStroke(1.dp, Color(0xFF4DA3FF).copy(alpha = 0.55f)),
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .widthIn(min = 230.dp, max = 380.dp)
                .height(38.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Animated Blue-Cyan Organic Flame Peaks Canvas
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawRect(color = Color(0xFF0A0F1A))

                    data class FlameLayer(
                        val amp: Float,
                        val freq: Float,
                        val speed: Float,
                        val color: Color,
                        val baseRatio: Float
                    )

                    val layers = listOf(
                        FlameLayer(h * 0.44f, 0.022f, 1.0f, Color(0xFF1E6BFF).copy(alpha = 0.72f), 0.88f),
                        FlameLayer(h * 0.34f, 0.032f, 1.5f, Color(0xFF4DA3FF).copy(alpha = 0.78f), 0.94f),
                        FlameLayer(h * 0.22f, 0.048f, 2.0f, Color(0xFFEAF4FF).copy(alpha = 0.58f), 0.99f)
                    )

                    for (layer in layers) {
                        val path = Path()
                        path.moveTo(0f, h)
                        var x = 0f
                        while (x <= w + 8f) {
                            val clampedX = x.coerceAtMost(w)
                            val env = sin((clampedX / w) * PI).toFloat()
                            val wave = sin(clampedX * layer.freq + phase * layer.speed) * 0.55f +
                                cos(clampedX * layer.freq * 1.6f - phase * layer.speed * 1.2f) * 0.45f
                            val y = (h * layer.baseRatio) - abs(wave) * layer.amp * (0.45f + 0.55f * env)
                            path.lineTo(clampedX, y)
                            x += 8f
                        }
                        path.lineTo(w, h)
                        path.close()
                        drawPath(path = path, color = layer.color)
                    }
                }

                // Foreground 1-line English step label + compact STOP button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 12.dp, end = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusDotColor)
                    )

                    Text(
                        text = message,
                        color = Color(0xFFEAF4FF),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Button(
                        onClick = onEmergencyStop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(26.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Emergency Stop",
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "STOP",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
