# Contributing to Vonu Glass Launcher

Thanks for helping. Bug reports, ideas, design tweaks and code are all welcome.

## Ways to help

- **Report a bug** or **suggest a feature** with the issue forms. Say which TV or box you use and its Android version:
  launchers behave differently from one maker to the next.
- **Pick an issue** labelled `good first issue` or `help wanted`, and comment that you are on it.
- **Test on your TV** and report what the preview shows for your apps. Every app reports a different amount.

## Build it

1. Install Android Studio (with JDK 17 or newer) and clone the repo.
2. Open the folder in Android Studio and let Gradle sync.
3. Build → Assemble Project, or `./gradlew assembleDebug`.

You can try it without a TV on an **Android TV emulator** (Device Manager → TV → any 1080p image).

### Optional: install and set up a real TV from Gradle

The `tvAfterBuild` task installs the debug build on a TV paired over adb and sets it up (access, Home button helper,
default home app). It is **off by default**. To turn it on, add to `local.properties` (never committed):

```properties
vonu.tvSetup=true
# Also switch off the Google TV home app so Home always opens Vonu (undo: Settings > Restore stock launcher):
vonu.disableStockHome=true
```

Use **Build → Assemble Project** rather than Run with this on: Run force-stops the app, and Android then turns its
accessibility service off.

## How changes get in

`main` is protected: nobody pushes to it directly, and it cannot be deleted or rewritten. Every change goes through a
pull request from your fork, must pass the **build** check, and needs a review from the maintainer
([CODEOWNERS](.github/CODEOWNERS)) before it is merged. Release tags (`v*`) can only be created by the maintainer
and the release workflow.

## Making a change

1. Fork the repo and create a branch from `main` (`fix/preview-crash`, `feature/clock-styles`).
2. Keep the change focused. One fix or feature per pull request.
3. Follow the existing style: Kotlin official style, 4-space indent, Compose for all UI, no new libraries
   without a reason in the pull request.
4. Sizes in the UI use the 1920 × 1080 design grid (`d()` for sizes, `s()` for text); keep the 112 px safe margins.
5. Build `assembleDebug` and `assembleRelease` locally. CI runs both on every pull request.
6. Open a pull request and fill in the template. Add a screenshot or photo of the TV for visual changes.

## Design rules

- Dark, quiet and glassy: glass only where something floats over the wallpaper; one accent taken from the wallpaper.
- Readable from a sofa: text at least 20 px on the 1080p grid, strong contrast on glass.
- Everything works with a remote: every control is focusable and shows clear focus.

## Privacy and security

- The launcher only talks to the hosts listed in `data/Net.kt`, over HTTPS. Adding a host needs a reason in the PR.
- What apps play and their screen pictures stay on the TV, in the app's private storage. Never send them anywhere.
- Report security problems privately: see [SECURITY.md](SECURITY.md).
- Maintainers: publishing a release is described in [RELEASING.md](RELEASING.md).

## Code of conduct

Be kind and constructive. See [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).

By contributing, you agree that your contribution is licensed under the [MIT License](LICENSE).
