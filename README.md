# Quiet

A minimalist, distraction-free Android launcher that enforces the rules you set for yourself.

- **Text-only home screen:** clock, date and up to 7 apps. No icons, badges or app drawer.
- **Search instead of browsing:** nothing is listed until you type, so you only open what you came for.
- **Rules for each app:**
  - **blocked:** never opens (Instagram, Threads and TikTok by default)
  - **limited:** a daily allowance, a cap per visit and set hours, plus the pause screen (YouTube by default: 30 min a day, 15 min at a time, 18:00–22:00)
  - **pause first:** a 10-second wait and "why are you opening this?" before it launches
  - **allowed:** opens normally
- **Easy to tighten, slow to loosen:** stricter rules apply right away. Looser ones (more time, unblocking) only start 24 hours later.
- **Guard:** an accessibility service enforces the rules wherever an app is opened from (notifications, recent apps, links, other launchers), times limited apps and closes them when time runs out. It only reads *which* app is on screen, never what is in it.
- **One-tap updates** from this repo's GitHub releases.

## Install

On your phone, open this link and install the APK:

**https://github.com/aditya10866/alt-launcher/releases/latest/download/quiet.apk**

Then open **Quiet** and tap the red line under the clock to:
- **Set it as your home screen** (Settings → Default apps → Home app).
- **Turn on the guard** (Settings → Accessibility → Quiet guard).

> **Android 13+:** sideloaded apps can't turn on accessibility until you allow it.
> If the guard toggle is greyed out: Settings → Apps → Quiet → ⋮ (top right) → **Allow restricted settings**, then try again.

## Update

Long-press the clock → **updates** → tap to check, then tap again to install. The first time, Android asks you to allow Quiet to install apps.

Every push to `main` builds a signed APK and publishes it as a new release, so updates appear in the app a few minutes after a push.

## Use

| Do this | To |
|---|---|
| Tap **search** or swipe up | find an app |
| Long-press a search result | pin it to home |
| Long-press an app on home | unpin it |
| Long-press the **clock** | settings: app rules, updates |

## Tailor it

Personal defaults live in [`Defaults.kt`](app/src/main/java/app/quiet/launcher/Defaults.kt): starting rules, YouTube limits, home apps, pause length, the 24-hour delay. Rules you set on the phone override them.

## Build locally

Requires JDK 17+ and the Android SDK (platform 35).

```sh
./gradlew assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Release builds are signed with the key in `keystore.properties` (not committed). Without it they fall back to the debug key, which can't update a phone that has the GitHub release installed.

### Signing for GitHub releases

The workflow needs two repository secrets (Settings → Secrets and variables → Actions):

- `QUIET_KEYSTORE_BASE64`: the keystore file, base64-encoded
- `QUIET_KEYSTORE_PASSWORD`: its password (also the key password; alias `quiet`)

Keep a backup of the keystore. If it's lost, the next update needs an uninstall and reinstall.

## Roadmap

- **v1:** launcher, search, rules, guard
- **v2:** time limits, session caps, set hours, slow-to-loosen rules, one-tap updates ← *now*
- **v3:** emergency unlock, uninstall protection, guard locks the settings pages used to bypass it
- **v4:** blocking websites in every browser (local VPN), notification bundling, grayscale, focus sessions, weekly report
