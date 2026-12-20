package app.quiet.launcher

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager

/**
 * Enforces the rules wherever an app is opened from: another launcher, a
 * notification, the recent-apps screen, a link or the Play Store.
 *
 * It only reads the package name of the app that comes to the front. It never
 * reads what is on screen (canRetrieveWindowContent is false).
 */
class GuardService : AccessibilityService() {

    private val rules by lazy { RuleStore(this) }
    private var lastPkg: String? = null
    private var ignored: Set<String> = setOf("com.android.systemui", "android")

    override fun onServiceConnected() {
        // Keyboards and the notification shade pop up over apps; they're not app switches.
        val imm = getSystemService(InputMethodManager::class.java)
        ignored = ignored + (imm?.enabledInputMethodList?.map { it.packageName } ?: emptyList())
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in ignored || pkg == lastPkg) return
        lastPkg = pkg
        if (pkg == packageName) return

        when (rules.ruleFor(pkg)) {
            Rule.BLOCKED -> {
                performGlobalAction(GLOBAL_ACTION_HOME)
                startActivity(BlockActivity.intent(this, pkg))
            }
            Rule.PAUSE -> if (!rules.hasRecentApproval(pkg)) {
                performGlobalAction(GLOBAL_ACTION_HOME)
                startActivity(PauseActivity.intent(this, pkg))
            }
            Rule.ALLOWED -> Unit
        }
    }

    override fun onInterrupt() = Unit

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
