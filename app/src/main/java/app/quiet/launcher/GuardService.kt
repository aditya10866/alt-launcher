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
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.time.LocalTime

/**
 * Enforces the rules wherever an app is opened from: another launcher, a
 * notification, the recent-apps screen, a link or the Play Store. Also:
 * - times "limited" apps and closes them when their time runs out,
 * - protects the system screens that could switch Quiet off,
 * - reads browsers' address bars so websites follow their app's rule.
 *
 * Screen content is only read in [Protect.watched] apps and supported
 * browsers' address bars ([Sites.urlBarIds]). Nothing is stored or sent.
 */
class GuardService : AccessibilityService() {

    private val rules by lazy { RuleStore(this) }
    private val handler = Handler(Looper.getMainLooper())
    private var lastPkg: String? = null
    private var ignored: Set<String> = setOf("com.android.systemui", "android")
    private val appLabel by lazy { getString(R.string.app_name).lowercase() }
    private val guardLabel by lazy { getString(R.string.guard_label).lowercase() }

    /** The app whose rule the current website follows (e.g. YouTube for m.youtube.com). */
    private var siteKey: String? = null
    private var scanScheduled = false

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

    /** Once a minute: did focus or bedtime start while an app was open? */
    private val modeCheck = object : Runnable {
        override fun run() {
            handler.postDelayed(this, 60_000L)
            val pkg = siteKey ?: lastPkg ?: return
            if (pkg == packageName || rules.hasOverride(pkg)) return
            val label = Apps.label(this@GuardService, pkg).lowercase()
            Enforcer.modeBlock(this@GuardService, rules, pkg, label, forSite = siteKey != null)?.let { kick(it, pkg) }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                // Screen off doesn't count as use.
                Intent.ACTION_SCREEN_OFF -> {
                    pausedByScreenOff = timing.takeIf { siteKey == null }
                    stopTiming()
                    siteKey = null
                }
                // After unlocking, the same app is usually back on screen.
                Intent.ACTION_USER_PRESENT -> {
                    val pkg = pausedByScreenOff
                    pausedByScreenOff = null
                    if (pkg != null && pkg == lastPkg) enforce(pkg)
                    requestScan()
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
        handler.postDelayed(modeCheck, 60_000L)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val pkg = e.packageName?.toString() ?: return
        if (pkg in ignored) return

        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != lastPkg) {
            lastPkg = pkg
            stopTiming()
            siteKey = null
            if (pkg != packageName) enforce(pkg)
        }

        if (pkg == lastPkg && (pkg in Protect.watched || pkg in Sites.urlBarIds)) requestScan()
    }

    // ---- Apps -------------------------------------------------------------

    private fun enforce(pkg: String) {
        if (packageManager.getLaunchIntentForPackage(pkg) != null) rules.noteSeen(pkg)
        when (val verdict = Enforcer.check(this, pkg, rules)) {
            is Verdict.Block -> kick(verdict.reason, pkg)
            Verdict.Pause -> {
                performGlobalAction(GLOBAL_ACTION_HOME)
                startActivity(PauseActivity.intent(this, pkg))
            }
            Verdict.Open -> if (rules.ruleFor(pkg) == Rule.LIMITED) startTiming(pkg)
        }
    }

    private fun kick(reason: String, pkg: String?) {
        stopTiming()
        siteKey = null
        performGlobalAction(GLOBAL_ACTION_HOME)
        startActivity(BlockActivity.intent(this, reason, pkg))
    }

    // ---- Screen reading (settings pages and address bars only) -------------

    /** Content changes come in bursts; look once things settle. */
    private fun requestScan() {
        if (scanScheduled) return
        scanScheduled = true
        handler.postDelayed({
            scanScheduled = false
            scanNow()
        }, 400)
    }

    private fun scanNow() {
        val pkg = lastPkg ?: return
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return
        when (pkg) {
            in Protect.watched -> checkProtected(root)
            in Sites.urlBarIds -> checkSite(pkg, root)
        }
    }

    private fun checkProtected(root: AccessibilityNodeInfo) {
        if (rules.settingsUnlocked()) return
        val texts = collectTexts(root)
        if (!Protect.isDangerous(texts, appLabel, guardLabel, Apps.isDefaultLauncher(this))) return
        stopTiming()
        performGlobalAction(GLOBAL_ACTION_HOME)
        startActivity(UnlockActivity.forSettings(this))
    }

    private fun checkSite(pkg: String, root: AccessibilityNodeInfo) {
        val bar = root.findAccessibilityNodeInfosByViewId(Sites.urlBarIds.getValue(pkg)).firstOrNull() ?: return
        if (bar.isFocused) return // you're typing an address
        val host = Sites.hostOf(bar.text?.toString() ?: return)
        val appPkg = host?.let(Sites::appFor)
        if (appPkg == siteKey) return
        stopTiming()
        siteKey = appPkg
        if (appPkg == null || host == null) return

        when (val verdict = Enforcer.check(this, appPkg, rules, Sites.label(host), forSite = true)) {
            is Verdict.Block -> kick(verdict.reason, appPkg)
            else -> if (rules.ruleFor(appPkg) == Rule.LIMITED) startTiming(appPkg)
        }
    }

    private fun collectTexts(root: AccessibilityNodeInfo): List<String> {
        val out = ArrayList<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var seen = 0
        while (queue.isNotEmpty() && seen < 600) {
            val node = queue.removeFirst()
            seen++
            node.text?.toString()?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let(out::add)
            node.contentDescription?.toString()?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let(out::add)
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
        return out
    }

    // ---- Timing -------------------------------------------------------------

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
            if (siteKey != null) {
                siteKey = null
                requestScan()
            } else {
                enforce(pkg)
            }
            return
        }
        if (rules.hasOverride(pkg)) {
            // Emergency unlock: keep counting, don't close.
            handler.postDelayed(tick, 15_000L)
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
            kick(Enforcer.limitReason(rules, policy, pkg, label) ?: "time's up for $label.", pkg)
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
        handler.removeCallbacks(modeCheck)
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
