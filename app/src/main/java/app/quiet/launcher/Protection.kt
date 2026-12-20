package app.quiet.launcher

/**
 * Recognises the system screens that could switch Quiet off: its accessibility
 * page, its App info (uninstall, force stop, clear storage), its device-admin
 * page, the uninstall dialog and the default home app picker.
 */
object Protect {

    /** Apps whose screens are checked. Everything else is never read. */
    val watched = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.securitycenter",
    )

    private val appDanger = listOf("uninstall", "force stop", "deactivate", "clear storage", "clear data")
    private val homeWords = listOf("home app", "default home")

    /** [texts] are the lowercased texts on screen. */
    fun isDangerous(texts: List<String>, appLabel: String, guardLabel: String, isDefaultHome: Boolean): Boolean {
        // Turning uninstall protection *on* is always fine.
        if (texts.any { it.startsWith("activate this device admin") }) return false
        if (texts.any { guardLabel in it }) return true
        if (texts.none { it == appLabel }) return false
        if (texts.any { t -> appDanger.any { it in t } }) return true
        // Choosing a home app only matters once Quiet is the home app.
        return isDefaultHome && texts.any { t -> homeWords.any { it in t } }
    }
}

/** Websites that follow an app's rule, read from browsers' address bars. */
object Sites {

    /** Address-bar view of each supported browser. */
    val urlBarIds = mapOf(
        "com.android.chrome" to "com.android.chrome:id/url_bar",
        "com.chrome.beta" to "com.chrome.beta:id/url_bar",
        "com.brave.browser" to "com.brave.browser:id/url_bar",
        "com.microsoft.emmx" to "com.microsoft.emmx:id/url_bar",
        "com.sec.android.app.sbrowser" to "com.sec.android.app.sbrowser:id/location_bar_edit_text",
        "org.mozilla.firefox" to "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
        "com.opera.browser" to "com.opera.browser:id/url_field",
    )

    /** "m.youtube.com/watch?v=…" → "m.youtube.com". Null if it isn't an address. */
    fun hostOf(text: String): String? {
        val host = text.trim().lowercase()
            .removePrefix("https://").removePrefix("http://")
            .substringBefore('/').substringBefore('?').substringBefore(':')
        return host.takeIf { '.' in it && ' ' !in it && it.isNotEmpty() }
    }

    /** The app whose rule applies to this site, if any. */
    fun appFor(host: String): String? =
        Defaults.sites.entries.firstOrNull { (domain, _) -> host == domain || host.endsWith(".$domain") }?.value

    fun label(host: String): String = host.removePrefix("www.").removePrefix("m.")
}
