package app.quiet.launcher

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject

/**
 * Notification bundling: notifications from apps that aren't on your home
 * screen are held quietly and shown as one line on the home screen (and in
 * digests at set hours) instead of interrupting you.
 */
object Inbox {

    data class Held(val pkg: String, val app: String, val title: String, val text: String, val at: Long)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("inbox", Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = prefs(context).getBoolean("on", false)

    fun setEnabled(context: Context, on: Boolean) {
        prefs(context).edit().putBoolean("on", on).apply()
        Schedules.rescheduleAll(context)
    }

    fun listenerGranted(context: Context): Boolean =
        context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    fun all(context: Context): List<Held> {
        val arr = runCatching { JSONArray(prefs(context).getString("held", "[]")) }.getOrDefault(JSONArray())
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Held(o.optString("pkg"), o.optString("app"), o.optString("title"), o.optString("text"), o.optLong("at"))
        }
    }

    fun add(context: Context, held: Held) {
        val list = (listOf(held) + all(context)).take(100)
        save(context, list)
    }

    fun removeApp(context: Context, pkg: String) = save(context, all(context).filter { it.pkg != pkg })

    fun clear(context: Context) = save(context, emptyList())

    private fun save(context: Context, list: List<Held>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("pkg", it.pkg).put("app", it.app).put("title", it.title).put("text", it.text).put("at", it.at))
        }
        prefs(context).edit().putString("held", arr.toString()).apply()
    }

    private val passThroughCategories = setOf(
        Notification.CATEGORY_CALL,
        Notification.CATEGORY_ALARM,
        Notification.CATEGORY_NAVIGATION,
        Notification.CATEGORY_TRANSPORT,
        Notification.CATEGORY_SERVICE,
        Notification.CATEGORY_PROGRESS,
        Notification.CATEGORY_SYSTEM,
        Notification.CATEGORY_REMINDER,
        Notification.CATEGORY_STOPWATCH,
    )

    private val oneTimeCode = Regex("""\b\d{4,8}\b""")
    private val codeWords = listOf("code", "otp", "verification", "verify", "password", "login", "sign in")

    /** What to do with a new notification. */
    enum class Action { SHOW, HOLD, DROP_SUMMARY }

    fun decide(context: Context, sbn: StatusBarNotification, title: String, text: String): Action {
        val pkg = sbn.packageName
        val n = sbn.notification
        if (pkg == context.packageName) return Action.SHOW
        if (sbn.isOngoing || !sbn.isClearable) return Action.SHOW
        if (n.category in passThroughCategories) return Action.SHOW
        val important = RuleStore(context).favorites().toSet() + Defaults.alwaysAllowed
        if (pkg in important) return Action.SHOW
        val all = "$title $text".lowercase()
        if (oneTimeCode.containsMatchIn(all) && codeWords.any { it in all }) return Action.SHOW
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return Action.DROP_SUMMARY
        if (title.isBlank() && text.isBlank()) return Action.SHOW
        return Action.HOLD
    }
}

class InboxService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val s = sbn ?: return
        if (!Inbox.enabled(this)) return
        val extras = s.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString().orEmpty()
        when (Inbox.decide(this, s, title, text)) {
            Inbox.Action.SHOW -> Unit
            Inbox.Action.DROP_SUMMARY -> cancelNotification(s.key)
            Inbox.Action.HOLD -> {
                Inbox.add(this, Inbox.Held(s.packageName, Apps.label(this, s.packageName), title, text.take(300), s.postTime))
                cancelNotification(s.key)
            }
        }
    }
}
