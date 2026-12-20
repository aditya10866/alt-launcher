package app.quiet.launcher

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.quiet.launcher.ui.AppRuleScreen
import app.quiet.launcher.ui.HomeScreen
import app.quiet.launcher.ui.Notice
import app.quiet.launcher.ui.QuietTheme
import app.quiet.launcher.ui.ReflectionScreen
import app.quiet.launcher.ui.SearchScreen
import app.quiet.launcher.ui.SettingGroup
import app.quiet.launcher.ui.SettingItem
import app.quiet.launcher.ui.SettingsScreen
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private enum class Screen { HOME, SEARCH, SETTINGS, APP_RULE, REFLECTION }

class MainActivity : ComponentActivity() {

    private lateinit var rules: RuleStore
    private lateinit var journal: Journal

    private var screen by mutableStateOf(Screen.HOME)
    private var apps by mutableStateOf(emptyList<AppInfo>())
    private var policies by mutableStateOf(emptyMap<String, Policy>())
    private var pendingPkgs by mutableStateOf(emptySet<String>())
    private var favorites by mutableStateOf(emptyList<String>())
    private var notices by mutableStateOf(emptyList<Notice>())
    private var guardOn by mutableStateOf(true)
    private var isDefault by mutableStateOf(true)
    private var adminOn by mutableStateOf(false)
    private var selectedApp by mutableStateOf<AppInfo?>(null)

