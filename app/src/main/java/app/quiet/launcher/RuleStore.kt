package app.quiet.launcher

import android.content.Context
import java.time.LocalDate

/**
 * Saved policies, pending (delayed) changes, daily usage, home-screen apps and
 * pause approvals. Shared by the launcher and the guard (same process).
 */
class RuleStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("quiet", Context.MODE_PRIVATE)

    // ---- Policies -------------------------------------------------------

    fun policyFor(pkg: String): Policy {
        applyPendingIfDue(pkg)
        prefs.getString("policy:$pkg", null)?.let(Policy::decode)?.let { return it }
        // v1 saved only a rule name.
        prefs.getString("rule:$pkg", null)
            ?.let { saved -> Rule.entries.firstOrNull { it.name == saved } }
            ?.let { return Defaults.policies[pkg]?.copy(rule = it) ?: Policy(it) }
        return Defaults.policies[pkg] ?: Policy(Rule.ALLOWED)
    }

    fun ruleFor(pkg: String): Rule = policyFor(pkg).rule

    sealed interface Change {
        data object Applied : Change
        data class Delayed(val applyAt: Long) : Change
    }

    /** Stricter changes apply now. Looser ones wait [Defaults.LOOSEN_DELAY_HOURS]. */
    fun requestPolicy(pkg: String, policy: Policy): Change {
        val current = policyFor(pkg)
        if (policy == current) {
            clearPending(pkg)
            return Change.Applied
        }
        if (policy.isLooserThan(current)) {
            val at = System.currentTimeMillis() + Defaults.LOOSEN_DELAY_HOURS * 3_600_000L
            prefs.edit()
                .putString("pending:$pkg", policy.encode())
                .putLong("pendingAt:$pkg", at)
                .apply()
            return Change.Delayed(at)
        }
        prefs.edit()
            .putString("policy:$pkg", policy.encode())
            .remove("pending:$pkg")
            .remove("pendingAt:$pkg")
            .apply()
        return Change.Applied
    }

    fun pendingFor(pkg: String): Pair<Policy, Long>? {
        val policy = prefs.getString("pending:$pkg", null)?.let(Policy::decode) ?: return null
        return policy to prefs.getLong("pendingAt:$pkg", 0L)
    }

    fun clearPending(pkg: String) {
        prefs.edit().remove("pending:$pkg").remove("pendingAt:$pkg").apply()
    }

    private fun applyPendingIfDue(pkg: String) {
        val (policy, at) = pendingFor(pkg) ?: return
        if (System.currentTimeMillis() < at) return
        prefs.edit()
            .putString("policy:$pkg", policy.encode())
            .remove("pending:$pkg")
            .remove("pendingAt:$pkg")
            .apply()
    }

    // ---- Usage and cool-downs ------------------------------------------

    private fun usageKey(pkg: String) = "used:${LocalDate.now()}:$pkg"

    fun usedTodayMs(pkg: String): Long = prefs.getLong(usageKey(pkg), 0L)

    fun addUsage(pkg: String, ms: Long) {
        if (ms <= 0) return
        val key = usageKey(pkg)
        prefs.edit().putLong(key, prefs.getLong(key, 0L) + ms).apply()
    }

    fun cooldownUntil(pkg: String): Long = prefs.getLong("cooldown:$pkg", 0L)

    fun setCooldown(pkg: String, until: Long) {
        prefs.edit().putLong("cooldown:$pkg", until).apply()
    }

    /** Time used per app over the last [days] days, today included. */
    fun usageLastDays(days: Int): Map<String, Long> {
        val since = LocalDate.now().minusDays(days - 1L)
        val totals = mutableMapOf<String, Long>()
        prefs.all.forEach { (key, value) ->
            if (!key.startsWith("used:") || value !is Long) return@forEach
            val parts = key.split(':', limit = 3)
            val date = runCatching { LocalDate.parse(parts[1]) }.getOrNull() ?: return@forEach
            if (!date.isBefore(since)) totals[parts[2]] = (totals[parts[2]] ?: 0L) + value
        }
        return totals
    }

    // ---- Unlocks ---------------------------------------------------------

    fun settingsUnlocked(): Boolean = prefs.getLong("settingsUnlockedUntil", 0L) > System.currentTimeMillis()

    fun unlockSettings(minutes: Int) {
        prefs.edit().putLong("settingsUnlockedUntil", System.currentTimeMillis() + minutes * 60_000L).apply()
    }

    /** Emergency unlock: the app ignores its rule until then. */
    fun hasOverride(pkg: String): Boolean = prefs.getLong("override:$pkg", 0L) > System.currentTimeMillis()

    fun setOverride(pkg: String, minutes: Int) {
        prefs.edit().putLong("override:$pkg", System.currentTimeMillis() + minutes * 60_000L).apply()
    }

    // ---- New apps ----------------------------------------------------------

    /** Records when each app was first seen. Apps there on first run count as old. */
    fun syncKnownApps(pkgs: Collection<String>) {
        val firstRun = !prefs.getBoolean("knownInit", false)
        val now = System.currentTimeMillis()
        val edit = prefs.edit()
        pkgs.forEach { if (!prefs.contains("firstSeen:$it")) edit.putLong("firstSeen:$it", if (firstRun) 0L else now) }
        edit.putBoolean("knownInit", true).apply()
    }

    fun noteSeen(pkg: String) {
        if (prefs.getBoolean("knownInit", false) && !prefs.contains("firstSeen:$pkg")) {
            prefs.edit().putLong("firstSeen:$pkg", System.currentTimeMillis()).apply()
        }
    }

    /** When a newly installed app may open, or 0 if it's not new. */
    fun newAppHoldUntil(pkg: String): Long {
        val first = prefs.getLong("firstSeen:$pkg", 0L)
        return if (first == 0L) 0L else first + Defaults.NEW_APP_HOLD_HOURS * 3_600_000L
    }

    // ---- Weekly reflection ----------------------------------------------

    fun reflectionDue(): Boolean {
        val last = prefs.getLong("reflectionSeen", 0L)
        if (last == 0L) {
            // First run: the first reflection comes a week from now.
            markReflectionSeen()
            return false
        }
        return System.currentTimeMillis() - last >= Defaults.REFLECTION_EVERY_DAYS * 86_400_000L
    }

    fun markReflectionSeen() {
        prefs.edit().putLong("reflectionSeen", System.currentTimeMillis()).apply()
    }

    // ---- Pause approvals -----------------------------------------------

    /** Remember that you got through the pause screen for this app just now. */
    fun approve(pkg: String) {
        prefs.edit().putLong("approved:$pkg", System.currentTimeMillis()).apply()
    }

    fun hasRecentApproval(pkg: String): Boolean {
        val at = prefs.getLong("approved:$pkg", 0L)
        return System.currentTimeMillis() - at < Defaults.APPROVAL_MINUTES * 60_000L
    }

    // ---- Home-screen apps ----------------------------------------------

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
