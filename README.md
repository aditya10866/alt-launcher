# Quiet

A minimalist, distraction-free Android launcher that enforces the rules you set for yourself.

- **Text-only home screen:** clock, date and up to 7 apps. No icons, badges or app drawer.
- **Search instead of browsing:** nothing is listed until you type, so you only open what you came for.
- **Rules for each app:**
  - **blocked:** never opens (Instagram, Threads and TikTok by default)
  - **pause first:** a 10-second wait and "why are you opening this?" before it launches (YouTube by default)
  - **allowed:** opens normally
- **Guard:** an accessibility service enforces the rules wherever an app is opened from (notifications, recent apps, links, other launchers). It only reads *which* app is on screen, never what is in it.

## Install

1. Get the APK: download `quiet-launcher-debug` from the latest run on the **Actions** tab, or build it yourself (below).
2. Copy it to your phone and install it (allow installs from your file manager when asked).
3. Open **Quiet** and tap the red line under the clock to:
   - **Set it as your home screen** (Settings → Default apps → Home app).
   - **Turn on the guard** (Settings → Accessibility → Quiet guard).

> **Android 13+:** sideloaded apps can't turn on accessibility until you allow it.
> If the guard toggle is greyed out: Settings → Apps → Quiet → ⋮ (top right) → **Allow restricted settings**, then try again.

## Use

| Do this | To |
|---|---|
| Tap **search** or swipe up | find an app |
| Long-press a search result | pin it to home |
| Long-press an app on home | unpin it |
| Long-press the **clock** | open settings and change app rules |

## Tailor it

Personal defaults live in [`Defaults.kt`](app/src/main/java/app/quiet/launcher/Defaults.kt): starting rules, home apps, pause length. Edit it and push; the build on GitHub produces a new APK.

## Build locally

Requires JDK 17+ and the Android SDK (platform 35).

```sh
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## Roadmap

- **v1:** launcher, search, rules (blocked / pause first / allowed), guard ← *now*
- **v2:** daily time limits and time windows (e.g. YouTube 30 min/day, only 7–9 pm), remaining time on home
- **v3:** stricter rules apply right away, looser ones wait 24 hours; emergency unlock; uninstall protection; guard locks the settings pages used to bypass it
- **v4:** blocking websites in every browser (local VPN), notification filtering, grayscale, optional device-owner "hard mode"
