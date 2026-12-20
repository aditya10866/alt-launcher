package app.quiet.launcher

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Timed events: end of focus/break, bedtime start/end, notification digests. */
object Schedules {

    const val FOCUS_PHASE_END = "app.quiet.launcher.FOCUS_PHASE_END"
    const val BEDTIME_START = "app.quiet.launcher.BEDTIME_START"
    const val BEDTIME_END = "app.quiet.launcher.BEDTIME_END"
    const val DIGEST = "app.quiet.launcher.DIGEST"

    fun rescheduleAll(context: Context) {
        val focus = Focus.current(context)
        if (focus != null) at(context, focus.until, FOCUS_PHASE_END) else cancel(context, FOCUS_PHASE_END)

        val bed = Bedtime.config(context)
        if (bed.on) {
            at(context, next(bed.startMin), BEDTIME_START)
            at(context, next(bed.endMin), BEDTIME_END)
        } else {
            cancel(context, BEDTIME_START)
            cancel(context, BEDTIME_END)
        }
        Grayscale.sync(context)

        if (Inbox.enabled(context)) {
            at(context, Defaults.DIGEST_HOURS.minOf { next(it * 60) }, DIGEST)
        } else {
            cancel(context, DIGEST)
        }

        Alarms.rescheduleAll(context)
    }

    /** The next time the clock shows [minuteOfDay], in epoch millis. */
    fun next(minuteOfDay: Int): Long {
        val now = LocalDateTime.now()
        var t = LocalDateTime.of(LocalDate.now(), LocalTime.of(minuteOfDay / 60 % 24, minuteOfDay % 60))
        if (!t.isAfter(now)) t = t.plusDays(1)
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun pending(context: Context, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            action.hashCode(),
            Intent(context, ScheduleReceiver::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun at(context: Context, time: Long, action: String) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(context, action)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        }
    }

    private fun cancel(context: Context, action: String) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending(context, action))
    }
}

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Schedules.FOCUS_PHASE_END -> {
                val s = Focus.current(context) // catches up silently if it's late…
                if (s != null && s.until <= System.currentTimeMillis() + 2_000L) Focus.advance(context, notify = true)
            }
            Schedules.DIGEST -> {
                val n = Inbox.all(context).size
                if (n > 0) Notifier.post(context, Notifier.ID_DIGEST, "$n notifications waiting", "they're on your home screen.")
            }
            // Bedtime edges, boot and updates just need everything rescheduled.
        }
        Schedules.rescheduleAll(context)
    }
}

/** System-wide grayscale, if allowed once over adb (see README). */
object Grayscale {

    fun canControl(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Turns grayscale on during bedtime, and off afterwards if Quiet turned it on. */
    fun sync(context: Context) {
        if (!canControl(context)) return
        val p = context.applicationContext.getSharedPreferences("bedtime", Context.MODE_PRIVATE)
        val bed = Bedtime.config(context)
        val want = bed.grayscale && Bedtime.isActive(context)
        val ours = p.getBoolean("grayOurs", false)
        if (want && !ours) {
            set(context, true)
            p.edit().putBoolean("grayOurs", true).apply()
        } else if (!want && ours) {
            set(context, false)
            p.edit().putBoolean("grayOurs", false).apply()
        }
    }

    private fun set(context: Context, on: Boolean) {
        runCatching {
            val cr = context.contentResolver
            Settings.Secure.putInt(cr, "accessibility_display_daltonizer_enabled", if (on) 1 else 0)
            if (on) Settings.Secure.putInt(cr, "accessibility_display_daltonizer", 0)
        }
    }
}

/** Quiet's few notifications: end of focus rounds, digests. */
object Notifier {
    private const val CHANNEL = "quiet"
    const val ID_FOCUS = 1
    const val ID_DIGEST = 2

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun post(context: Context, id: Int, title: String, text: String) {
        if (!canPost(context)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Quiet", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(id, n)
    }
}
