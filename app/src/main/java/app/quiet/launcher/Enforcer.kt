package app.quiet.launcher

import android.content.Context
import java.time.LocalTime

sealed interface Verdict {
    data object Open : Verdict
    data object Pause : Verdict
    data class Block(val reason: String) : Verdict
}

/** Decides what happens when an app is about to open. Used by the launcher and the guard. */
object Enforcer {

    /**
     * [label] overrides the app's name in messages (used for websites).
     * [forSite]: websites skip the pause screen but follow blocks and limits.
     */
    fun check(
        context: Context,
        pkg: String,
        store: RuleStore = RuleStore(context),
        label: String = Apps.label(context, pkg).lowercase(),
        forSite: Boolean = false,
    ): Verdict {
        if (store.hasOverride(pkg)) return Verdict.Open
        if (pkg != context.packageName) modeBlock(context, store, pkg, label, forSite)?.let { return Verdict.Block(it) }
        val policy = store.policyFor(pkg)
        return when (policy.rule) {
            Rule.ALLOWED -> Verdict.Open
            Rule.BLOCKED -> Verdict.Block("$label is blocked.")
            Rule.PAUSE -> pauseOrOpen(store, pkg, forSite)
            Rule.LIMITED -> limitReason(store, policy, pkg, label)
                ?.let { Verdict.Block(it) }
                ?: pauseOrOpen(store, pkg, forSite)
        }
    }

    /** Focus, bedtime and new-app holds, which apply on top of each app's rule. */
    fun modeBlock(context: Context, store: RuleStore, pkg: String, label: String, forSite: Boolean): String? {
        if (!forSite) {
            val hold = store.newAppHoldUntil(pkg)
            if (hold > System.currentTimeMillis()) return "$label is new. it opens ${whenText(hold)}."
        }
        val allowed = store.favorites().toSet() + Defaults.alwaysAllowed
        if (pkg in allowed) return null
        val focus = Focus.current(context)
        if (focus != null && focus.phase == Focus.Phase.FOCUS) {
            val on = if (focus.subject.isBlank()) "" else " on ${focus.subject}"
            return "focusing$on. ${(focus.leftMs + 59_999) / 60_000} min left."
        }
        if (Bedtime.isActive(context)) {
            return "bedtime. your phone rests until ${Bedtime.clock(Bedtime.config(context).endMin)}."
        }
        return null
    }

    private fun whenText(at: Long): String {
        val t = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault())
        val clock = "%02d:%02d".format(t.hour, t.minute)
        return if (t.toLocalDate() == java.time.LocalDate.now()) "at $clock" else "tomorrow at $clock"
    }

    private fun pauseOrOpen(store: RuleStore, pkg: String, forSite: Boolean): Verdict =
        if (forSite || store.hasRecentApproval(pkg)) Verdict.Open else Verdict.Pause

    /** Why a limited app can't open right now, or null if it can. */
    fun limitReason(store: RuleStore, policy: Policy, pkg: String, label: String): String? {
        if (!policy.isInWindow(LocalTime.now())) {
            return "$label only opens ${policy.windowText()}."
        }
        if (store.usedTodayMs(pkg) >= policy.dailyMs) {
            return "that's all ${policy.dailyMinutes} minutes of $label for today."
        }
        val until = store.cooldownUntil(pkg)
        if (until > System.currentTimeMillis()) {
            return "$label is on a break. back in ${minutesUntil(until)} min."
        }
        return null
    }

    fun remainingTodayMs(store: RuleStore, policy: Policy, pkg: String): Long =
        (policy.dailyMs - store.usedTodayMs(pkg)).coerceAtLeast(0L)

    /** One quiet line for the home screen, e.g. "youtube · 18 min left". */
    fun statusLine(store: RuleStore, pkg: String, label: String): String? {
        val policy = store.policyFor(pkg)
        if (policy.rule != Rule.LIMITED) return null
        val name = label.lowercase()
        val now = LocalTime.now()
        val left = remainingTodayMs(store, policy, pkg)
        return when {
            left <= 0 -> "$name · done for today"
            !policy.isInWindow(now) && now.hour < policy.windowStart ->
                "$name · opens at ${hourLabel(policy.windowStart)}"
            !policy.isInWindow(now) -> "$name · closed for today"
            else -> "$name · ${(left + 59_999) / 60_000} min left"
        }
    }

    fun minutesUntil(at: Long): Long =
        ((at - System.currentTimeMillis() + 59_999) / 60_000).coerceAtLeast(1)
}
