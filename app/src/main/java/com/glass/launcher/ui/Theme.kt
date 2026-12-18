@file:OptIn(ExperimentalTextApi::class)

package com.glass.launcher.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.glass.launcher.R

/* ---------- Scale: the design is drawn on a 1920 × 1080 grid ---------- */

/** dp per design pixel. Set once from the real screen width. */
val LocalU = staticCompositionLocalOf { 0.5f }

/** Size of the whole screen in real pixels, used to line up glass with the wallpaper. */
val LocalScreen = staticCompositionLocalOf { Size(1920f, 1080f) }
val LocalWall = staticCompositionLocalOf { Walls[0] }
val LocalAccent = staticCompositionLocalOf { Color(0xFF9AA8FF) }

/** The online photo in use, or null for a built-in wallpaper. */
val LocalPhoto = staticCompositionLocalOf<ImageBitmap?> { null }

@Composable
fun d(v: Number): Dp = (v.toFloat() * LocalU.current).dp

@Composable
fun s(v: Number): TextUnit = with(LocalDensity.current) { (v.toFloat() * LocalU.current).dp.toSp() } / LocalDensity.current.fontScale

/* ---------- Type ---------- */

val Onest = FontFamily(
    Font(R.font.onest, FontWeight.Light, variationSettings = FontVariation.Settings(FontVariation.weight(300))),
    Font(R.font.onest, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.onest, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.onest, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

val Ink = Color(0xFFF4F6FF)
val InkSoft = Color(0xCCECEFFF)

@Composable
fun Txt(
    text: String,
    size: Number,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Ink,
    tracking: Number = 0,
    lineHeight: Float = 1.2f,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            fontFamily = Onest,
            fontSize = s(size),
            fontWeight = weight,
            color = color,
            letterSpacing = s(tracking),
            lineHeight = s(size.toFloat() * lineHeight),
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/* ---------- Wallpapers: every UI tint comes from these ---------- */

data class Wall(
    val name: String,
    val top: Color, val mid: Color, val low: Color, val bottom: Color,
    val sky: Color, val glow: Color,
    val ridgeBack: Color, val ridgeFront: Color,
    val accent: Color,
)

val Walls = listOf(
    Wall("Dusk ridge", Color(0xFF0B1024), Color(0xFF171C43), Color(0xFF3A2C55), Color(0xFF120F1F),
        Color(0xFF4656B4), Color(0xFFFFA880), Color(0xFF1B1838), Color(0xFF0E0C1D), Color(0xFF9AA8FF)),
    Wall("Ember", Color(0xFF140A12), Color(0xFF33182A), Color(0xFF6A3040), Color(0xFF130A0E),
        Color(0xFF8A3A60), Color(0xFFFFB070), Color(0xFF2A1420), Color(0xFF120A10), Color(0xFFFFB48A)),
    Wall("Lagoon", Color(0xFF06141A), Color(0xFF0E2C3A), Color(0xFF1F4A55), Color(0xFF071216),
        Color(0xFF2A7A8A), Color(0xFF9FE0C8), Color(0xFF0F2A30), Color(0xFF081619), Color(0xFF8FE3D2)),
    Wall("Orchid", Color(0xFF120A22), Color(0xFF2A1648), Color(0xFF4A2A6A), Color(0xFF0E0818),
        Color(0xFF7A4AC0), Color(0xFFFF9FD0), Color(0xFF24143A), Color(0xFF100A1C), Color(0xFFD7A8FF)),
)

private val ridgeBack = floatArrayOf(0f, 760f, 220f, 640f, 380f, 700f, 560f, 560f, 760f, 690f, 930f, 610f,
    1120f, 700f, 1320f, 580f, 1520f, 690f, 1720f, 620f, 1920f, 700f)
private val ridgeFront = floatArrayOf(0f, 860f, 260f, 760f, 470f, 820f, 700f, 730f, 940f, 830f, 1180f, 750f,
    1420f, 840f, 1660f, 770f, 1920f, 840f)

private fun ridge(points: FloatArray, sx: Float, sy: Float, full: Size) = Path().apply {
    moveTo(points[0] * sx, points[1] * sy)
    var i = 2
    while (i < points.size) { lineTo(points[i] * sx, points[i + 1] * sy); i += 2 }
    lineTo(full.width, full.height); lineTo(0f, full.height); close()
}

/** Paints the wallpaper for a screen of size [full]. Glass panes repaint it blurred behind themselves. */
/**
 * Paints the wallpaper for a screen of size [full]: the online [photo] when there is one, cropped to fill
 * and darkened so the glass and text stay readable; otherwise the built-in [w]. Glass panes repaint it
 * blurred behind themselves.
 */
fun DrawScope.drawWall(w: Wall, full: Size, photo: ImageBitmap? = null) {
    if (photo != null) {
        val scale = maxOf(full.width / photo.width, full.height / photo.height)
        val srcW = (full.width / scale).toInt().coerceAtMost(photo.width)
        val srcH = (full.height / scale).toInt().coerceAtMost(photo.height)
        drawImage(
            photo,
            srcOffset = IntOffset((photo.width - srcW) / 2, (photo.height - srcH) / 2),
            srcSize = IntSize(srcW, srcH),
            dstSize = IntSize(full.width.toInt(), full.height.toInt()),
            filterQuality = FilterQuality.Medium,
        )
        drawRect(Color(0x4D050610), size = full)
        drawRect(Brush.verticalGradient(
            0f to Color(0x8C050610), 0.32f to Color(0x1A050610), 0.55f to Color(0x1A050610), 1f to Color(0xB3050610),
            endY = full.height), size = full)
        return
    }
    val sx = full.width / 1920f
    val sy = full.height / 1080f
    drawRect(Brush.verticalGradient(0f to w.top, 0.52f to w.mid, 0.76f to w.low, 1f to w.bottom, endY = full.height), size = full)
    drawRect(Brush.radialGradient(listOf(w.sky.copy(alpha = 0.55f), Color.Transparent),
        center = Offset(full.width * 0.18f, full.height * 0.08f), radius = full.width * 0.42f), size = full)
    drawRect(Brush.radialGradient(listOf(w.glow.copy(alpha = 0.42f), Color.Transparent),
        center = Offset(full.width * 0.66f, full.height * 0.8f), radius = full.width * 0.4f), size = full)
    drawPath(ridge(ridgeBack, sx, sy, full), w.ridgeBack.copy(alpha = 0.85f))
    drawPath(ridge(ridgeFront, sx, sy, full), w.ridgeFront)
    drawRect(Brush.verticalGradient(
        0f to Color(0x59050610), 0.3f to Color.Transparent, 0.58f to Color.Transparent, 1f to Color(0x80050610),
        endY = full.height), size = full)
}
