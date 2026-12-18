# Vonu Glass Launcher

[![Build](https://github.com/ElfIncredible/Vonu-Glass-Launcher/actions/workflows/android.yml/badge.svg)](https://github.com/ElfIncredible/Vonu-Glass-Launcher/actions/workflows/android.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

A minimal, liquid-glass home screen for Google TV, in the Vonu "Scute Geometry" identity. No ads, no recommendation rows.

![Home screen](docs/screenshots/home.jpg)

- **Home:** the time, date, weather and your city; a glass dock with the three apps you used last (or four) and All apps.
- **Preview:** moving onto an app opens a glass popup above it with what it last played: title, artwork and progress
  as the app reports them, or else the last screen it showed.
- **Wallpapers:** random featured photos from Wikimedia Commons, a new one every 20 minutes, each credited in small
  type in the corner. The glass and highlights take their tint from the photo. Four built-in wallpapers for offline use.
- **Profile:** the signed-in Google account and its picture in the top bar.
- **Your undo:** Settings → Restore stock launcher brings back the Google TV home screen.

| Preview of what an app last played | All apps | Settings |
| --- | --- | --- |
| ![Preview](docs/screenshots/preview.jpg) | ![All apps](docs/screenshots/apps.jpg) | ![Settings](docs/screenshots/settings.jpg) |

<sub>Screenshots from a TCL Google TV. The account picture, location and video details are blurred.
Wallpaper: photo by MichaelMaggs, CC BY-SA 3.0, via Wikimedia Commons.</sub>

## Install with a prompt (no Android Studio needed)

If you use **Claude Code** (or another AI coding assistant), just say:

> Install Vonu Glass Launcher on my TV: https://github.com/ElfIncredible/Vonu-Glass-Launcher

It reads [CLAUDE.md](CLAUDE.md), tells you what to press on the TV, and runs the installer for you. In a clone of this
repo you can also type `/install-on-tv`.

## Install it yourself

1. **On the TV:** Settings → System → About → press OK on **Android TV OS build** 7 times. Then Settings → System →
   Developer options → turn on **Wireless debugging** and open it. Note the **IP address & Port**, then choose
   **Pair device with pairing code** and note that code and its IP address & Port.
2. **On your computer** (same Wi-Fi), download the installer for your system from the [install](install) folder and run it:

   - **Windows** (PowerShell): `powershell -ExecutionPolicy Bypass -File install.ps1 -Tv IP:PORT -Pair PAIR_IP:PAIR_PORT -Code CODE`
   - **Mac or Linux** (Terminal): `bash install.sh --tv IP:PORT --pair PAIR_IP:PAIR_PORT --code CODE`

   Add `-ReplaceStockHome` / `--replace-stock-home` to make Home always open Vonu. The installer gets Google's adb
   tool if needed, downloads the latest signed release, checks its checksum, installs it and sets it up.
3. **Once, on the TV:** Settings → System → Accessibility → **Vonu Glass Launcher Home button** → Off, then On.

To remove it: run the installer with `-Uninstall` / `--uninstall`.

## Build

Open this folder in Android Studio (JDK 17+) and build with **Build → Assemble Project**, or run
`./gradlew assembleDebug`. CI builds debug and release on every push and pull request.

## Install a development build on a Google TV

1. On the TV: Settings → System → About, press OK on "Android TV OS build" 7 times. Then Settings → System →
   Developer options: turn on USB debugging and Wireless debugging.
2. Pair once: Android Studio → device menu → **Pair Devices Using Wi-Fi** → Pair using pairing code.
3. Opt in to the setup task in `local.properties` (never committed):

   ```properties
   vonu.tvSetup=true              # install and set up after every debug build
   vonu.disableStockHome=true     # optional: switch off the Google TV home app so Home always opens Vonu
   ```

4. Build → Assemble Project (not Run: Run force-stops the app, and Android then turns its accessibility service off).
   The setup task installs the app; allows usage access, media-session access, `DUMP` and `WRITE_SECURE_SETTINGS`;
   makes Vonu the default home app; and turns on its Home button helper. Put the account picture in `tv-avatar.png`
   (not committed) to have it copied to the TV.
5. Android 13+ only starts accessibility services of apps installed from a computer once you turn them on:
   Settings → Accessibility → **Vonu Glass Launcher Home button** → Off, then On (if it says the setting is restricted:
   Settings → Apps → Vonu Glass Launcher → ⋮ → Allow restricted settings).

## Bring back the Google TV home screen

In Vonu: Settings → **Restore stock launcher**. It opens Google TV home's app page in Settings; press **Enable**,
then Home opens Google TV again. From a PC: run the `restoreStockTv` Gradle task (`adb shell pm enable
com.google.android.apps.tv.launcherx`).

## What the preview can show

| Source | Gives | Apps |
| --- | --- | --- |
| Media session (live listener, or the system media report) | title, subtitle, artwork, progress | Spotify; YouTube and others while playing |
| Android TV Watch Next and channels | title, artwork, progress | apps that publish to them (empty on Google TV) |
| Screen snapshot every 8 s while the app is in front | last screen shown | every app; copy-protected video is skipped |

Netflix on Google TV reports nothing: its session has no metadata, it publishes no Watch Next rows, and its player
exposes no text. Its popup shows the Netflix banner and when it was last opened.

## Contributing

Issues and pull requests are welcome: see [CONTRIBUTING.md](CONTRIBUTING.md). Please report security problems
privately ([SECURITY.md](SECURITY.md)).

## Notes

- `setup-tv.bat IP:PORT` is an older one-shot installer kept for use without Android Studio.
- The Onest font is under the SIL Open Font License (`licenses/OFL-Onest.txt`).
- Package name: `com.glass.launcher`.
- Licensed under the [MIT License](LICENSE). Wallpaper photos keep their own licences, shown with each photo.
