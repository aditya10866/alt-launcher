package app.quiet.launcher

import android.content.Context
import java.time.LocalTime

/**
 * Bedtime: between start and end, only home-screen apps (plus calls, clock and
 * settings) open, and the screen can turn grayscale. Like app rules, making it
 * looser (off, or shorter) waits [Defaults.LOOSEN_DELAY_HOURS].
 */
object Bedtime {

    data class Config(
        val on: Boolean = false,
        /** Minutes after midnight. */
        val startMin: Int = Defaults.BEDTIME_START,
        val endMin: Int = Defaults.BEDTIME_END,
        val grayscale: Boolean = true,
    ) {
        val durationMin: Int get() = ((endMin - startMin) + 1440) % 1440

        fun contains(minuteOfDay: Int): Boolean =
            if (startMin <= endMin) minuteOfDay in startMin until endMin
            else minuteOfDay >= startMin || minuteOfDay < endMin

        fun isLooserThan(old: Config): Boolean =
            old.on && (!on || durationMin < old.durationMin || (old.grayscale && !grayscale))

        fun summary(): String = if (on) "${clock(startMin)}–${clock(endMin)}" else "off"

        fun encode() = "$on|$startMin|$endMin|$grayscale"

        companion object {
            fun decode(s: String): Config? {
                val p = s.split('|')
                if (p.size < 4) return null
                return Config(p[0].toBoolean(), p[1].toIntOrNull() ?: return null, p[2].toIntOrNull() ?: return null, p[3].toBoolean())
            }
        }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("bedtime", Context.MODE_PRIVATE)

    fun config(context: Context): Config {
        val p = prefs(context)
        val pending = p.getString("pending", null)?.let(Config::decode)
        if (pending != null && System.currentTimeMillis() >= p.getLong("pendingAt", 0L)) {
            p.edit().putString("config", pending.encode()).remove("pending").remove("pendingAt").apply()
        }
        return p.getString("config", null)?.let(Config::decode) ?: Config()
    }

    fun pending(context: Context): Pair<Config, Long>? {
        val p = prefs(context)
        val c = p.getString("pending", null)?.let(Config::decode) ?: return null
        return c to p.getLong("pendingAt", 0L)
    }

    fun request(context: Context, new: Config): RuleStore.Change {
        val old = config(context)
        val p = prefs(context)
        if (new.isLooserThan(old)) {
            val at = System.currentTimeMillis() + Defaults.LOOSEN_DELAY_HOURS * 3_600_000L
            p.edit().putString("pending", new.encode()).putLong("pendingAt", at).apply()
            return RuleStore.Change.Delayed(at)
        }
        p.edit().putString("config", new.encode()).remove("pending").remove("pendingAt").apply()
        Schedules.rescheduleAll(context)
        return RuleStore.Change.Applied
    }

    fun cancelPending(context: Context) {
        prefs(context).edit().remove("pending").remove("pendingAt").apply()
    }

    fun isActive(context: Context, now: LocalTime = LocalTime.now()): Boolean {
        val c = config(context)
        return c.on && c.contains(now.hour * 60 + now.minute)
    }

    fun clock(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60 % 24, minuteOfDay % 60)
}
