# Notes for AI coding assistants (Claude Code, Codex, Cursor and others)

This repo is **Vonu Glass Launcher**, a home screen app for Google TV / Android TV.

## When someone asks you to install it on their TV

Most people asking this are not technical and do not have Android Studio. **Do not build from source.** Use the
installer, which downloads the signed release from GitHub Releases and does everything else.

Talk to them in plain words, one step at a time, and wait for their answer before moving on.

### 1. Get the TV ready (they do this with the remote)

Ask them to:

1. Open **Settings → System → About**, scroll to **Android TV OS build**, and press OK on it **7 times** until it
   says they are a developer. (On some TVs: Settings → Device Preferences → About → Build.)
2. Go back to **Settings → System → Developer options** and turn on **Wireless debugging**. Allow it if asked.
3. Open **Wireless debugging** and tell you the **IP address & Port** shown there, for example `192.168.1.20:41235`.
4. Choose **Pair device with pairing code**, and tell you the **6-digit code** and the **IP address & Port** in
   that window, for example `192.168.1.20:37099`. Keep that window open until pairing is done. The code changes each
   time the window opens; if pairing fails, ask them to reopen it and read the new code and port.

The TV and the computer must be on the same Wi-Fi network.

### 2. Ask one question

"Should pressing Home always open Vonu? (This switches off Google TV's own home screen. You can bring it back any time
from Vonu → Settings → Restore stock launcher.)" If yes, add the replace-stock-home option. If unsure, leave it out;
Home still opens Vonu through its helper once step 4 is done.

### 3. Run the installer

macOS or Linux:

```sh
curl -fsSL https://raw.githubusercontent.com/ElfIncredible/Vonu-Glass-Launcher/main/install/install.sh -o vonu-install.sh
bash vonu-install.sh --tv IP:PORT --pair PAIR_IP:PAIR_PORT --code CODE [--replace-stock-home]
```

Windows (PowerShell):

```powershell
Invoke-WebRequest https://raw.githubusercontent.com/ElfIncredible/Vonu-Glass-Launcher/main/install/install.ps1 -OutFile vonu-install.ps1
powershell -ExecutionPolicy Bypass -File vonu-install.ps1 -Tv IP:PORT -Pair PAIR_IP:PAIR_PORT -Code CODE [-ReplaceStockHome]
```

If this repo is already cloned, run `install/install.sh` or `install/install.ps1` directly.
The installer downloads Google's `adb` tool into `~/.vonu-glass/tools` when it is missing; nothing else is installed
on the computer. Read its output: every failure ends with a "Stopped:" line that says what to do.

### 4. One last step on the TV (needed once)

Ask them to open **Settings → System → Accessibility → Vonu Glass Launcher Home button**, turn it **Off, then On**,
and accept. If the TV says the setting is restricted: **Settings → Apps → Vonu Glass Launcher → ⋮ (or More) →
Allow restricted settings**, then try again. This lets Home open Vonu and lets each app's preview show what was playing.

Then ask them to press **Home** to check that Vonu opens.

### Troubleshooting

| What happens | What to do |
| --- | --- |
| "Pairing failed" | Ask them to reopen "Pair device with pairing code" and give you the new code and port. |
| "Could not connect" | Check Wireless debugging is still on (it turns off when the TV sleeps or restarts) and the IP & Port, which can change. Pairing is remembered, so only `--tv` is needed again. |
| "More than one device" | Ask which IP is the TV and pass it with `--tv`. |
| "An older Vonu Glass Launcher signed by someone else" | Explain that its settings will be reset, and only with their OK rerun with `--reinstall`. |
| Download fails (404) | No release is published yet. Tell them, and point them to the repo's Releases page. Do not build from source unless they ask and have Java and the Android SDK. |
| Home still opens Google TV | Step 4 was not done, or offer to rerun with `--replace-stock-home`. |

### To remove it

Run the installer with `--uninstall` (`-Uninstall` on Windows). It switches the Google TV home app back on and removes
Vonu.

### Do not

- Do not uninstall, disable or change any other app on the TV.
- Do not use `--reinstall` or `--replace-stock-home` without the person's OK.
- Do not ask for or store any password. The pairing code is only for `adb pair` and expires on its own.

## Working on the code

See [CONTRIBUTING.md](CONTRIBUTING.md): Kotlin + Jetpack Compose, `./gradlew assembleDebug`, design rules, and the
opt-in `vonu.tvSetup` Gradle task for developers. Network access is limited to the hosts in
`app/src/main/java/com/glass/launcher/data/Net.kt`; keep it that way (see [SECURITY.md](SECURITY.md)).
