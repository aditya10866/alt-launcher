package app.quiet.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

data class AppInfo(val label: String, val packageName: String)

object Apps {

    /** Every app that has an icon in a normal app drawer, sorted by name. */
    fun load(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { AppInfo(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun label(context: Context, pkg: String): String {
        val pm = context.packageManager
        return runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }
            .getOrDefault(pkg)
    }

    /** Opens an app, going through its rule first. Use this for every launch. */
    fun open(context: Context, pkg: String) {
        val rules = RuleStore(context)
        when (rules.ruleFor(pkg)) {
            Rule.BLOCKED -> context.startActivity(BlockActivity.intent(context, pkg))
            Rule.PAUSE ->
                if (rules.hasRecentApproval(pkg)) launchDirect(context, pkg)
                else context.startActivity(PauseActivity.intent(context, pkg))
            Rule.ALLOWED -> launchDirect(context, pkg)
        }
    }

    /** Opens an app without checking its rule. Only for after a rule has been satisfied. */
    fun launchDirect(context: Context, pkg: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    fun goHome(context: Context) {
        context.startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun isDefaultLauncher(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager
            .resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == context.packageName
    }
}
