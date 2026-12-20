package app.quiet.launcher

import java.time.LocalTime

enum class Rule(val label: String, val strictness: Int) {
    ALLOWED("allowed", 0),
    PAUSE("pause first", 1),
    LIMITED("limited", 2),
    BLOCKED("blocked", 3),
}

/**
 * Everything the launcher enforces for one app. The time fields only matter
 * for [Rule.LIMITED]; a limited app also gets the pause screen before each visit.
 */
data class Policy(
    val rule: Rule,
    val dailyMinutes: Int = 30,
    val sessionMinutes: Int = 15,
    /** Allowed from this hour (0–23)… */
    val windowStart: Int = 0,
    /** …until this hour (1–24). 0 to 24 means all day. */
    val windowEnd: Int = 24,
) {
    val dailyMs: Long get() = dailyMinutes * 60_000L
    val sessionMs: Long get() = sessionMinutes * 60_000L
    val allDay: Boolean get() = windowStart <= 0 && windowEnd >= 24

    fun isInWindow(t: LocalTime): Boolean = allDay || t.hour in windowStart until windowEnd

    fun msUntilWindowEnds(t: LocalTime): Long = when {
        allDay -> Long.MAX_VALUE
        !isInWindow(t) -> 0L
        else -> (windowEnd * 3600L - t.toSecondOfDay()) * 1000L
    }

    fun windowText(): String =
        if (allDay) "all day" else "${hourLabel(windowStart)}–${hourLabel(windowEnd)}"

    fun summary(): String = when (rule) {
        Rule.LIMITED -> "${dailyMinutes}m a day, ${windowText()}"
        else -> rule.label
    }

    /** True if switching from [old] to this would give you more access in any way. */
    fun isLooserThan(old: Policy): Boolean {
        if (rule.strictness != old.rule.strictness) return rule.strictness < old.rule.strictness
        if (rule != Rule.LIMITED) return false
        return dailyMinutes > old.dailyMinutes ||
            sessionMinutes > old.sessionMinutes ||
            windowStart < old.windowStart ||
            windowEnd > old.windowEnd
    }

    fun encode(): String = "${rule.name}|$dailyMinutes|$sessionMinutes|$windowStart|$windowEnd"

    companion object {
        fun decode(text: String): Policy? {
            val parts = text.split('|')
            val rule = Rule.entries.firstOrNull { it.name == parts[0] } ?: return null
            val d = Policy(rule)
            return Policy(
                rule = rule,
                dailyMinutes = parts.getOrNull(1)?.toIntOrNull() ?: d.dailyMinutes,
                sessionMinutes = parts.getOrNull(2)?.toIntOrNull() ?: d.sessionMinutes,
                windowStart = parts.getOrNull(3)?.toIntOrNull() ?: d.windowStart,
                windowEnd = parts.getOrNull(4)?.toIntOrNull() ?: d.windowEnd,
            )
        }
    }
}

fun hourLabel(hour: Int): String = "%02d:00".format(hour)
