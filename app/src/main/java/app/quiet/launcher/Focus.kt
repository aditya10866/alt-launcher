package app.quiet.launcher

import android.content.Context
import java.time.LocalDate

/**
 * Pomodoro-style focus sessions. While focusing, only home-screen apps (and
 * calls, clock, settings) open. After each round comes a short break; every
 * [Defaults.ROUNDS_BEFORE_LONG_BREAK] rounds, a long one. Finished focus time
 * is logged per subject for the weekly reflection.
 */
object Focus {

    enum class Phase { FOCUS, BREAK }

    data class State(
        val phase: Phase,
        val startedAt: Long,
        val until: Long,
        val subject: String,
        val round: Int,
    ) {
        val leftMs: Long get() = (until - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("focus", Context.MODE_PRIVATE)

    private fun raw(context: Context): State? {
        val p = prefs(context)
        val until = p.getLong("until", 0L)
        if (until == 0L) return null
        return State(
            phase = runCatching { Phase.valueOf(p.getString("phase", null)!!) }.getOrDefault(Phase.FOCUS),
            startedAt = p.getLong("startedAt", 0L),
            until = until,
            subject = p.getString("subject", "").orEmpty(),
            round = p.getInt("round", 1),
        )
    }

    /** The running focus or break, catching up on phases that ended unnoticed. */
    fun current(context: Context): State? {
        repeat(4) {
            val s = raw(context) ?: return null
            if (System.currentTimeMillis() < s.until) return s
            advance(context, notify = false)
        }
        return raw(context)
    }

    fun start(context: Context, minutes: Int, subject: String) {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val continuing = now - p.getLong("lastFocusEnd", 0L) < 45 * 60_000L
        val round = if (continuing) p.getInt("lastRound", 0) + 1 else 1
        save(context, State(Phase.FOCUS, now, now + minutes * 60_000L, subject.trim(), round))
        rememberSubject(context, subject.trim())
        Schedules.rescheduleAll(context)
    }

    /** Ends focus or a break early. Focus time so far still counts. */
    fun stop(context: Context) {
        val s = raw(context) ?: return
        if (s.phase == Phase.FOCUS) {
            logStudy(context, s.subject, System.currentTimeMillis() - s.startedAt)
            Journal(context).log(Journal.Event.FOCUS_ENDED_EARLY)
        }
        prefs(context).edit().remove("until").apply()
        Schedules.rescheduleAll(context)
    }

    /** Called when a phase's time is up (from the alarm, or lazily). */
    fun advance(context: Context, notify: Boolean) {
        val s = raw(context) ?: return
        when (s.phase) {
            Phase.FOCUS -> {
                logStudy(context, s.subject, s.until - s.startedAt)
                Journal(context).log(Journal.Event.FOCUS_DONE)
                val long = s.round % Defaults.ROUNDS_BEFORE_LONG_BREAK == 0
                val breakMin = if (long) Defaults.LONG_BREAK_MINUTES else Defaults.BREAK_MINUTES
                prefs(context).edit()
                    .putLong("lastFocusEnd", s.until)
                    .putInt("lastRound", s.round)
                    .apply()
                save(context, s.copy(phase = Phase.BREAK, startedAt = s.until, until = s.until + breakMin * 60_000L))
                if (notify) Notifier.post(context, Notifier.ID_FOCUS, "round ${s.round} done", "take $breakMin minutes away from the screen.")
            }
            Phase.BREAK -> {
                prefs(context).edit().remove("until").apply()
                if (notify) Notifier.post(context, Notifier.ID_FOCUS, "break's over", "start round ${s.round + 1} from the home screen when you're ready.")
            }
        }
    }

    private fun save(context: Context, s: State) {
        prefs(context).edit()
            .putString("phase", s.phase.name)
            .putLong("startedAt", s.startedAt)
            .putLong("until", s.until)
            .putString("subject", s.subject)
            .putInt("round", s.round)
            .apply()
    }

    // ---- Study log -------------------------------------------------------

    private fun logStudy(context: Context, subject: String, ms: Long) {
        val minutes = (ms / 60_000L).toInt()
        if (minutes <= 0) return
        val key = "study:${LocalDate.now()}:${subject.ifBlank { "focus" }}"
        val p = prefs(context)
        p.edit().putInt(key, p.getInt(key, 0) + minutes).apply()
    }

    /** Minutes per subject over the last [days] days. */
    fun studyLastDays(context: Context, days: Int): Map<String, Int> {
        val since = LocalDate.now().minusDays(days - 1L)
        val totals = mutableMapOf<String, Int>()
        prefs(context).all.forEach { (key, value) ->
            if (!key.startsWith("study:") || value !is Int) return@forEach
            val parts = key.split(':', limit = 3)
            val date = runCatching { LocalDate.parse(parts[1]) }.getOrNull() ?: return@forEach
            if (!date.isBefore(since)) totals[parts[2]] = (totals[parts[2]] ?: 0) + value
        }
        return totals
    }

    fun studyToday(context: Context): Int = studyLastDays(context, 1).values.sum()

    fun recentSubjects(context: Context): List<String> =
        prefs(context).getString("subjects", null)?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()

    private fun rememberSubject(context: Context, subject: String) {
        if (subject.isBlank()) return
        val list = (listOf(subject) + recentSubjects(context).filter { it != subject }).take(5)
        prefs(context).edit().putString("subjects", list.joinToString("\n")).apply()
    }
}
