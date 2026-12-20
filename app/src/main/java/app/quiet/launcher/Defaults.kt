package app.quiet.launcher

/**
 * Your personal settings. Edit this file to tailor the launcher, then rebuild.
 * Rules you change on the phone (settings screen) override [rules].
 */
object Defaults {

    /** Starting rules. Anything not listed is allowed. */
    val rules: Map<String, Rule> = mapOf(
        "com.instagram.android" to Rule.BLOCKED,      // Instagram
        "com.instagram.lite" to Rule.BLOCKED,         // Instagram Lite
        "com.instagram.barcelona" to Rule.BLOCKED,    // Threads
        "com.zhiliaoapp.musically" to Rule.BLOCKED,   // TikTok
        "com.ss.android.ugc.trill" to Rule.BLOCKED,   // TikTok (some regions)
        "com.google.android.youtube" to Rule.PAUSE,   // YouTube: time limits arrive in v2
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
}
