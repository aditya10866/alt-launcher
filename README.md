# Quiet

A minimalist, distraction-free Android launcher that enforces the rules you set for yourself, helps you focus and study, and has a calm AI assistant built in.

## What it does

**A quiet home screen**
- Clock, date, today's one thing, and up to 7 apps as plain text. By default: no icons, badges or app drawer.
- Search instead of browsing: nothing is listed until you type. If no app matches, ask the assistant instead.

**Make it yours** (long-press the clock → look). Changes apply straight away.
- **Skins:** night, graphite, dusk, forest, ember, rose, terminal, paper, sand, e-ink, and wallpaper colours (Android 12+).
- **Fonts and size:** sans, serif, mono, condensed, light; four text sizes; lowercase, As Named or CAPS.
- **Home layout:** big, small, hidden or "twenty past nine" clock; left or centred; app size; apps in the middle or near the bottom; grey or colour icons.
- **Optional extras:** greeting, a bar showing how much of your waking day is left, stat tiles (focus today, cards due, YouTube left, battery), the bottom row, a full app list in search, your wallpaper behind a veil.
- **Starting points:** bare, quiet (the default), centred, full.
- Quiet lines under the date: YouTube time left, focus timer, cards due, next alarm, held notifications.

**Rules for each app** (long-press the clock → tap an app)
- **blocked:** never opens (Instagram, Threads, TikTok by default)
- **limited:** a daily allowance, a cap per visit, set hours, plus the pause screen (YouTube: 30 min a day, 15 at a time, 18:00–22:00)
- **pause first:** 10-second wait and "why are you opening this?"
- **allowed:** opens normally
- **Easy to tighten, slow to loosen:** stricter rules apply now. Looser ones (more time, unblocking, shorter bedtime) wait 24 hours.
- **Websites follow their app's rule** in Chrome, Samsung Internet, Firefox, Edge, Brave and Opera.
- **New apps** can't be opened for 24 hours after install.

**Hard to get around**
- The guard protects the screens that could switch Quiet off (its accessibility page, App info, uninstall, device admin, home app picker). Getting past them takes a 60-second wait and a typed sentence, and unlocks settings for 10 minutes.
- **Uninstall protection** via device admin (no admin powers requested).
- **Emergency unlock** from the block screen: 5 minutes, 3 times a week, all logged.

**Focus and study**
- **Focus (pomodoro):** 25-minute rounds, 5-minute breaks, a long break every 4. Only home apps open while focusing. Time is logged per subject.
- **Study cards:** decks with spaced repetition. Write cards yourself, or paste notes / name a topic and the assistant writes them.
- **Today's one thing:** tap the date (or answer after your alarm) to set it.

**Calm**
- **Bedtime:** only home apps, calls and the clock between set hours, optionally in grayscale.
- **Hold notifications:** notifications from apps not on your home screen wait quietly as one line on home, with digests at 12:00 and 18:00. Calls, alarms, ongoing and one-time-code notifications always come through.
- **Weekly reflection:** time on limited apps, focus per subject, blocks, pause outcomes, unlocks and the reasons you typed.

**Smart alarms**
- Gentle start (volume rises over a minute), math problems to dismiss, a single snooze, and a "still up?" check 3 minutes later that rings again if you don't answer.
- Sleep-cycle hints: when to fall asleep to wake between cycles.
- After dismissing: "what's the one thing that matters today?"

**Assistant** (long-press the clock → assistant)
- Switch between **Gemini**, **Claude**, or any **OpenAI-compatible** service (OpenAI, OpenRouter, Groq, a local server). Bring your own API key.
- Brief, calm answers, at most a few turns per conversation, nothing saved.
- Knows your day: time, today's one thing, focus, minutes left on limited apps, cards due.
- Optional honest one-liner on the pause screen ("ask quiet").
- Writes study cards from your notes.

## Install

On your phone, open this link and install:

**https://github.com/aditya10866/alt-launcher/releases/latest/download/quiet.apk**

Then open **Quiet** and tap the red line under the clock to set it as your home screen and turn on the guard.

> **Android 13+:** sideloaded apps can't use accessibility or notification access until you allow it.
> If a switch is greyed out: Settings → Apps → Quiet → ⋮ (top right) → **Allow restricted settings**, then try again.

## Update

Long-press the clock → **updates** → tap to check, tap again to install. Every push to `main` builds, tests and publishes a signed release.

## One-time extras

**Grayscale at bedtime** needs one permission that only a computer can grant. With the phone plugged in and USB debugging on (Settings → About phone → tap Build number 7 times → Developer options → USB debugging):

```sh
adb shell pm grant app.quiet.launcher android.permission.WRITE_SECURE_SETTINGS
```

**AI keys:** get one from [Google AI Studio](https://aistudio.google.com) (Gemini, has a free tier), the [Anthropic Console](https://console.anthropic.com) (Claude) or your OpenAI-compatible provider, then paste it in settings → assistant. Keys stay on the phone and are only sent to that provider.

## Use

| Do this | To |
|---|---|
| Tap **search** or swipe up | find an app, or ask the assistant |
| Tap **study** / **focus** | review cards / start a focus round |
| Tap the **date** | set today's one thing |
| Long-press a search result | pin it to home |
| Long-press an app on home | unpin it |
| Long-press the **clock** (or empty space) | settings: look, rules, assistant, alarms, bedtime, notifications, updates |

## Privacy

Everything stays on the phone except what you send to your chosen AI provider (your question plus a one-paragraph summary of your day) and update checks to GitHub. The guard only reads screen text in Settings pages about Quiet and in browsers' address bars. Nothing is logged remotely.

## Tailor it

Personal defaults live in [`Defaults.kt`](app/src/main/java/app/quiet/launcher/Defaults.kt): starting rules, YouTube limits, websites, home apps, pause and unlock timings, focus lengths, bedtime, digest hours. Rules set on the phone override them.

## Build locally

Requires JDK 21 and the Android SDK (platform 35).

```sh
./gradlew testReleaseUnitTest assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

Release builds are signed with the key in `keystore.properties` (not committed). GitHub Actions uses the `QUIET_KEYSTORE_BASE64` and `QUIET_KEYSTORE_PASSWORD` secrets. Keep a backup of the keystore: if it's lost, the next update needs an uninstall and reinstall.

## Versions

- **v1:** launcher, search, rules, guard
- **v2:** time limits, slow-to-loosen rules, one-tap updates
- **v3:** protected settings, uninstall protection, website rules, emergency unlock, weekly reflection
- **v4:** focus (pomodoro), bedtime, held notifications, new-app hold
- **v5:** assistant (Gemini / Claude / OpenAI-compatible), study cards, smart alarms, today's one thing
- **v6:** look: skins, fonts, layouts, icons, stat tiles, day bar, wallpaper
