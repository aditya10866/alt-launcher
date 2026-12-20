package app.quiet.launcher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Smart alarms: a gentle volume ramp, solve-to-dismiss problems, a single
 * snooze, and a "still up?" check a few minutes after you dismiss.
 */
object Alarms {

    data class Alarm(
        val id: Int,
        val minuteOfDay: Int,
        /** Bit 0 = Monday … bit 6 = Sunday. 0 = once. */
        val days: Int = 0,
        val on: Boolean = true,
        /** Problems to solve before it stops (0–5). */
        val challenge: Int = 2,
        val gentle: Boolean = true,
        val wakeCheck: Boolean = true,
    ) {
        fun repeatsOn(day: DayOfWeek) = days and (1 shl (day.value - 1)) != 0

        fun daysText(): String = when (days) {
            0 -> "once"
            0b1111111 -> "every day"
            0b0011111 -> "weekdays"
            0b1100000 -> "weekends"
            else -> DayOfWeek.entries.filter { repeatsOn(it) }.joinToString(" ") { it.name.take(3).lowercase() }
        }
    }

    const val WAKE_CHECK_ID = -1
    const val WAKE_CHECK_MINUTES = 3
    const val SNOOZE_MINUTES = 7

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("alarms", Context.MODE_PRIVATE)

    fun all(context: Context): List<Alarm> {
        val arr = runCatching { JSONArray(prefs(context).getString("alarms", "[]")) }.getOrDefault(JSONArray())
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Alarm(
                o.getInt("id"), o.getInt("min"), o.optInt("days"), o.optBoolean("on", true),
                o.optInt("challenge", 2), o.optBoolean("gentle", true), o.optBoolean("check", true),
            )
        }.sortedBy { it.minuteOfDay }
    }

    private fun save(context: Context, list: List<Alarm>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("min", it.minuteOfDay).put("days", it.days).put("on", it.on)
                    .put("challenge", it.challenge).put("gentle", it.gentle).put("check", it.wakeCheck),
            )
        }
        prefs(context).edit().putString("alarms", arr.toString()).apply()
        rescheduleAll(context)
    }

    fun find(context: Context, id: Int): Alarm? = all(context).firstOrNull { it.id == id }

    fun upsert(context: Context, alarm: Alarm) {
        val id = if (alarm.id == 0) (all(context).maxOfOrNull { it.id } ?: 0) + 1 else alarm.id
        save(context, all(context).filter { it.id != id } + alarm.copy(id = id))
    }

    fun delete(context: Context, id: Int) = save(context, all(context).filter { it.id != id })

    fun nextTime(alarm: Alarm, from: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        if (!alarm.on) return null
        val time = LocalTime.of(alarm.minuteOfDay / 60, alarm.minuteOfDay % 60)
        for (d in 0..7) {
            val date = LocalDate.from(from).plusDays(d.toLong())
            val t = LocalDateTime.of(date, time)
            if (t.isAfter(from) && (alarm.days == 0 || alarm.repeatsOn(date.dayOfWeek))) return t
        }
        return null
    }

    /** "alarm 06:30" for the home screen, if one is set within a day. */
    fun nextText(context: Context): String? {
        val next = all(context).mapNotNull { nextTime(it) }.minOrNull() ?: return null
        if (next.isAfter(LocalDateTime.now().plusHours(24))) return null
        return "alarm %02d:%02d".format(next.hour, next.minute)
    }

    /** Bedtimes that end on a full 90-minute sleep cycle (plus ~15 min to fall asleep). */
    fun sleepSuggestions(wakeMinute: Int): List<Int> =
        listOf(6, 5, 4).map { cycles -> ((wakeMinute - cycles * 90 - 15) % 1440 + 1440) % 1440 }

    /** Called when an alarm goes off: one-time alarms switch themselves off. */
    fun fired(context: Context, id: Int) {
        val a = find(context, id) ?: return
        if (a.days == 0) save(context, all(context).map { if (it.id == id) it.copy(on = false) else it })
        else rescheduleAll(context)
    }

    fun snooze(context: Context, id: Int) {
        prefs(context).edit()
            .putLong("snoozeAt", System.currentTimeMillis() + SNOOZE_MINUTES * 60_000L)
            .putInt("snoozeId", id)
            .apply()
        rescheduleAll(context)
    }

    fun scheduleWakeCheck(context: Context, challenge: Int) {
        prefs(context).edit()
            .putLong("checkAt", System.currentTimeMillis() + WAKE_CHECK_MINUTES * 60_000L)
            .putInt("checkChallenge", challenge)
            .apply()
        rescheduleAll(context)
    }

    fun wakeCheckChallenge(context: Context): Int = prefs(context).getInt("checkChallenge", 1)

    fun clearOneShots(context: Context) {
        prefs(context).edit().remove("snoozeAt").remove("checkAt").apply()
        rescheduleAll(context)
    }

    fun canSchedule(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    fun rescheduleAll(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()

        // The next real alarm, or a pending snooze, whichever is first.
        var bestTime: Long? = null
        var bestId = 0
        all(context).forEach { a ->
            val t = nextTime(a)?.atZone(zone)?.toInstant()?.toEpochMilli() ?: return@forEach
            if (bestTime == null || t < bestTime!!) { bestTime = t; bestId = a.id }
        }
        val snoozeAt = p.getLong("snoozeAt", 0L)
        if (snoozeAt > now && (bestTime == null || snoozeAt < bestTime!!)) {
            bestTime = snoozeAt
            bestId = p.getInt("snoozeId", bestId)
        }
        setOrCancel(context, am, REQUEST_ALARM, bestTime, bestId, snoozed = bestTime == snoozeAt)

        val checkAt = p.getLong("checkAt", 0L)
        setOrCancel(context, am, REQUEST_CHECK, checkAt.takeIf { it > now }, WAKE_CHECK_ID, snoozed = true)
    }

    private const val REQUEST_ALARM = 7001
    private const val REQUEST_CHECK = 7002

    private fun setOrCancel(context: Context, am: AlarmManager, request: Int, time: Long?, id: Int, snoozed: Boolean) {
        val pi = PendingIntent.getActivity(
            context,
            request,
            AlarmActivity.intent(context, id, snoozed),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (time == null || !canSchedule(context)) {
            am.cancel(pi)
            return
        }
        val show = PendingIntent.getActivity(
            context, request + 10,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        am.setAlarmClock(AlarmManager.AlarmClockInfo(time, show), pi)
    }
}
