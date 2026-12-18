package com.glass.launcher.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.glass.launcher.data.Apps
import com.glass.launcher.data.Prefs
import kotlinx.coroutines.delay

@Composable
fun SettingsScreen(prefs: Prefs, tick: Int, onBack: () -> Unit, onRestore: () -> Unit) {
    val context = LocalContext.current
    var confirming by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }
    BackHandler { if (confirming) confirming = false else onBack() }

    // Re-read system state whenever the launcher comes back to the front.
    val serviceOn = remember(tick) { Prefs.homeServiceEnabled(context) }
    val usageOn = remember(tick) { Apps.hasUsageAccess(context) }
    val listingsOn = remember(tick) { Apps.canReadTvListings(context) }
    val playingOn = remember(tick) {
        (android.provider.Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: "")
            .contains(context.packageName + "/")
    }
    val isDefault = prefs.overrideHome && serviceOn
    val account by androidx.compose.runtime.produceState<String?>(null, tick) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.glass.launcher.data.Account.googleName(context)
        }
    }
    val first = remember { FocusRequester() }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Glass(Modifier.width(d(1180)).padding(vertical = d(64)), RoundedCornerShape(d(48)), fill = Color(0x8C101228)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = d(56), vertical = d(52)),
                verticalArrangement = Arrangement.spacedBy(d(14)),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = d(22)),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(d(18))) {
                        VonuMark(64)
                        Column {
                            Txt("Vonu Glass Launcher", 20, color = InkSoft, weight = FontWeight.Medium)
                            Txt("Settings", 54, weight = FontWeight.Medium, tracking = -1.5, lineHeight = 1.05f)
                        }
                    }
                    Pill("Home", onClick = onBack, leading = { Icon(Glyph.Back, 22, weight = 2f) })
                }

                Row1(
                    "Use as default home screen",
                    when {
                        !serviceOn && prefs.overrideHome -> "Needs Home button access. Press OK to turn it on in Accessibility."
                        else -> "Opens when you press Home on the remote. On by default."
                    },
                    Modifier.focusRequester(first),
                    trailing = { Toggle(isDefault) },
                ) {
                    when {
                        isDefault -> confirming = true
                        !serviceOn -> {
                            prefs.setOverride(true); restored = false
                            tryStart(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        else -> { prefs.setOverride(true); restored = false }
                    }
                }
                Row1("Colors from wallpaper", "Tints the glass and highlights to match your wallpaper",
                    trailing = { Toggle(prefs.colorsFromWallpaper) }) { prefs.setColors(!prefs.colorsFromWallpaper) }
                Row1("Preview above the selected app", "Shows what you last watched, or what plays next",
                    trailing = { Toggle(prefs.showPreview) }) { prefs.setPreview(!prefs.showPreview) }
                Row1("Screen previews", "Keeps a small picture of each app's last screen, on this TV only. Off deletes them.",
                    trailing = { Toggle(prefs.screenPreviews) }) { prefs.changeScreenPreviews(!prefs.screenPreviews) }
                Row1("Recent apps on home", "Most recently used first. Press OK to change.",
                    trailing = { Txt("${prefs.recentCount}", 26, weight = FontWeight.Medium) }) { prefs.cycleRecentCount() }
                Row1("Wallpaper",
                    if (prefs.onlineWallpapers) "Photos from Wikimedia Commons, a new one every 20 minutes. Press OK for the built-in ones."
                    else Walls[prefs.wallpaperIndex % Walls.size].name + ". Press OK for the next one.",
                    trailing = { Icon(Glyph.Chevron, 28, weight = 2f) }) { prefs.nextWallpaper(Walls.size) }
                Row1(
                    "App access",
                    "Recent apps: " + (if (usageOn) "allowed" else "not allowed") +
                        ". What's playing: " + (if (playingOn) "allowed" else "not allowed") +
                        ". TV listings: " + (if (listingsOn) "allowed" else "not allowed") + ".",
                    trailing = { Icon(Glyph.Chevron, 28, weight = 2f) },
                ) {
                    if (!usageOn) tryStart(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    else tryStart(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)))
                }
                Row1("Google account", account ?: "Signed-in account and profile",
                    trailing = { Icon(Glyph.Chevron, 28, weight = 2f) }) {
                    tryStart(context, Intent(Settings.ACTION_SYNC_SETTINGS), Intent(Settings.ACTION_SETTINGS))
                }
                Row1("Android TV settings", "Network, display, sound and accounts",
                    trailing = { Icon(Glyph.Chevron, 28, weight = 2f) }) {
                    tryStart(context, Intent(Settings.ACTION_SETTINGS))
                }

                Box(Modifier.fillMaxWidth().padding(vertical = d(10)).height(d(1)).background(Color.White.copy(alpha = 0.14f)))

                Row(
                    Modifier.fillMaxWidth().padding(horizontal = d(28), vertical = d(8)),
                    horizontalArrangement = Arrangement.spacedBy(d(32)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(d(6))) {
                        Txt("Restore stock launcher", 28, weight = FontWeight.Medium)
                        Txt("Brings back the Google TV home screen. It opens Google TV home's app page: press Enable there, then Home opens Google TV. Vonu stays installed.",
                            20, color = InkSoft, lineHeight = 1.35f)
                    }
                    Pill("Restore stock launcher", warm = true, onClick = { confirming = true })
                }
            }
        }

        if (confirming) {
            ConfirmRestore(
                onRestore = { confirming = false; restored = true; onRestore() },
                onCancel = { confirming = false },
            )
        }
        if (restored && !confirming) {
            Glass(Modifier.align(Alignment.BottomCenter).padding(bottom = d(72)), CircleShape, fill = Color(0xB3161832)) {
                Txt("Press Enable on the Google TV home page, then press Home.", 22,
                    Modifier.padding(horizontal = d(32), vertical = d(20)))
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(80)
        try { first.requestFocus() } catch (_: Exception) { }
    }
}

