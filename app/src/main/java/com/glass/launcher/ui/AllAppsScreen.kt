package com.glass.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.glass.launcher.data.Apps
import com.glass.launcher.data.TvApp
import kotlinx.coroutines.delay

@Composable
fun AllAppsScreen(apps: List<TvApp>, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val first = remember { FocusRequester() }

    Glass(
        Modifier.fillMaxSize().padding(horizontal = d(112), vertical = d(96)),
        RoundedCornerShape(d(48)),
        fill = Color(0x80101228),
    ) {
        Column(
            Modifier.fillMaxSize().padding(start = d(72), end = d(72), top = d(56)),
            verticalArrangement = Arrangement.spacedBy(d(36)),
        ) {
            Txt("All apps", 56, weight = FontWeight.Medium, tracking = -1.5)
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                horizontalArrangement = Arrangement.spacedBy(d(28)),
                verticalArrangement = Arrangement.spacedBy(d(28)),
                contentPadding = PaddingValues(start = d(8), end = d(8), top = d(8), bottom = d(56)),
            ) {
                itemsIndexed(apps, key = { _, a -> a.packageName }) { i, app ->
                    AppCard(
                        app,
                        if (i == 0) Modifier.focusRequester(first) else Modifier,
                    ) { Apps.launch(context, app.packageName) }
                }
            }
        }
    }

    LaunchedEffect(apps.isNotEmpty()) {
        if (apps.isNotEmpty()) {
            delay(80)
            try { first.requestFocus() } catch (_: Exception) { }
        }
    }
}

@Composable
private fun AppCard(app: TvApp, modifier: Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccent.current
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "cardScale")
    val fill by animateColorAsState(
        if (focused) accent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.07f), label = "cardFill")
    val shape = RoundedCornerShape(d(28))
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .fillMaxWidth()
            .height(d(132))
            .clip(shape)
            .background(fill)
            .border(d(1.5f), Color.White.copy(alpha = if (focused) 0.6f else 0.13f), shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = d(24), vertical = d(20)),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        AppIcon(app, 40)
        Txt(app.label, 26, weight = FontWeight.Medium, maxLines = 1)
    }
}
