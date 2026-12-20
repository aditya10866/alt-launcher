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
import app.quiet.launcher.ui.QuietTheme
import app.quiet.launcher.ui.SearchScreen
import app.quiet.launcher.ui.SettingsScreen
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private enum class Screen { HOME, SEARCH, SETTINGS, APP_RULE }

class MainActivity : ComponentActivity() {

    private lateinit var rules: RuleStore

    private var screen by mutableStateOf(Screen.HOME)
    private var apps by mutableStateOf(emptyList<AppInfo>())
    private var policies by mutableStateOf(emptyMap<String, Policy>())
    private var pendingPkgs by mutableStateOf(emptySet<String>())
    private var favorites by mutableStateOf(emptyList<String>())
    private var statusLines by mutableStateOf(emptyList<String>())
    private var guardOn by mutableStateOf(true)
    private var isDefault by mutableStateOf(true)
    private var selectedApp by mutableStateOf<AppInfo?>(null)

    private var updateStatus by mutableStateOf("build ${BuildConfig.VERSION_CODE} · tap to check")
    private var availableUpdate: Updater.Release? = null
    private var updateBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rules = RuleStore(this)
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
        statusLines = apps.mapNotNull { Enforcer.statusLine(rules, it.packageName, it.label) }
        guardOn = GuardService.isEnabled(this)
        isDefault = Apps.isDefaultLauncher(this)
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
                    statusLines = statusLines,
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
                apps = apps,
                policies = policies,
                pendingPkgs = pendingPkgs,
                isDefault = isDefault,
                guardOn = guardOn,
                updateStatus = updateStatus,
                onSetDefault = ::openHomeSettings,
                onOpenGuardSettings = ::openGuardSettings,
                onUpdate = ::onUpdateTapped,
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
                            is RuleStore.Change.Delayed ->
                                "that's looser, so it starts ${
                                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                        .format(Date(result.applyAt)).lowercase()
                                }."
                        }
                    },
                    onCancelPending = {
                        rules.clearPending(app.packageName)
                        refresh()
                    },
                    onClose = { screen = Screen.SETTINGS },
                )
            }
        }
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

    private fun openHomeSettings() {
        startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    private fun openGuardSettings() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        toast("open \"Quiet guard\" and turn it on")
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }
}
