package com.glass.launcher.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import com.glass.launcher.data.Apps
import com.glass.launcher.data.Preview
import com.glass.launcher.data.TvApp
import com.glass.launcher.data.Weather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TILE_W = 300f
private const val TILE_GAP = 32f
private const val ALL_W = 170f
private const val POP_W = 640f

@Composable
fun HomeScreen(
    recents: List<TvApp>,
    previews: Map<String, Preview?>,
    showPreview: Boolean,
    firstFocus: FocusRequester,
    onOpenApps: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    var focusedTile by remember { mutableIntStateOf(-1) }
    var lastTile by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        ClockBlock(Modifier.padding(start = d(112), top = d(84)))

        TopBar(
            Modifier.align(Alignment.TopEnd).padding(end = d(112), top = d(100)),
            onOpenSettings = onOpenSettings,
        )

        // The preview glides along above the dock to whichever app has focus.
        val n = recents.size
        if (showPreview && n > 0) {
            val dockW = n * TILE_W + ALL_W + n * TILE_GAP
            val start = (1920f - dockW) / 2f
            val target = (start + lastTile.coerceIn(0, n - 1) * (TILE_W + TILE_GAP) + TILE_W / 2f - POP_W / 2f)
                .coerceIn(112f, 1920f - 112f - POP_W)
            val left by animateFloatAsState(target, tween(500), label = "popLeft")
            val alpha by animateFloatAsState(if (focusedTile >= 0) 1f else 0f, tween(250), label = "popAlpha")
            val app = recents[lastTile.coerceIn(0, n - 1)]
            PreviewCard(
                app = app,
                preview = previews[app.packageName],
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = d(312))
                    .offset(x = d(left))
                    .graphicsLayer { this.alpha = alpha },
            )
        }

        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = d(96)),
            horizontalArrangement = Arrangement.spacedBy(d(TILE_GAP)),
            verticalAlignment = Alignment.Bottom,
        ) {
            recents.forEachIndexed { i, app ->
                AppTile(
                    app = app,
                    modifier = if (i == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    onFocus = { has ->
                        if (has) { focusedTile = i; lastTile = i } else if (focusedTile == i) focusedTile = -1
                    },
                    onClick = { open(context, app, previews[app.packageName]) },
                )
            }
            AllAppsTile(onOpenApps)
        }
    }
}

private val SEARCHABLE = setOf(
    "com.google.android.youtube.tv",
    "com.google.android.youtube.tvmusic",
    "com.amazon.amazonvideo.livingroom",
)

