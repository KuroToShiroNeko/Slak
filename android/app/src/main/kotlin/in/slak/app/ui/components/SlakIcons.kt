package `in`.slak.app.ui.components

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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Crisp, zero-dependency vector icon pack drawn directly via Compose Canvas.
 * Replaces ugly letter glyphs ("P","S","F") without adding ~15 MB of material-icons-extended.
 */
object SlakIcons {

    @Composable
    fun BrandLogo(
        bgColor: Color,
        leafColor: Color,
        size: Dp = 32.dp,
        modifier: Modifier = Modifier,
    ) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            drawCircle(color = bgColor)
            val s = this.size.width / 108f
            val sw = 6.2f * s
            val leaf = Path().apply {
                moveTo(32f * s, 72f * s)
                cubicTo(34f * s, 47f * s, 49f * s, 31f * s, 76f * s, 29f * s)
                cubicTo(74f * s, 55f * s, 59f * s, 71f * s, 32f * s, 72f * s)
                close()
            }
            drawPath(leaf, color = leafColor, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val stem = Path().apply {
                moveTo(29f * s, 77f * s)
                cubicTo(37f * s, 66f * s, 46f * s, 58f * s, 58f * s, 51f * s)
            }
            drawPath(stem, color = leafColor, style = Stroke(width = sw * 0.9f, cap = StrokeCap.Round))
        }
    }

    @Composable
    fun Pulse(color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.09f
            val p = Path().apply {
                moveTo(w * 0.08f, h * 0.55f)
                lineTo(w * 0.28f, h * 0.55f)
                lineTo(w * 0.40f, h * 0.22f)
                lineTo(w * 0.58f, h * 0.80f)
                lineTo(w * 0.72f, h * 0.46f)
                lineTo(w * 0.92f, h * 0.46f)
            }
            drawPath(p, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    @Composable
    fun Split(color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.09f
            // Left vertical stem splitting into two angled arms
            drawLine(color, Offset(w * 0.50f, h * 0.86f), Offset(w * 0.50f, h * 0.48f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.50f, h * 0.48f), Offset(w * 0.22f, h * 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.50f, h * 0.48f), Offset(w * 0.78f, h * 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
            // Left arrow head
            drawLine(color, Offset(w * 0.22f, h * 0.20f), Offset(w * 0.39f, h * 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.22f, h * 0.20f), Offset(w * 0.22f, h * 0.37f), strokeWidth = sw, cap = StrokeCap.Round)
            // Right arrow head
            drawLine(color, Offset(w * 0.78f, h * 0.20f), Offset(w * 0.61f, h * 0.20f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.78f, h * 0.20f), Offset(w * 0.78f, h * 0.37f), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }

    @Composable
    fun Forecast(color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.09f
            val bw = w * 0.14f
            drawRoundRect(color, Offset(w * 0.15f, h * 0.56f), Size(bw, h * 0.28f), CornerRadius(bw * 0.35f))
            drawRoundRect(color, Offset(w * 0.43f, h * 0.38f), Size(bw, h * 0.46f), CornerRadius(bw * 0.35f))
            drawRoundRect(color, Offset(w * 0.71f, h * 0.20f), Size(bw, h * 0.64f), CornerRadius(bw * 0.35f))
            drawLine(color, Offset(w * 0.10f, h * 0.88f), Offset(w * 0.90f, h * 0.88f), strokeWidth = sw * 0.8f, cap = StrokeCap.Round)
        }
    }

    @Composable
    fun Shield(color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.088f
            val shield = Path().apply {
                moveTo(w * 0.50f, h * 0.10f)
                lineTo(w * 0.84f, h * 0.24f)
                lineTo(w * 0.82f, h * 0.54f)
                cubicTo(w * 0.80f, h * 0.73f, w * 0.66f, h * 0.85f, w * 0.50f, h * 0.91f)
                cubicTo(w * 0.34f, h * 0.85f, w * 0.20f, h * 0.73f, w * 0.18f, h * 0.54f)
                lineTo(w * 0.16f, h * 0.24f)
                close()
            }
            drawPath(shield, color = color, style = Stroke(width = sw, join = StrokeJoin.Round))
            val tick = Path().apply {
                moveTo(w * 0.36f, h * 0.51f)
                lineTo(w * 0.46f, h * 0.61f)
                lineTo(w * 0.65f, h * 0.40f)
            }
            drawPath(tick, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    @Composable
    fun Plus(color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.11f
            drawLine(color, Offset(w * 0.50f, h * 0.20f), Offset(w * 0.50f, h * 0.80f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }

    @Composable
    fun ArrowRight(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.10f
            drawLine(color, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.55f, h * 0.25f), Offset(w * 0.80f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.55f, h * 0.75f), Offset(w * 0.80f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }

    @Composable
    fun ArrowLeft(color: Color, size: Dp = 20.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.10f
            drawLine(color, Offset(w * 0.82f, h * 0.50f), Offset(w * 0.20f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.45f, h * 0.25f), Offset(w * 0.20f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.45f, h * 0.75f), Offset(w * 0.20f, h * 0.50f), strokeWidth = sw, cap = StrokeCap.Round)
        }
    }

    @Composable
    fun Spark(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val p = Path().apply {
                moveTo(cx, h * 0.08f)
                quadraticTo(cx, cy, w * 0.92f, cy)
                quadraticTo(cx, cy, cx, h * 0.92f)
                quadraticTo(cx, cy, w * 0.08f, cy)
                quadraticTo(cx, cy, cx, h * 0.08f)
                close()
            }
            drawPath(p, color = color)
        }
    }

    @Composable
    fun Copy(color: Color, size: Dp = 16.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.10f
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.34f, h * 0.34f),
                size = Size(w * 0.52f, h * 0.52f),
                cornerRadius = CornerRadius(w * 0.10f),
                style = Stroke(width = sw),
            )
            val back = Path().apply {
                moveTo(w * 0.28f, h * 0.64f)
                lineTo(w * 0.20f, h * 0.64f)
                lineTo(w * 0.20f, h * 0.20f)
                lineTo(w * 0.64f, h * 0.20f)
                lineTo(w * 0.64f, h * 0.28f)
            }
            drawPath(back, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }

    @Composable
    fun Sun(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val c = Offset(w / 2f, h / 2f)
            val sw = w * 0.10f
            drawCircle(color, radius = w * 0.20f, center = c, style = Stroke(width = sw))
            for (i in 0 until 8) {
                val a = i * (kotlin.math.PI / 4.0)
                val r1 = w * 0.33f
                val r2 = w * 0.43f
                drawLine(
                    color,
                    Offset(c.x + (kotlin.math.cos(a) * r1).toFloat(), c.y + (kotlin.math.sin(a) * r1).toFloat()),
                    Offset(c.x + (kotlin.math.cos(a) * r2).toFloat(), c.y + (kotlin.math.sin(a) * r2).toFloat()),
                    strokeWidth = sw,
                    cap = StrokeCap.Round,
                )
            }
        }
    }

    @Composable
    fun Moon(color: Color, size: Dp = 18.dp, modifier: Modifier = Modifier) {
        Canvas(modifier = modifier.size(size).clearAndSetSemantics {}) {
            val w = this.size.width
            val h = this.size.height
            val sw = w * 0.10f
            val moon = Path().apply {
                moveTo(w * 0.78f, h * 0.60f)
                cubicTo(w * 0.62f, h * 0.70f, w * 0.40f, h * 0.62f, w * 0.38f, h * 0.42f)
                cubicTo(w * 0.36f, h * 0.28f, w * 0.45f, h * 0.17f, w * 0.56f, h * 0.13f)
                cubicTo(w * 0.30f, h * 0.13f, w * 0.14f, h * 0.36f, w * 0.20f, h * 0.60f)
                cubicTo(w * 0.27f, h * 0.84f, w * 0.56f, h * 0.92f, w * 0.76f, h * 0.74f)
                cubicTo(w * 0.78f, h * 0.70f, w * 0.79f, h * 0.65f, w * 0.78f, h * 0.60f)
                close()
            }
            drawPath(moon, color = color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
