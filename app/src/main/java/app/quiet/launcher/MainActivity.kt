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
import app.quiet.launcher.ui.HomeScreen
import app.quiet.launcher.ui.QuietTheme
import app.quiet.launcher.ui.SearchScreen
import app.quiet.launcher.ui.SettingsScreen

private enum class Screen { HOME, SEARCH, SETTINGS }

class MainActivity : ComponentActivity() {

    private lateinit var rules: RuleStore

    private var screen by mutableStateOf(Screen.HOME)
    private var apps by mutableStateOf(emptyList<AppInfo>())
    private var ruleMap by mutableStateOf(emptyMap<String, Rule>())
    private var favorites by mutableStateOf(emptyList<String>())
    private var guardOn by mutableStateOf(true)
    private var isDefault by mutableStateOf(true)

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
        ruleMap = apps.associate { it.packageName to rules.ruleFor(it.packageName) }
        favorites = rules.favorites()
        guardOn = GuardService.isEnabled(this)
        isDefault = Apps.isDefaultLauncher(this)
    }

    @Composable
    private fun Content() {
        val visible = apps.filter { ruleMap[it.packageName] != Rule.BLOCKED }

        when (screen) {
            Screen.HOME -> {
                BackHandler { /* home is the bottom: nowhere to go back to */ }
                val byPkg = visible.associateBy { it.packageName }
                HomeScreen(
                    favorites = favorites.mapNotNull { byPkg[it] },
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
                rules = ruleMap,
                isDefault = isDefault,
                guardOn = guardOn,
                onSetDefault = ::openHomeSettings,
                onOpenGuardSettings = ::openGuardSettings,
                onCycleRule = {
                    val next = (ruleMap[it.packageName] ?: Rule.ALLOWED).next()
                    rules.setRule(it.packageName, next)
                    ruleMap = ruleMap + (it.packageName to next)
                },
                onClose = { screen = Screen.HOME },
            )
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
