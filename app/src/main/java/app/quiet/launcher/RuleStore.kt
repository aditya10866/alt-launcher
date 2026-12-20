package app.quiet.launcher

import android.content.Context

enum class Rule(val label: String) {
    ALLOWED("allowed"),
    PAUSE("pause first"),
    BLOCKED("blocked");

    fun next(): Rule = entries[(ordinal + 1) % entries.size]
}

/** Saved rules, home-screen apps and pause approvals. Shared by the launcher and the guard. */
class RuleStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("quiet", Context.MODE_PRIVATE)

    fun ruleFor(pkg: String): Rule =
        prefs.getString("rule:$pkg", null)
            ?.let { saved -> Rule.entries.firstOrNull { it.name == saved } }
            ?: Defaults.rules[pkg]
            ?: Rule.ALLOWED

    fun setRule(pkg: String, rule: Rule) {
        prefs.edit().putString("rule:$pkg", rule.name).apply()
    }

    /** Remember that you got through the pause screen for this app just now. */
    fun approve(pkg: String) {
        prefs.edit().putLong("approved:$pkg", System.currentTimeMillis()).apply()
    }

    fun hasRecentApproval(pkg: String): Boolean {
        val at = prefs.getLong("approved:$pkg", 0L)
        return System.currentTimeMillis() - at < Defaults.APPROVAL_MINUTES * 60_000L
    }

    fun favorites(): List<String> =
        prefs.getString("favorites", null)
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            ?: Defaults.favorites

    /** Returns false when the home screen is already full. */
    fun addFavorite(pkg: String): Boolean {
        val current = favorites()
        if (pkg in current) return true
        if (current.size >= Defaults.MAX_FAVORITES) return false
        saveFavorites(current + pkg)
        return true
    }

    fun removeFavorite(pkg: String) = saveFavorites(favorites() - pkg)

    private fun saveFavorites(list: List<String>) {
        prefs.edit().putString("favorites", list.joinToString("\n")).apply()
    }
}
