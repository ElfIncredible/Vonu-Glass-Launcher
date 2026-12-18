package com.glass.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import kotlin.math.cos
import kotlin.math.sin

enum class Glyph { Search, Wifi, Gear, Person, Grid, Cloud, Chevron, Back, Pin }

/** Line icons drawn on a 24-unit grid, in one stroke weight. */
@Composable
fun Icon(glyph: Glyph, size: Number, color: Color = Ink, weight: Float = 1.8f) {
    Canvas(Modifier.size(d(size))) {
        val k = this.size.width / 24f
        val st = Stroke(width = weight * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * k, y * k)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, p(x1, y1), p(x2, y2), st.width, StrokeCap.Round)
        fun ring(cx: Float, cy: Float, r: Float) = drawCircle(color, r * k, p(cx, cy), style = st)
        fun arc(cx: Float, cy: Float, r: Float, start: Float, sweep: Float) =
            drawArc(color, start, sweep, false, p(cx - r, cy - r), Size(2 * r * k, 2 * r * k), style = st)
        when (glyph) {
            Glyph.Search -> { ring(11f, 11f, 7f); line(20f, 20f, 16f, 16f) }
            Glyph.Wifi -> {
                arc(12f, 21f, 15f, 225f, 90f); arc(12f, 21f, 10.5f, 225f, 90f); arc(12f, 21f, 6f, 225f, 90f)
                drawCircle(color, 1.1f * k, p(12f, 19.5f))
            }
            Glyph.Gear -> {
                ring(12f, 12f, 3f); ring(12f, 12f, 6.8f)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    line(12f + 6.8f * cos(a).toFloat(), 12f + 6.8f * sin(a).toFloat(),
                        12f + 9.4f * cos(a).toFloat(), 12f + 9.4f * sin(a).toFloat())
                }
            }
            Glyph.Person -> { ring(12f, 8.5f, 3.5f); arc(12f, 20f, 7f, 180f, 180f) }
            Glyph.Grid -> {
                for ((x, y) in listOf(3.5f to 3.5f, 14.5f to 3.5f, 3.5f to 14.5f, 14.5f to 14.5f))
                    drawRoundRect(color, p(x, y), Size(6f * k, 6f * k), CornerRadius(1.8f * k), style = st)
            }
            Glyph.Cloud -> {
                line(12f, 3.5f, 12f, 5f); line(5.6f, 6.1f, 6.6f, 7.1f); line(3.5f, 12.5f, 5f, 12.5f)
                arc(12f, 11f, 4f, 200f, 130f)
                val cloud = Path().apply {
                    moveTo(7.5f * k, 19.5f * k); lineTo(17f * k, 19.5f * k)
                    cubicTo(21.7f * k, 19.5f * k, 21.7f * k, 12.5f * k, 17f * k, 12.5f * k)
                    cubicTo(16f * k, 9.5f * k, 9.5f * k, 9.8f * k, 7.8f * k, 13.8f * k)
                    cubicTo(4f * k, 13.8f * k, 4f * k, 19.5f * k, 7.5f * k, 19.5f * k); close()
                }
                drawPath(cloud, color, style = st)
            }
            Glyph.Chevron -> { line(9f, 5f, 16f, 12f); line(16f, 12f, 9f, 19f) }
            Glyph.Back -> { line(15f, 5f, 8f, 12f); line(8f, 12f, 15f, 19f) }
            Glyph.Pin -> {
                val pin = Path().apply {
                    moveTo(12f * k, 21f * k)
                    cubicTo(7f * k, 15.5f * k, 5f * k, 12.5f * k, 5f * k, 9.5f * k)
                    cubicTo(5f * k, 5.5f * k, 8.2f * k, 3f * k, 12f * k, 3f * k)
                    cubicTo(15.8f * k, 3f * k, 19f * k, 5.5f * k, 19f * k, 9.5f * k)
                    cubicTo(19f * k, 12.5f * k, 17f * k, 15.5f * k, 12f * k, 21f * k); close()
                }
                drawPath(pin, color, style = st)
                ring(12f, 9.5f, 2.5f)
            }
        }
    }
}

/** The Vonu mark: rounded hexagon in the Vonu Glass hue, white V, screen signal. */
@Composable
fun VonuMark(size: Number) {
    Canvas(Modifier.size(d(size))) {
        val k = this.size.width / 108f
        val hex = Path()
        val pts = (0 until 6).map { i ->
            val a = Math.toRadians(-90.0 + 60 * i)
            Offset((54 + 40 * cos(a)).toFloat() * k, (54 + 40 * sin(a)).toFloat() * k)
        }
        val r = 9f * k
        fun toward(a: Offset, b: Offset, t: Float): Offset {
            val dx = b.x - a.x; val dy = b.y - a.y
            val len = kotlin.math.sqrt(dx * dx + dy * dy)
            return Offset(a.x + dx * t / len, a.y + dy * t / len)
        }
        for (i in 0 until 6) {
            val p0 = pts[(i + 5) % 6]; val p1 = pts[i]; val p2 = pts[(i + 1) % 6]
            val a = toward(p1, p0, r); val b = toward(p1, p2, r)
            if (i == 0) hex.moveTo(a.x, a.y) else hex.lineTo(a.x, a.y)
            hex.quadraticTo(p1.x, p1.y, b.x, b.y)
        }
        hex.close()
        drawPath(hex, Color(0xFF4B57C9))
        val st = 10f * k
        drawLine(Color.White, Offset(38f * k, 42f * k), Offset(54f * k, 72f * k), st, StrokeCap.Round)
        drawLine(Color.White, Offset(54f * k, 72f * k), Offset(70f * k, 42f * k), st, StrokeCap.Round)
        drawRoundRect(Color.White, Offset(46f * k, 26f * k), Size(16f * k, 11f * k), CornerRadius(2.5f * k))
        drawRect(Color.White, Offset(52f * k, 37f * k), Size(4f * k, 3f * k))
    }
}
