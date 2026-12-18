# Security policy

## Reporting a vulnerability

Please **do not open a public issue**. Use GitHub's private reporting instead:
**Security → Report a vulnerability** on this repository. Include the TV or Android version, steps to reproduce,
and what an attacker could do. You will get a reply within a week.

## What the launcher can do, and how it is limited

The launcher asks for powerful access so it can replace the TV's home screen. Each piece is kept as narrow as possible:

| Access | Why | Limits |
| --- | --- | --- |
| Accessibility service | Catch the Home button; note what apps play; keep a small picture of the last screen | No window text is read. Screen pictures are skipped for copy-protected video, stay in app-private storage and can be turned off (Settings → Screen previews), which deletes them. |
| Notification listener | See apps' media sessions (title, artwork, progress) | Notifications themselves are not read or stored. |
| Usage access | Order the recent apps | Only package names and last-used times. |
| `DUMP` (granted over adb) | Read the system media report on TVs without media listeners | Only `dumpsys media_session` and `dumpsys account` are run, with fixed arguments. |
| `WRITE_SECURE_SETTINGS` (granted over adb) | Turn its own Home button service back on after Android turns it off | Only adds its own service to the enabled list; never removes others. |
| Internet | Weather, location, wallpapers | HTTPS only, system certificates only, and only these hosts: `ipapi.co`, `api.open-meteo.com`, `commons.wikimedia.org`, `upload.wikimedia.org` (see `data/Net.kt`). Every response is size-capped. |

Other protections:

- Links that other apps publish for "play next" can only open the app that published them, without URI grants.
- Artwork from other apps: local files only from the launcher's own folder; web images only over HTTPS, at most 4 MB.
- No backups of app data (`allowBackup="false"`), so saved titles and pictures do not leave the TV.
- Release builds are shrunk and obfuscated with R8. Diagnostics are written only in debug builds.
- The adb setup task is opt-in (`vonu.tvSetup=true` in `local.properties`) and never runs in CI.

## Supported versions

Only the latest commit on `main` is supported.
