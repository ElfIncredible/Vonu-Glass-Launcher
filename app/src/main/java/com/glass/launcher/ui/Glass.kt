package com.glass.launcher.ui

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot

/**
 * A pane of liquid glass: the wallpaper behind it, blurred and tinted, with light
 * catching the top edge and a darker lower lip. Blur needs Android 12+; older TVs
 * get the tint alone.
 */
@Composable
fun Glass(
    modifier: Modifier,
    shape: Shape,
    fill: Color = Color.White.copy(alpha = 0.06f),
    elevated: Boolean = true,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    val wall = LocalWall.current
    val screen = LocalScreen.current
    val photo = LocalPhoto.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val blurRadius = d(34)
    val edge = d(1.5f)
    val shadowModifier = if (elevated) Modifier.shadow(d(22), shape, clip = false,
        ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = Color.Black.copy(alpha = 0.6f)) else Modifier

    Box(
        modifier
            .then(shadowModifier)
            .onGloballyPositioned { origin = it.positionInRoot() },
        contentAlignment = contentAlignment,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Canvas(Modifier.matchParentSize().blur(blurRadius, BlurredEdgeTreatment(shape))) {
                translate(-origin.x, -origin.y) { drawWall(wall, screen, photo) }
            }
        }
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .background(fill)
                .background(Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.14f),
                    0.55f to Color.White.copy(alpha = 0.03f),
                    1f to Color.Transparent,
                ))
                .border(edge, Brush.verticalGradient(
                    0f to Color.White.copy(alpha = 0.55f),
                    0.35f to Color.White.copy(alpha = 0.12f),
                    1f to Color.Black.copy(alpha = 0.28f),
                ), shape)
        )
        content()
    }
}