@Composable
private fun Row1(
    label: String,
    hint: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val accent = LocalAccent.current
    val bg by animateColorAsState(if (focused) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f), label = "row")
    val shape = RoundedCornerShape(d(26))
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .then(if (focused) Modifier.border(d(1.5f), Color.White.copy(alpha = 0.5f), shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = d(28), vertical = d(18)),
        horizontalArrangement = Arrangement.spacedBy(d(24)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(d(6))) {
            Txt(label, 28, weight = FontWeight.Medium)
            Txt(hint, 20, color = InkSoft)
        }
        trailing()
    }
}

@Composable
private fun Toggle(on: Boolean) {
    val accent = LocalAccent.current
    val track by animateColorAsState(if (on) accent else Color.White.copy(alpha = 0.2f), label = "track")
    val knob by animateDpAsState(if (on) d(34) else d(0), label = "knob")
    Box(Modifier.size(d(76), d(42)).clip(CircleShape).background(track).padding(d(4))) {
        Box(Modifier.offset(x = knob).size(d(34)).clip(CircleShape).background(Color.White))
    }
}

@Composable
private fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    warm: Boolean = false,
    primary: Boolean = false,
    leading: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val bg = when {
        primary -> if (focused) Color(0xFFFFE6DD) else Color(0xFFFFD9CC)
        warm -> if (focused) Color(0x47FF8C6E) else Color(0x24FF8C6E)
        else -> if (focused) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.10f)
    }
    val fg = when { primary -> Color(0xFF2A1212); warm -> Color(0xFFFFD9CC); else -> Ink }
    Row(
        modifier
            .clip(CircleShape)
            .background(bg)
            .then(
                when {
                    focused -> Modifier.border(d(3), Color.White, CircleShape)
                    warm -> Modifier.border(d(1), Color(0xB3FFBEAA), CircleShape)
                    else -> Modifier
                }
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = d(30), vertical = d(16)),
        horizontalArrangement = Arrangement.spacedBy(d(10)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Txt(text, 22, weight = FontWeight.SemiBold, color = fg)
    }
}

@Composable
private fun ConfirmRestore(onRestore: () -> Unit, onCancel: () -> Unit) {
    val keep = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(Color(0x99050610)), contentAlignment = Alignment.Center) {
        Glass(Modifier.width(d(780)), RoundedCornerShape(d(40)), fill = Color(0xB3161832)) {
            Column(Modifier.padding(d(48)), verticalArrangement = Arrangement.spacedBy(d(20))) {
                Txt("Restore the stock launcher?", 40, weight = FontWeight.SemiBold, tracking = -0.8)
                Txt("Next, the Google TV home app's page opens in Settings. Press Enable there, and Home will open Google TV again, with its ads and recommendations. Vonu stays installed in your apps.",
                    24, color = InkSoft, lineHeight = 1.45f)
                Row(Modifier.padding(top = d(16)), horizontalArrangement = Arrangement.spacedBy(d(16))) {
                    Pill("Restore stock launcher", primary = true, onClick = onRestore)
                    Pill("Keep this launcher", Modifier.focusRequester(keep), onClick = onCancel)
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay(60)
        try { keep.requestFocus() } catch (_: Exception) { }
    }
}
