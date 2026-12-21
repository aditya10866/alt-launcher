package app.quiet.launcher

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import app.quiet.launcher.ui.AiSettingsScreen
import app.quiet.launcher.ui.AlarmsScreen
import app.quiet.launcher.ui.AppRuleScreen
import app.quiet.launcher.ui.AskScreen
import app.quiet.launcher.ui.IntentionScreen
import app.quiet.launcher.ui.StudyScreen
import app.quiet.launcher.ui.BedtimeScreen
import app.quiet.launcher.ui.FocusScreen
import app.quiet.launcher.ui.InboxScreen
import app.quiet.launcher.ui.HomeScreen
import app.quiet.launcher.ui.Notice
import app.quiet.launcher.ui.QuietTheme
import app.quiet.launcher.ui.ReflectionScreen
import app.quiet.launcher.ui.SearchScreen
import app.quiet.launcher.ui.SettingGroup
import app.quiet.launcher.ui.SettingItem
import app.quiet.launcher.ui.SettingsScreen
import app.quiet.launcher.ui.AppIcons
import app.quiet.launcher.ui.Look
import app.quiet.launcher.ui.LookScreen
import app.quiet.launcher.ui.LookStore
import app.quiet.launcher.ui.Skins
import app.quiet.launcher.ui.Stat
import app.quiet.launcher.ui.applyWindow
import app.quiet.launcher.ui.applyBars
import androidx.compose.runtime.LaunchedEffect
import android.os.BatteryManager
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private enum class Screen {
    HOME, SEARCH, SETTINGS, APP_RULE, REFLECTION, FOCUS, BEDTIME, INBOX,
    ASK, AI_SETTINGS, STUDY, ALARMS, INTENTION, LOOK,
}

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
    private var focus by mutableStateOf<Focus.State?>(null)
    private var bedtime by mutableStateOf(Bedtime.Config())
    private var held by mutableStateOf(emptyList<Inbox.Held>())
    private var inboxOn by mutableStateOf(false)
    private var askQuery by mutableStateOf("")
    private var aiConfig by mutableStateOf(AiConfig(Provider.GEMINI, "", "", ""))
    private var nudgesOn by mutableStateOf(true)
    private var cards by mutableStateOf(emptyList<Cards.Card>())
    private var alarms by mutableStateOf(emptyList<Alarms.Alarm>())
    private var intention by mutableStateOf<String?>(null)
    private var look by mutableStateOf(Look())
    private var stats by mutableStateOf(emptyList<Stat>())

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private var updateStatus by mutableStateOf("build ${BuildConfig.VERSION_CODE} · tap to check")
    private var availableUpdate: Updater.Release? = null
    private var updateBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rules = RuleStore(this)
        journal = Journal(this)
        look = LookStore.load(this)
        applyWindow(this, look, allowWallpaper = true)
        setContent {
            // Only home itself is see-through; search, settings and the rest are solid.
            val home = screen == Screen.HOME
            LaunchedEffect(home, look) { applyBars(this@MainActivity, look, overWallpaper = home && look.wallpaper) }
            QuietTheme(look, wallpaper = home) { Content() }
        }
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
        rules.syncKnownApps(apps.map { it.packageName })
        focus = Focus.current(this)
        bedtime = Bedtime.config(this)
        inboxOn = Inbox.enabled(this) && Inbox.listenerGranted(this)
        held = if (inboxOn) Inbox.all(this) else emptyList()
        aiConfig = Ai.config(this)
        nudgesOn = Ai.nudgesOn(this)
        cards = Cards.all(this)
        alarms = Alarms.all(this)
        intention = Today.intention(this)
        Schedules.rescheduleAll(this)
        notices = buildNotices()
        stats = buildStats()
        AppIcons.clear()
    }

    private fun changeLook(new: Look) {
        look = new
        LookStore.save(this, new)
        applyWindow(this, new, allowWallpaper = true)
    }

    /** The small numbers the "stats" look option shows on home. */
    private fun buildStats(): List<Stat> = buildList {
        add(Stat("${Focus.studyToday(this@MainActivity)}m", "focus today") { screen = Screen.FOCUS })
        val due = cards.count { it.due <= System.currentTimeMillis() }
        add(Stat("$due", "cards due") { screen = Screen.STUDY })
        Defaults.policies.filter { it.value.rule == Rule.LIMITED }.keys.firstOrNull()?.let { pkg ->
            val policy = rules.policyFor(pkg)
            if (policy.rule == Rule.LIMITED) {
                val left = Enforcer.remainingTodayMs(rules, policy, pkg) / 60_000
                add(Stat("${left}m", "${Apps.label(this@MainActivity, pkg).lowercase()} left"))
            }
        }
        val battery = (getSystemService(BATTERY_SERVICE) as BatteryManager)
            .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (battery in 0..100) add(Stat("$battery%", "battery"))
    }

    private fun buildNotices(): List<Notice> = buildList {
        intention?.let { add(Notice("today: $it", bright = true) { screen = Screen.INTENTION }) }
        focus?.let { f ->
            val min = (f.leftMs + 59_999) / 60_000
            val text = if (f.phase == Focus.Phase.FOCUS) "focus · $min min left" else "break · $min min left"
            add(Notice(text, bright = true) { screen = Screen.FOCUS })
        }
        if (Bedtime.isActive(this@MainActivity)) {
            add(Notice("bedtime until ${Bedtime.clock(bedtime.endMin)}", bright = true))
        }
        val due = cards.count { it.due <= System.currentTimeMillis() }
        if (due > 0) add(Notice("$due cards due") { screen = Screen.STUDY })
        Alarms.nextText(this@MainActivity)?.let { add(Notice(it) { screen = Screen.ALARMS }) }
        if (held.isNotEmpty()) {
            add(Notice("${held.size} held notifications", bright = true) { screen = Screen.INBOX })
        }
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
                    stats = stats,
                    dayStartMin = bedtime.endMin,
                    dayEndMin = bedtime.startMin,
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
                    onFocus = { screen = Screen.FOCUS },
                    onStudy = { screen = Screen.STUDY },
                    onDate = { screen = Screen.INTENTION },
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
                onAsk = {
                    askQuery = it
                    screen = Screen.ASK
                },
                shortcuts = listOf(
                    "focus" to { screen = Screen.FOCUS },
                    "study" to { screen = Screen.STUDY },
                    "settings" to { screen = Screen.SETTINGS },
                ),
                onClose = { screen = Screen.HOME },
            )

            Screen.LOOK -> LookScreen(
                look = look,
                sample = favorites.mapNotNull { pkg -> visible.firstOrNull { it.packageName == pkg } },
                onChange = ::changeLook,
                onClose = { screen = Screen.SETTINGS },
            )

            Screen.ASK -> AskScreen(
                initial = askQuery,
                ready = aiConfig.ready,
                providerLabel = aiConfig.provider.label,
                ask = { turns -> Assistant.ask(this, turns) },
                onSetup = { screen = Screen.AI_SETTINGS },
                onClose = {
                    askQuery = ""
                    screen = Screen.HOME
                },
            )

            Screen.AI_SETTINGS -> AiSettingsScreen(
                config = aiConfig,
                nudgesOn = nudgesOn,
                onProvider = {
                    Ai.setProvider(this, it)
                    refresh()
                },
                onSave = { model, key, baseUrl ->
                    Ai.setModel(this, aiConfig.provider, model)
                    if (key != null) Ai.setKey(this, aiConfig.provider, key)
                    if (aiConfig.provider == Provider.OPENAI) Ai.setBaseUrl(this, baseUrl)
                    refresh()
                },
                onNudges = {
                    Ai.setNudges(this, it)
                    refresh()
                },
                test = { Ai.chat(this, "Reply with one short sentence.", listOf(Ai.Turn(true, "Say hello to the user of a calm launcher.")), 100) },
                onClose = { screen = Screen.SETTINGS },
            )

            Screen.STUDY -> StudyScreen(
                cards = cards,
                aiReady = aiConfig.ready,
                onAnswer = { card, knew ->
                    Cards.answer(this, card, knew)
                    cards = Cards.all(this)
                },
                onAdd = { deck, q, a ->
                    Cards.add(this, deck, listOf(q to a))
                    cards = Cards.all(this)
                },
                onGenerate = { deck, material ->
                    Assistant.makeCards(this, material).map { made ->
                        Cards.add(this, deck, made)
                        cards = Cards.all(this)
                        made.size
                    }
                },
                onDeleteDeck = { deck ->
                    Cards.deleteDeck(this, deck)
                    cards = Cards.all(this)
                    toast("deleted $deck")
                },
                onFocus = { screen = Screen.FOCUS },
                onClose = {
                    refresh()
                    screen = Screen.HOME
                },
            )

            Screen.ALARMS -> AlarmsScreen(
                alarms = alarms,
                canSchedule = Alarms.canSchedule(this),
                onSave = {
                    Alarms.upsert(this, it)
                    alarms = Alarms.all(this)
                },
                onDelete = {
                    Alarms.delete(this, it)
                    alarms = Alarms.all(this)
                },
                onClose = {
                    refresh()
                    screen = Screen.HOME
                },
            )

            Screen.INTENTION -> IntentionScreen(
                current = intention.orEmpty(),
                onSave = {
                    Today.setIntention(this, it)
                    refresh()
                    screen = Screen.HOME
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

            Screen.FOCUS -> FocusScreen(
                state = focus,
                recentSubjects = Focus.recentSubjects(this),
                studiedTodayMin = Focus.studyToday(this),
                onStart = { minutes, subject ->
                    askForNotifications()
                    Focus.start(this, minutes, subject)
                    refresh()
                },
                onStop = {
                    Focus.stop(this)
                    refresh()
                },
                onPhaseOver = { refresh() },
                onClose = { screen = Screen.HOME },
            )

            Screen.BEDTIME -> BedtimeScreen(
                current = bedtime,
                pending = Bedtime.pending(this),
                grayscaleReady = Grayscale.canControl(this),
                onSave = { config ->
                    val result = Bedtime.request(this, config)
                    refresh()
                    when (result) {
                        RuleStore.Change.Applied -> "saved."
                        is RuleStore.Change.Delayed -> "that's looser, so it starts ${formatTime(result.applyAt)}."
                    }
                },
                onCancelPending = {
                    Bedtime.cancelPending(this)
                    refresh()
                },
                onClose = { screen = Screen.SETTINGS },
            )

            Screen.INBOX -> InboxScreen(
                held = held,
                onOpenApp = { pkg ->
                    Inbox.removeApp(this, pkg)
                    screen = Screen.HOME
                    Apps.open(this, pkg)
                },
                onClearAll = {
                    Inbox.clear(this)
                    refresh()
                    screen = Screen.HOME
                },
                onClose = { screen = Screen.HOME },
            )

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
                SettingItem("look", "${Skins.byId(look.skin)?.name ?: look.skin} · skins, fonts, layout") { screen = Screen.LOOK },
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
        SettingGroup(
            title = "tools",
            items = listOf(
                SettingItem(
                    "assistant",
                    if (aiConfig.ready) "${aiConfig.provider.label} · ${aiConfig.model}" else "not set up, tap",
                    !aiConfig.ready,
                ) { screen = Screen.AI_SETTINGS },
                SettingItem("alarms", Alarms.nextText(this).orEmpty().ifEmpty { "${alarms.count { it.on }} on" }) { screen = Screen.ALARMS },
                SettingItem("study cards", "${cards.size} cards") { screen = Screen.STUDY },
            ),
        ),
        SettingGroup(
            title = "calm",
            items = listOf(
                SettingItem("bedtime", bedtime.summary()) { screen = Screen.BEDTIME },
                SettingItem(
                    "hold notifications",
                    when {
                        !Inbox.enabled(this) -> "off"
                        !Inbox.listenerGranted(this) -> "needs access, tap"
                        else -> "on · home apps still ring"
                    },
                    Inbox.enabled(this) && !Inbox.listenerGranted(this),
                ) {
                    when {
                        !Inbox.enabled(this) -> {
                            Inbox.setEnabled(this, true)
                            askForNotifications()
                            if (!Inbox.listenerGranted(this)) openListenerSettings()
                        }
                        !Inbox.listenerGranted(this) -> openListenerSettings()
                        else -> Inbox.setEnabled(this, false)
                    }
                    refresh()
                },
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
        Focus.studyLastDays(this@MainActivity, 7).entries.sortedByDescending { it.value }.forEach { (subject, min) ->
            add("focused on $subject" to "${min / 60} h ${min % 60} min")
        }
        add("focus rounds finished" to "${journal.count(Journal.Event.FOCUS_DONE)}")
        add("focus rounds stopped early" to "${journal.count(Journal.Event.FOCUS_ENDED_EARLY)}")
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

    private fun askForNotifications() {
        if (!Notifier.canPost(this) && android.os.Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun openListenerSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        toast("turn on \"Quiet\" so it can hold notifications")
    }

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
