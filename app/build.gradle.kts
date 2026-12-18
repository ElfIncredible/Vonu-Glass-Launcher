import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.glass.launcher"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.glass.launcher"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
    }

    // Release signing comes from environment variables (set by the Release workflow from GitHub secrets).
    // Without them, release builds are unsigned and only debug builds can be installed.
    val releaseKeystore = System.getenv("VONU_KEYSTORE_FILE")
    signingConfigs {
        create("release") {
            if (releaseKeystore != null) {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("VONU_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("VONU_KEY_ALIAS")
                keyPassword = System.getenv("VONU_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (releaseKeystore != null) signingConfig = signingConfigs.getByName("release")
            // Shrinks and obfuscates the release build. Sign it with your own key (see CONTRIBUTING.md).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.core.ktx)
}

/* ---------- TV helpers: run from the Gradle tool window (group "glass") ---------- */

val sdkDir: String = run {
    val props = Properties()
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { props.load(it) }
    props.getProperty("sdk.dir") ?: System.getenv("ANDROID_HOME") ?: ""
}
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
fun flag(name: String): Boolean =
    (findProperty(name)?.toString() ?: localProps.getProperty(name))?.trim()?.equals("true", ignoreCase = true) == true

/** Install and set up on a connected TV after each debug build. Off unless you opt in. */
val tvSetupEnabled = flag("vonu.tvSetup")
/** Also switch off the Google TV home app so Home always opens Vonu. Off unless you opt in. */
val disableStockHome = flag("vonu.disableStockHome")

val adbPath: String = File(sdkDir, "platform-tools/adb" +
    if (System.getProperty("os.name").startsWith("Windows")) ".exe" else "").absolutePath

fun adb(vararg args: String): String {
    val p = ProcessBuilder(listOf(adbPath) + args).redirectErrorStream(true).start()
    val out = p.inputStream.bufferedReader().readText()
    p.waitFor()
    println("adb ${args.joinToString(" ")}\n$out")
    return out.trim()
}

tasks.register("setupTv") {
    group = "glass"
    description = "Installs Glass Launcher on the connected TV, allows recent-app and watch-progress access, turns on the Home button helper and opens it."
    dependsOn("installDebug")
    doLast {
        val pkg = "com.glass.launcher"
        val svc = "$pkg/$pkg.service.HomeOverrideService"
        adb("shell", "appops", "set", pkg, "GET_USAGE_STATS", "allow")
        adb("shell", "pm", "grant", pkg, "com.android.providers.tv.permission.READ_EPG_DATA")
        val cur = adb("shell", "settings", "get", "secure", "enabled_accessibility_services").lines().last().trim()
        if (!cur.contains(svc)) {
            val next = if (cur.isEmpty() || cur == "null") svc else "$cur:$svc"
            adb("shell", "settings", "put", "secure", "enabled_accessibility_services", next)
        }
        adb("shell", "settings", "put", "secure", "accessibility_enabled", "1")
        adb("shell", "am", "start", "-n", "$pkg/.MainActivity")
    }
}

tasks.register("tvScreenshot") {
    group = "glass"
    description = "Saves what the TV is showing to build/tv-screenshot.png."
    doLast {
        val out = layout.buildDirectory.file("tv-screenshot.png").get().asFile
        out.parentFile.mkdirs()
        val p = ProcessBuilder(adbPath, "exec-out", "screencap", "-p").redirectOutput(out).start()
        p.waitFor()
        println("Saved ${out.absolutePath} (${out.length()} bytes)")
    }
}

tasks.register("tvDevices") {
    group = "glass"
    description = "Lists the TVs adb can see."
    doLast { adb("devices", "-l") }
}

/* After each debug build: grant access on the TV, turn on the Home button helper, and save
   a few screenshots of the TV to build/tv-shot-N.png. Errors are logged, never fatal. */
val tvAfterBuild = tasks.register("tvAfterBuild") {
    group = "glass"
    description = "Installs the debug build on the TV without force-stopping it, then sets up Home, access and profile."
    doLast {
        val log = layout.buildDirectory.file("tv-setup.log").get().asFile
        val shots = layout.buildDirectory.get().asFile
        val apk = layout.buildDirectory.file("outputs/apk/debug/app-debug.apk").get().asFile
        val sb = StringBuilder()
        fun run(vararg args: String): String = try {
            val p = ProcessBuilder(listOf(adbPath) + args).redirectErrorStream(true).start()
            val out = p.inputStream.bufferedReader().readText()
            p.waitFor()
            sb.append("adb ${args.joinToString(" ")}\n$out\n")
            out.trim()
        } catch (e: Exception) { sb.append("adb ${args.joinToString(" ")} failed: $e\n"); "" }
        fun shot(name: String) = try {
            ProcessBuilder(adbPath, "exec-out", "screencap", "-p").redirectOutput(File(shots, name)).start().waitFor()
        } catch (_: Exception) { 0 }
        fun key(code: String) = run("shell", "input", "keyevent", code)
        val pkg = "com.glass.launcher"
        val svc = "$pkg/$pkg.service.HomeOverrideService"

        if (!run("devices").contains("\tdevice")) {
            sb.append("No TV connected: skipped install and setup.\n")
            log.parentFile.mkdirs(); log.writeText(sb.toString()); return@doLast
        }
        // A plain update keeps the app's services running (Android Studio's Run force-stops it).
        if (apk.exists()) run("install", "-r", "-d", apk.absolutePath)

        // Access: recent apps, media sessions, system media report, and self-repair of its own settings.
        run("shell", "appops", "set", pkg, "GET_USAGE_STATS", "allow")
        run("shell", "pm", "grant", pkg, "android.permission.DUMP")
        run("shell", "pm", "grant", pkg, "android.permission.WRITE_SECURE_SETTINGS")
        run("shell", "cmd notification allow_listener $pkg/$pkg.service.MediaWatcher")

        // Home button service: keep any other enabled services that are still installed, add ours.
        val installed = run("shell", "pm list packages").lines().map { it.removePrefix("package:").trim() }.toSet()
        val cur = run("shell", "settings get secure enabled_accessibility_services").lines().lastOrNull()?.trim() ?: ""
        // Keep every other service that is enabled and still installed (for example the TV maker's own).
        val factory = listOf("com.tcl.tv/com.tcl.tv.service.TvAccessibilityService")  // TV makers' own services
        val kept = (cur.split(':').map { it.trim() } + factory)
            .filter { it.isNotEmpty() && it != "null" && it != svc && it.substringBefore('/') in installed }
            .distinct()
        // Apps installed outside the Play Store need "restricted settings" allowed before their service may run.
        run("shell", "appops", "set", pkg, "ACCESS_RESTRICTED_SETTINGS", "allow")
        run("shell", "settings", "put", "secure", "enabled_accessibility_services", (kept + svc).joinToString(":"))
        run("shell", "settings", "put", "secure", "accessibility_enabled", "0")
        Thread.sleep(1_500)
        run("shell", "settings", "put", "secure", "accessibility_enabled", "1")
        run("shell", "cmd role add-role-holder android.app.role.HOME $pkg")
        // Opt-in: Google TV's home app stays switched off until "Restore stock launcher" in Vonu (then Enable).
        if (disableStockHome) run("shell", "pm disable-user --user 0 com.google.android.apps.tv.launcherx")
        run("shell", "cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME")

        // Signed-in Google account and its picture, for the profile button.
        val acct = Regex("Account \\{name=([^,]+), type=com\\.google\\}").find(
            run("shell", "dumpsys account | grep -m1 'type=com.google'"))?.groupValues?.get(1)
        if (acct != null) run("shell", "run-as $pkg sh -c 'mkdir -p files && echo $acct > files/account.txt'")
        val avatar = rootProject.file("tv-avatar.png")
        if (avatar.exists()) {
            run("push", avatar.absolutePath, "/data/local/tmp/vonu-avatar.png")
            run("shell", "run-as $pkg sh -c 'mkdir -p files && cp /data/local/tmp/vonu-avatar.png files/avatar.png'")
        }

        // Open the launcher, then test Home from another screen.
        run("shell", "am", "start", "-n", "$pkg/.MainActivity")
        Thread.sleep(6_000)
        Thread.sleep(6_000)
        run("shell", "dumpsys accessibility | grep -E 'Bound services|Enabled services|Binding services|Crashed services' | head -6")
        run("shell", "logcat -d -t 400 | grep -iE 'AccessibilityManager|accessibility.*glass|ecm|restricted' | tail -15")
        run("shell", "am", "start", "-a", "android.settings.SETTINGS")
        Thread.sleep(4_000); key("KEYCODE_HOME"); Thread.sleep(5_000); shot("tv-home.png")
        run("shell", "dumpsys activity activities | grep -E 'topResumedActivity'")

        // Opt-in (vonu.readmeShots=true): screenshots of each screen for the README, saved to build/readme-*.png.
        if (flag("vonu.readmeShots")) {
            run("shell", "am", "start", "-n", "$pkg/.MainActivity", "--es", "vonu_screen", "home")
            Thread.sleep(25_000)                                   // time for the online wallpaper to arrive
            shot("readme-home.png")
            key("KEYCODE_DPAD_RIGHT"); Thread.sleep(3_000); shot("readme-preview.png")
            key("KEYCODE_DPAD_LEFT")
            run("shell", "am", "start", "-n", "$pkg/.MainActivity", "--es", "vonu_screen", "apps")
            Thread.sleep(4_000); shot("readme-apps.png")
            run("shell", "am", "start", "-n", "$pkg/.MainActivity", "--es", "vonu_screen", "settings")
            Thread.sleep(4_000); shot("readme-settings.png")
            run("shell", "am", "start", "-n", "$pkg/.MainActivity", "--es", "vonu_screen", "home")
        }

        log.parentFile.mkdirs()
        log.writeText(sb.toString().replace(Regex("[A-Za-z0-9._%+-]+@gmail\\.com"), "<account>"))
    }
}
/** From the PC: switch Google TV's home app back on (same as Enable in the TV's Settings). */
tasks.register("restoreStockTv") {
    group = "glass"
    doLast { adb("shell", "pm enable com.google.android.apps.tv.launcherx") }
}
if (tvSetupEnabled) {
    tasks.matching { it.name == "assembleDebug" }.configureEach { finalizedBy(tvAfterBuild) }
}
