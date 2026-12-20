package app.quiet.launcher

/**
 * Your personal settings. Edit this file to tailor the launcher, then push.
 * Rules you change on the phone override [policies].
 */
object Defaults {

    /** Starting rules. Anything not listed is allowed. */
    val policies: Map<String, Policy> = mapOf(
        "com.instagram.android" to Policy(Rule.BLOCKED),      // Instagram
        "com.instagram.lite" to Policy(Rule.BLOCKED),         // Instagram Lite
        "com.instagram.barcelona" to Policy(Rule.BLOCKED),    // Threads
        "com.zhiliaoapp.musically" to Policy(Rule.BLOCKED),   // TikTok
        "com.ss.android.ugc.trill" to Policy(Rule.BLOCKED),   // TikTok (some regions)
        "com.google.android.youtube" to Policy(               // YouTube
            rule = Rule.LIMITED,
            dailyMinutes = 30,
            sessionMinutes = 15,
            windowStart = 18,
            windowEnd = 22,
        ),
    )

    /** Apps pinned to the home screen on first run (missing ones are skipped). */
    val favorites: List<String> = listOf(
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.google.android.apps.maps",
        "com.google.android.GoogleCamera",
        "com.sec.android.app.camera",
    )

    /** Most apps allowed on the home screen. Fewer choices, fewer distractions. */
    const val MAX_FAVORITES = 7

    /** How long the pause screen makes you wait before an app opens. */
    const val PAUSE_SECONDS = 10

    /** After you get through the pause screen, the app opens freely for this long. */
    const val APPROVAL_MINUTES = 5

    /** A looser rule (more time, unblocking) only starts after this many hours. */
    const val LOOSEN_DELAY_HOURS = 24

    /** Leaving a limited app for less than this keeps the same session going. */
    const val SESSION_GAP_MINUTES = 2

    /** After a session runs out, the app stays closed for this long. */
    const val SESSION_COOLDOWN_MINUTES = 30

    /** Websites that follow an app's rule in browsers (blocked app = blocked site). */
    val sites: Map<String, String> = mapOf(
        "instagram.com" to "com.instagram.android",
        "threads.net" to "com.instagram.barcelona",
        "threads.com" to "com.instagram.barcelona",
        "tiktok.com" to "com.zhiliaoapp.musically",
        "youtube.com" to "com.google.android.youtube",
        "youtu.be" to "com.google.android.youtube",
    )

    /** Getting past a protected settings screen: wait, type, then a short window. */
    const val SETTINGS_UNLOCK_WAIT_SECONDS = 60
    const val SETTINGS_UNLOCK_MINUTES = 10
    const val SETTINGS_UNLOCK_PHRASE = "i am choosing to turn off my limits"

    /** Emergency unlock from the block screen. */
    const val EMERGENCY_WAIT_SECONDS = 30
    const val EMERGENCY_MINUTES = 5
    const val EMERGENCY_PER_WEEK = 3
    const val EMERGENCY_PHRASE = "i really need this right now"

    /** How often the weekly reflection appears on the home screen. */
    const val REFLECTION_EVERY_DAYS = 7

    /** Always open, even during focus and bedtime: calls, clock, settings. */
    val alwaysAllowed: Set<String> = setOf(
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.dialer",
        "com.android.phone",
        "com.google.android.deskclock",
        "com.sec.android.app.clockpackage",
        "com.android.deskclock",
        "com.android.settings",
    )

    /** A newly installed app can't be opened for this long. */
    const val NEW_APP_HOLD_HOURS = 24

    /** Focus sessions (pomodoro). */
    const val FOCUS_MINUTES = 25
    const val BREAK_MINUTES = 5
    const val LONG_BREAK_MINUTES = 15
    const val ROUNDS_BEFORE_LONG_BREAK = 4

    /** Bedtime, in minutes after midnight (turn it on in settings). */
    const val BEDTIME_START = 23 * 60
    const val BEDTIME_END = 6 * 60 + 30

    /** Held notifications are summarised at these hours. */
    val DIGEST_HOURS: List<Int> = listOf(12, 18)

    /** Where updates come from: GitHub releases of this repo. */
    const val GITHUB_REPO = "aditya10866/alt-launcher"
}
