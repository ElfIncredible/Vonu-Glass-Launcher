# Vonu Glass Launcher

A minimal, liquid-glass home screen for Google TV, in the Vonu "Scute Geometry" identity.

- **Home:** the time, date and local weather; a glass dock with your three most recently used apps (or four) and All apps.
- **Preview:** moving onto an app opens a glass popup above it with what it last played: the title, artwork and progress the app reports through its media session, or else the last screen it showed.
- **Theme:** dark dusk wallpapers; the glass and highlights take their tint from the wallpaper.
- **Profile:** the signed-in Google account and its picture in the top bar.
- **No ads, no recommendation rows.**

## Build

Open this folder in Android Studio. Build with **Build → Assemble Project** (not Run): after every debug build, the
`tvAfterBuild` Gradle task installs the app on the connected TV *without force-stopping it* and sets it up.
Android Studio's Run force-stops the app, and Android then switches off its accessibility service.

## First setup on a Google TV

1. On the TV: Settings → System → About, press OK on "Android TV OS build" 7 times. Then Settings → System →
   Developer options: turn on USB debugging and Wireless debugging.
2. Pair once: Android Studio → device menu → **Pair Devices Using Wi-Fi** → Pair using pairing code.
3. Build → Assemble Project. The setup task then:
   - installs the app and allows usage access, media-session access, `DUMP` and `WRITE_SECURE_SETTINGS`;
   - makes Vonu the default home app and **disables the Google TV home app** (`launcherx`), so Home always opens Vonu;
   - turns on the Home button helper (an accessibility service), keeping the TV maker's own service on;
   - saves the signed-in Google account name for the profile button. Put the account picture in
     `tv-avatar.png` (not committed) to have it copied to the TV.
4. Android 13+ only starts accessibility services of apps installed from a computer once the person turns
   them on: Settings → Accessibility → **Vonu Glass Launcher Home button** → Off, then On (if it says the setting is
   restricted: Settings → Apps → Vonu Glass Launcher → ⋮ → Allow restricted settings). This service catches what
   apps are playing and keeps the per-app screen previews.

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

## Notes

- `setup-tv.bat IP:PORT` is an older one-shot installer kept for use without Android Studio.
- The Onest font is under the SIL Open Font License (`licenses/OFL-Onest.txt`).
- Package name: `com.glass.launcher`.
