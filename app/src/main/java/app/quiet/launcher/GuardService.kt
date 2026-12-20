package app.quiet.launcher

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.time.LocalTime

/**
 * Enforces the rules wherever an app is opened from: another launcher, a
 * notification, the recent-apps screen, a link or the Play Store. Also times
 * "limited" apps and closes them when their time runs out.
 *
 * It only reads the package name of the app that comes to the front. It never
 * reads what is on screen (canRetrieveWindowContent is false).
 */
class GuardService : AccessibilityService() {

    private val rules by lazy { RuleStore(this) }
    private val handler = Handler(Looper.getMainLooper())
    private var lastPkg: String? = null
    private var ignored: Set<String> = setOf("com.android.systemui", "android")

    // ---- Timing of limited apps -----------------------------------------

    private class Session {
        var usedMs = 0L
        var lastLeft = 0L
        var warned = false
    }

    private val sessions = mutableMapOf<String, Session>()
    private var timing: String? = null
    private var timingSince = 0L
    private var pausedByScreenOff: String? = null
    private val tick = Runnable { onTick() }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                // Screen off doesn't count as use.
                Intent.ACTION_SCREEN_OFF -> {
                    pausedByScreenOff = timing
                    stopTiming()
                }
                // After unlocking, the same app is usually back on screen.
                Intent.ACTION_USER_PRESENT -> {
                    val pkg = pausedByScreenOff
                    pausedByScreenOff = null
                    if (pkg != null && pkg == lastPkg) enforce(pkg)
                }
            }
        }
    }

    override fun onServiceConnected() {
        // Keyboards and the notification shade pop up over apps; they're not app switches.
        val imm = getSystemService(InputMethodManager::class.java)
        ignored = ignored + (imm?.enabledInputMethodList?.map { it.packageName } ?: emptyList())

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in ignored || pkg == lastPkg) return
        lastPkg = pkg
        stopTiming()
        if (pkg == packageName) return
        enforce(pkg)
    }

    private fun enforce(pkg: String) {
        when (val verdict = Enforcer.check(this, pkg, rules)) {
            is Verdict.Block -> kick(verdict.reason)
            Verdict.Pause -> {
                performGlobalAction(GLOBAL_ACTION_HOME)
                startActivity(PauseActivity.intent(this, pkg))
            }
            Verdict.Open -> if (rules.ruleFor(pkg) == Rule.LIMITED) startTiming(pkg)
        }
    }

    private fun kick(reason: String) {
        stopTiming()
        performGlobalAction(GLOBAL_ACTION_HOME)
        startActivity(BlockActivity.intent(this, reason))
    }

    private fun startTiming(pkg: String) {
        val now = System.currentTimeMillis()
        val session = sessions.getOrPut(pkg) { Session() }
        if (session.lastLeft != 0L && now - session.lastLeft > Defaults.SESSION_GAP_MINUTES * 60_000L) {
            session.usedMs = 0L
            session.warned = false
        }
        timing = pkg
        timingSince = now
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    /** Adds time since the last flush to today's usage and the current session. */
    private fun flush() {
        val pkg = timing ?: return
        val now = System.currentTimeMillis()
        val elapsed = now - timingSince
        timingSince = now
        rules.addUsage(pkg, elapsed)
        sessions.getOrPut(pkg) { Session() }.usedMs += elapsed
    }

    private fun stopTiming() {
        val pkg = timing ?: return
        flush()
        sessions[pkg]?.lastLeft = System.currentTimeMillis()
        timing = null
        handler.removeCallbacks(tick)
    }

    private fun onTick() {
        val pkg = timing ?: return
        flush()
        val policy = rules.policyFor(pkg)
        if (policy.rule != Rule.LIMITED) {
            // The rule changed while the app was open.
            stopTiming()
            enforce(pkg)
            return
        }

        val session = sessions.getOrPut(pkg) { Session() }
        val sessionLeft = policy.sessionMs - session.usedMs
        val dayLeft = Enforcer.remainingTodayMs(rules, policy, pkg)
        val windowLeft = policy.msUntilWindowEnds(LocalTime.now())
        val left = minOf(sessionLeft, dayLeft, windowLeft)
        val label = Apps.label(this, pkg).lowercase()

        if (left <= 0) {
            val sessionEnded = sessionLeft <= 0 && dayLeft > 0 && windowLeft > 0
            if (sessionEnded) {
                rules.setCooldown(pkg, System.currentTimeMillis() + Defaults.SESSION_COOLDOWN_MINUTES * 60_000L)
            }
            kick(Enforcer.limitReason(rules, policy, pkg, label) ?: "time's up for $label.")
            sessions.remove(pkg)
            return
        }

        if (left <= 60_000L && !session.warned) {
            session.warned = true
            Toast.makeText(this, "1 minute left on $label", Toast.LENGTH_LONG).show()
        }
        handler.postDelayed(tick, minOf(15_000L, left).coerceAtLeast(1_000L))
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        stopTiming()
        runCatching { unregisterReceiver(screenReceiver) }
        super.onDestroy()
    }

    companion object {
        fun isEnabled(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val me = ComponentName(context, GuardService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }
    }
}
