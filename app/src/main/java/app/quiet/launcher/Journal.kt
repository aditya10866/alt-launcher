package app.quiet.launcher

import android.content.Context
import java.time.LocalDate

/** A small local diary of how the limits went: counts per day and the reasons you typed. */
class Journal(context: Context) {

    enum class Event {
        BLOCKED, PAUSE_OPENED, PAUSE_TURNED_BACK, EMERGENCY_UNLOCK, SETTINGS_UNLOCK,
        FOCUS_DONE, FOCUS_ENDED_EARLY,
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("journal", Context.MODE_PRIVATE)

    fun log(event: Event) {
        val key = "n:${LocalDate.now()}:${event.name}"
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    /** How many times [event] happened in the last [days] days, today included. */
    fun count(event: Event, days: Int = 7): Int =
        (0 until days).sumOf { prefs.getInt("n:${LocalDate.now().minusDays(it.toLong())}:${event.name}", 0) }

    fun addReason(app: String, reason: String) {
        val line = "${LocalDate.now()} · $app: ${reason.trim().replace('\n', ' ')}"
        val kept = listOf(line) + reasons().take(29)
        prefs.edit().putString("reasons", kept.joinToString("\n")).apply()
    }

    /** Newest first. */
    fun reasons(): List<String> =
        prefs.getString("reasons", null)?.split('\n')?.filter { it.isNotBlank() } ?: emptyList()
}