    private var updateStatus by mutableStateOf("build ${BuildConfig.VERSION_CODE} · tap to check")
    private var availableUpdate: Updater.Release? = null
    private var updateBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rules = RuleStore(this)
        journal = Journal(this)
        setContent { QuietTheme { Content() } }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    /** Pressing the home button while already home returns to the main screen. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        screen = Screen.HOME
    }

    private fun refresh() {
        apps = Apps.load(this)
        policies = apps.associate { it.packageName to rules.policyFor(it.packageName) }
        pendingPkgs = apps.filter { rules.pendingFor(it.packageName) != null }.map { it.packageName }.toSet()
        favorites = rules.favorites()
        guardOn = GuardService.isEnabled(this)
        isDefault = Apps.isDefaultLauncher(this)
        adminOn = AdminReceiver.isActive(this)
        notices = buildNotices()
    }

    private fun buildNotices(): List<Notice> = buildList {
        apps.mapNotNull { Enforcer.statusLine(rules, it.packageName, it.label) }.forEach { add(Notice(it)) }
        if (rules.reflectionDue()) {
            add(Notice("your week is ready, tap to read", bright = true) { screen = Screen.REFLECTION })
        }
    }

    @Composable
    private fun Content() {
        val visible = apps.filter { policies[it.packageName]?.rule != Rule.BLOCKED }

        when (screen) {
            Screen.HOME -> {
                BackHandler { /* home is the bottom: nowhere to go back to */ }
                val byPkg = visible.associateBy { it.packageName }
                HomeScreen(
                    favorites = favorites.mapNotNull { byPkg[it] },
                    notices = notices,
                    setupWarning = when {
                        !isDefault -> "not your home screen yet, tap to set"
                        !guardOn -> "guard is off, tap to turn on"
                        else -> null
                    },
                    onFixSetup = { if (!isDefault) openHomeSettings() else openGuardSettings() },
                    onOpen = { Apps.open(this, it.packageName) },
                    onRemoveFavorite = {
                        rules.removeFavorite(it.packageName)
                        favorites = rules.favorites()
                        toast("removed ${it.label.lowercase()} from home")
                    },
                    onSearch = { screen = Screen.SEARCH },
                    onSettings = { screen = Screen.SETTINGS },
                )
            }

            Screen.SEARCH -> SearchScreen(
                apps = visible,
                onOpen = {
                    screen = Screen.HOME
                    Apps.open(this, it.packageName)
                },
                onPin = {
                    if (rules.addFavorite(it.packageName)) {
                        favorites = rules.favorites()
                        toast("pinned ${it.label.lowercase()}")
                    } else {
                        toast("home is full (${Defaults.MAX_FAVORITES} apps). long-press one there to remove it")
                    }
                },
                onClose = { screen = Screen.HOME },
            )

            Screen.SETTINGS -> SettingsScreen(
                groups = settingGroups(),
                apps = apps,
                policies = policies,
                pendingPkgs = pendingPkgs,
                onOpenApp = {
                    selectedApp = it
                    screen = Screen.APP_RULE
                },
                onClose = { screen = Screen.HOME },
            )

            Screen.APP_RULE -> {
                val app = selectedApp ?: run { screen = Screen.SETTINGS; return }
                AppRuleScreen(
                    app = app,
                    current = policies[app.packageName] ?: rules.policyFor(app.packageName),
                    pending = rules.pendingFor(app.packageName).takeIf { app.packageName in pendingPkgs },
                    onSave = { policy ->
                        val result = rules.requestPolicy(app.packageName, policy)
                        refresh()
                        when (result) {
                            RuleStore.Change.Applied -> "saved."
                            is RuleStore.Change.Delayed -> "that's looser, so it starts ${formatTime(result.applyAt)}."
                        }
                    },
                    onCancelPending = {
                        rules.clearPending(app.packageName)
                        refresh()
                    },
                    onClose = { screen = Screen.SETTINGS },
                )
            }

            Screen.REFLECTION -> {
                rules.markReflectionSeen()
                ReflectionScreen(
                    title = "your week",
                    stats = reflectionStats(),
                    reasons = journal.reasons().take(12),
                    onClose = {
                        notices = buildNotices()
                        screen = Screen.HOME
                    },
                )
            }
        }
    }

    private fun settingGroups(): List<SettingGroup> = listOf(
        SettingGroup(
            title = null,
            items = listOf(
                SettingItem("home screen", if (isDefault) "set" else "tap to set", !isDefault, ::openHomeSettings),
                SettingItem("guard", if (guardOn) "on" else "off, tap to turn on", !guardOn, ::openGuardSettings),
                SettingItem(
                    "uninstall protection",
                    if (adminOn) "on" else "off, tap to turn on",
                    !adminOn,
                ) {
                    if (adminOn) toast("to remove it: Settings → Security → Device admin apps (protected)")
                    else startActivity(AdminReceiver.requestIntent(this))
                },
                SettingItem("your week", "tap to read") { screen = Screen.REFLECTION },
                SettingItem("updates", updateStatus, updateStatus.contains("available"), ::onUpdateTapped),
            ),
        ),
    )

    private fun reflectionStats(): List<Pair<String, String>> = buildList {
        val usage = rules.usageLastDays(7)
        usage.entries.sortedByDescending { it.value }.forEach { (pkg, ms) ->
            add(Apps.label(this@MainActivity, pkg).lowercase() to "${ms / 60_000} min")
        }
        add("times blocked" to "${journal.count(Journal.Event.BLOCKED)}")
        add("paused, then opened" to "${journal.count(Journal.Event.PAUSE_OPENED)}")
        add("paused, then turned back" to "${journal.count(Journal.Event.PAUSE_TURNED_BACK)}")
        add("emergency unlocks" to "${journal.count(Journal.Event.EMERGENCY_UNLOCK)}")
        add("settings unlocks" to "${journal.count(Journal.Event.SETTINGS_UNLOCK)}")
    }

    private fun onUpdateTapped() {
        if (updateBusy) return
        updateBusy = true
        lifecycleScope.launch {
            try {
                val ready = availableUpdate
                if (ready != null) {
                    updateStatus = "downloading…"
                    runCatching { Updater.install(this@MainActivity, ready) }
                        .onSuccess { updateStatus = "confirm the install" }
                        .onFailure { updateStatus = "download failed, tap to retry" }
                } else {
                    updateStatus = "checking…"
                    val latest = Updater.latest()
                    updateStatus = when {
                        latest == null -> "couldn't check, tap to retry"
                        latest.versionCode > BuildConfig.VERSION_CODE -> {
                            availableUpdate = latest
                            "build ${latest.versionCode} available, tap to install"
                        }
                        else -> "up to date (build ${BuildConfig.VERSION_CODE})"
                    }
                }
            } finally {
                updateBusy = false
            }
        }
    }

    private fun formatTime(at: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(at)).lowercase()

    private fun openHomeSettings() {
        startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    private fun openGuardSettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        if (!guardOn) toast("open \"Quiet guard\" and turn it on")
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    }
}
