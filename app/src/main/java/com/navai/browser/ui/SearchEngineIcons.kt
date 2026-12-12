package com.navai.browser.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.navai.browser.core.SearchEngine

/**
 * Crisp multi-color vector brand logos rendered cleanly with Jetpack Compose Canvas
 * for all 7 supported search engines (Google, DuckDuckGo, Brave, Bing, Ecosia, Yahoo, Yandex).
 */
@Composable
fun SearchEngineLogo(
    engine: SearchEngine,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        when (engine) {
            SearchEngine.GOOGLE -> {
                // Multi-color 4-arc Google G on subtle white disc
                drawCircle(color = Color.White, radius = w * 0.49f)
                val stroke = w * 0.17f
                val inset = stroke * 0.85f
                val arcSize = Size(w - inset * 2f, h - inset * 2f)
                val topLeft = Offset(inset, inset)
                // Red top-left
                drawArc(
                    color = Color(0xFFEA4335),
                    startAngle = 210f,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                // Yellow left
                drawArc(
                    color = Color(0xFFFBBC05),
                    startAngle = 140f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                // Green bottom
                drawArc(
                    color = Color(0xFF34A853),
                    startAngle = 40f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                // Blue right
                drawArc(
                    color = Color(0xFF4285F4),
                    startAngle = -5f,
                    sweepAngle = 50f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                // Horizontal bar of G
                drawLine(
                    color = Color(0xFF4285F4),
                    start = Offset(cx, cy),
                    end = Offset(w - inset * 0.65f, cy),
                    strokeWidth = stroke * 0.92f,
                    cap = StrokeCap.Butt
                )
            }

            SearchEngine.DUCKDUCKGO -> {
                // Warm orange-red badge with white stylized duck head & bowtie
                drawCircle(color = Color(0xFFDE5833), radius = w * 0.49f)
                // Duck head
                drawCircle(color = Color.White, radius = w * 0.23f, center = Offset(cx * 0.94f, cy * 0.82f))
                // Yellow beak
                val beak = Path().apply {
                    moveTo(cx * 1.1f, cy * 0.78f)
                    lineTo(w * 0.84f, cy * 0.90f)
                    lineTo(cx * 1.08f, cy * 1.02f)
                    close()
                }
                drawPath(beak, color = Color(0xFFFBBF24))
                // Eye
                drawCircle(color = Color(0xFF1E293B), radius = w * 0.042f, center = Offset(cx * 0.96f, cy * 0.76f))
                // Green bowtie
                val bow = Path().apply {
                    moveTo(cx * 0.62f, h * 0.74f)
                    lineTo(cx * 1.24f, h * 0.88f)
                    lineTo(cx * 1.24f, h * 0.74f)
                    lineTo(cx * 0.62f, h * 0.88f)
                    close()
                }
                drawPath(bow, color = Color(0xFF22C55E))
            }

            SearchEngine.BRAVE -> {
                // Brave Lion Crimson-Orange Shield
                val shield = Path().apply {
                    moveTo(w * 0.16f, h * 0.18f)
                    lineTo(w * 0.50f, h * 0.08f)
                    lineTo(w * 0.84f, h * 0.18f)
                    lineTo(w * 0.78f, h * 0.68f)
                    lineTo(w * 0.50f, h * 0.93f)
                    lineTo(w * 0.22f, h * 0.68f)
                    close()
                }
                drawPath(shield, color = Color(0xFFFB542B))
                val lionFace = Path().apply {
                    moveTo(w * 0.30f, h * 0.32f)
                    lineTo(w * 0.50f, h * 0.24f)
                    lineTo(w * 0.70f, h * 0.32f)
                    lineTo(w * 0.64f, h * 0.62f)
                    lineTo(w * 0.50f, h * 0.78f)
                    lineTo(w * 0.36f, h * 0.62f)
                    close()
                }
                drawPath(lionFace, color = Color.White)
                // Brow / nose triangle accent
                val nose = Path().apply {
                    moveTo(w * 0.42f, h * 0.48f)
                    lineTo(w * 0.58f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.62f)
                    close()
                }
                drawPath(nose, color = Color(0xFFFB542B))
            }

            SearchEngine.BING -> {
                // Crisp Teal-Blue Bing folded ribbon 'b'
                drawRoundRect(
                    color = Color(0xFF008373),
                    cornerRadius = CornerRadius(w * 0.24f, h * 0.24f),
                    size = this.size
                )
                val ribbon = Path().apply {
                    moveTo(w * 0.31f, h * 0.18f)
                    lineTo(w * 0.45f, h * 0.26f)
                    lineTo(w * 0.45f, h * 0.56f)
                    lineTo(w * 0.69f, h * 0.46f)
                    lineTo(w * 0.76f, h * 0.62f)
                    lineTo(w * 0.44f, h * 0.82f)
                    lineTo(w * 0.31f, h * 0.73f)
                    close()
                }
                drawPath(ribbon, color = Color.White)
            }

            SearchEngine.ECOSIA -> {
                // Eco Green Globe + Leaf accent
                drawCircle(color = Color(0xFF2FA84F), radius = w * 0.49f)
                val leaf = Path().apply {
                    moveTo(w * 0.28f, h * 0.72f)
                    quadraticTo(w * 0.28f, h * 0.28f, w * 0.74f, h * 0.24f)
                    quadraticTo(w * 0.72f, h * 0.70f, w * 0.28f, h * 0.72f)
                    close()
                }
                drawPath(leaf, color = Color.White)
                drawLine(
                    color = Color(0xFF2FA84F),
                    start = Offset(w * 0.31f, h * 0.69f),
                    end = Offset(w * 0.64f, h * 0.34f),
                    strokeWidth = w * 0.06f,
                    cap = StrokeCap.Round
                )
            }

            SearchEngine.YAHOO -> {
                // Deep Purple Yahoo 'Y!' monogram
                drawCircle(color = Color(0xFF6001D2), radius = w * 0.49f)
                val layout = textMeasurer.measure(
                    text = "Y!",
                    style = TextStyle(
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = (size.value * 0.52f).sp
                    )
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        (w - layout.size.width) / 2f,
                        (h - layout.size.height) / 2f
                    )
                )
            }

            SearchEngine.YANDEX -> {
                // Yandex Crimson Red disc + crisp White Cyrillic/Latin 'Я' / 'Y' style mark
                drawCircle(color = Color(0xFFFC3F1D), radius = w * 0.49f)
                val layout = textMeasurer.measure(
                    text = "Ya",
                    style = TextStyle(
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = (size.value * 0.44f).sp
                    )
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        (w - layout.size.width) / 2f,
                        (h - layout.size.height) / 2f
                    )
                )
            }
        }
    }
}