private fun open(context: Context, app: TvApp, preview: Preview?) {
    val intent = preview?.intent
    if (intent != null) {
        try {
            context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Exception) { }
    }
    // Apps do not share a link to the video, so open the app's own search for the last title.
    if (preview != null && app.packageName in SEARCHABLE) {
        try {
            context.startActivity(Intent(Intent.ACTION_SEARCH)
                .setPackage(app.packageName)
                .putExtra(android.app.SearchManager.QUERY, preview.title)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Exception) { }
    }
    Apps.launch(context, app.packageName)
}

@Composable
private fun ClockBlock(modifier: Modifier) {
    val context = LocalContext.current
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            val t = System.currentTimeMillis()
            value = t
            delay(60_000 - t % 60_000 + 200)
        }
    }
    val weather by produceState<com.glass.launcher.data.WeatherInfo?>(null) {
        while (true) {
            value = withContext(Dispatchers.IO) { Weather.current() } ?: value
            delay(if (value == null) 60_000L else 30 * 60_000L)
        }
    }
    val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    val time = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now))
    val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(now))

    Column(modifier, verticalArrangement = Arrangement.spacedBy(d(10))) {
        Txt(time, 128, weight = FontWeight.Light, tracking = -4, lineHeight = 1.05f)
        Txt(date, 30, color = InkSoft)
        weather?.let { w ->
            Row(
                Modifier.padding(top = d(4)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(d(10)),
            ) {
                Icon(Glyph.Cloud, 30, InkSoft, 1.6f)
                Txt(w.text, 24, color = InkSoft)
                w.place?.let { place ->
                    Box(Modifier.width(d(14)))
                    Icon(Glyph.Pin, 26, InkSoft, 1.6f)
                    Txt(place, 24, color = InkSoft, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TopBar(modifier: Modifier, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val avatar = remember { com.glass.launcher.data.Account.avatar(context) }
    val accent = LocalAccent.current
    Glass(modifier, CircleShape, fill = accent.copy(alpha = 0.10f)) {
        Row(
            Modifier.padding(d(10)),
            horizontalArrangement = Arrangement.spacedBy(d(8)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundButton(onClick = {
                tryStart(context, Intent("android.search.action.GLOBAL_SEARCH"), Intent(Intent.ACTION_ASSIST))
            }) { Icon(Glyph.Search, 28) }
            RoundButton(onClick = {
                tryStart(context, Intent(Settings.ACTION_WIFI_SETTINGS), Intent(Settings.ACTION_SETTINGS))
            }) { Icon(Glyph.Wifi, 28) }
            RoundButton(onClick = onOpenSettings) { Icon(Glyph.Gear, 28) }
            Box(Modifier.padding(horizontal = d(4)).width(d(1)).height(d(32)).background(Color.White.copy(alpha = 0.18f)))
            RoundButton(onClick = {
                tryStart(context, Intent(Settings.ACTION_SYNC_SETTINGS), Intent(Settings.ACTION_SETTINGS))
            }) {
                Box(
                    Modifier
                        .size(d(52))
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFFFFC9A8), Color(0xFFC08BD8))))
                        .border(d(2), Color.White.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatar != null) Image(avatar, "Account", Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                    else Icon(Glyph.Person, 28, Color(0xFF1D1636))
                }
            }
        }
    }
}

fun tryStart(context: Context, vararg intents: Intent) {
    for (i in intents) {
        try {
            context.startActivity(Intent(i).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Exception) { }
    }
}

@Composable
fun RoundButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val bg by animateColorAsState(if (focused) Color.White.copy(alpha = 0.24f) else Color.Transparent, label = "rb")
    Box(
        Modifier
            .size(d(60))
            .clip(CircleShape)
            .background(bg)
            .then(if (focused) Modifier.border(d(2), Color.White.copy(alpha = 0.85f), CircleShape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun AppTile(app: TvApp, modifier: Modifier, onFocus: (Boolean) -> Unit, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccent.current
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, tween(400), label = "tileScale")
    val liftPx = with(LocalDensity.current) { d(-10).toPx() }
    val lift by animateFloatAsState(if (focused) liftPx else 0f, tween(400), label = "tileLift")
    val fill by animateColorAsState(
        if (focused) accent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.05f), tween(400), label = "tileFill")
    val shape = RoundedCornerShape(d(38))

    Glass(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale; translationY = lift }
            .size(d(TILE_W), d(170))
            .onFocusChanged { focused = it.isFocused; onFocus(it.isFocused) }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        shape = shape,
        fill = fill,
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = d(30), vertical = d(24)),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            AppIcon(app, 46)
            Txt(app.label, 32, weight = FontWeight.Medium, tracking = -0.3, maxLines = 1)
        }
    }
}

@Composable
fun AppIcon(app: TvApp, size: Number) {
    val icon = app.icon
    if (icon != null) {
        Image(icon, null, Modifier.size(d(size)).clip(RoundedCornerShape(d(size.toFloat() * 0.24f))))
    } else {
        Box(Modifier.size(d(14)).clip(CircleShape).background(LocalAccent.current))
    }
}

@Composable
private fun AllAppsTile(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccent.current
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, tween(400), label = "allScale")
    val fill by animateColorAsState(
        if (focused) accent.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.05f), tween(400), label = "allFill")
    Glass(
        Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .size(d(ALL_W))
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        shape = RoundedCornerShape(d(38)),
        fill = fill,
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(d(12))) {
            Icon(Glyph.Grid, 40, InkSoft, 1.6f)
            Txt("All apps", 22, weight = FontWeight.Medium, color = InkSoft)
        }
    }
}

@Composable
private fun PreviewCard(app: TvApp, preview: Preview?, modifier: Modifier) {
    val accent = LocalAccent.current
    val wall = LocalWall.current
    val title = preview?.title ?: app.label
    val meta = preview?.meta?.takeIf { it.isNotBlank() } ?: lastUsedText(app.lastUsed)
    val action = preview?.action ?: "Open"

    Glass(modifier.width(d(POP_W)), RoundedCornerShape(d(34)), fill = Color(0x61121430)) {
        Row(
            Modifier.padding(d(20)),
            horizontalArrangement = Arrangement.spacedBy(d(24)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(d(232), d(152))
                    .clip(RoundedCornerShape(d(22)))
                    .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), wall.mid, wall.bottom)))
                    .border(d(1), Color.White.copy(alpha = 0.14f), RoundedCornerShape(d(22))),
                contentAlignment = Alignment.Center,
            ) {
                val art = preview?.art ?: app.banner
                if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else AppIcon(app, 72)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(d(10))) {
                Txt(title, 32, weight = FontWeight.SemiBold, tracking = -0.4, lineHeight = 1.12f, maxLines = 2)
                if (meta.isNotEmpty()) Txt(meta, 21, color = InkSoft, maxLines = 1)
                preview?.progress?.let { p ->
                    Box(Modifier.fillMaxWidth().height(d(6)).clip(CircleShape).background(Color.White.copy(alpha = 0.16f))) {
                        Box(Modifier.fillMaxWidth(p).fillMaxHeight().clip(CircleShape).background(accent))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d(10))) {
                    Box(
                        Modifier.size(d(26)).border(d(2), Ink.copy(alpha = 0.85f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Txt("OK", 11, weight = FontWeight.SemiBold) }
                    Txt(action, 20, weight = FontWeight.Medium)
                }
            }
        }
    }
}

private fun lastUsedText(t: Long): String {
    if (t <= 0) return ""
    if (System.currentTimeMillis() - t < 60_000) return "Last opened just now"
    val rel = DateUtils.getRelativeTimeSpanString(t, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
    return "Last opened ${rel.toString().replaceFirstChar { it.lowercase() }}"
}
