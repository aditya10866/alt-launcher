package app.quiet.launcher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.ui.Dim
import app.quiet.launcher.ui.Faint
import app.quiet.launcher.ui.Ink
import app.quiet.launcher.ui.Bg
import app.quiet.launcher.ui.LookStore
import app.quiet.launcher.ui.QuietTheme
import app.quiet.launcher.ui.applyWindow
import kotlinx.coroutines.delay

/**
 * The deliberate way past a limit: wait, then type a sentence.
 * - Settings mode: unlocks protected settings screens for a few minutes.
 * - Emergency mode (with a package): opens a blocked or limited app for a few
 *   minutes, a limited number of times a week.
 */
class UnlockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PKG)
        val store = RuleStore(this)
        val journal = Journal(this)
        val leave = { Apps.goHome(this); finish() }

        applyWindow(this, LookStore.load(this))
        setContent {
            QuietTheme {
                if (pkg == null) {
                    UnlockScreen(
                        title = "settings are protected.",
                        body = "this screen can switch off your limits. wait, then type the sentence " +
                            "to unlock settings for ${Defaults.SETTINGS_UNLOCK_MINUTES} minutes.",
                        waitSeconds = Defaults.SETTINGS_UNLOCK_WAIT_SECONDS,
                        phrase = Defaults.SETTINGS_UNLOCK_PHRASE,
                        action = "unlock settings",
                        available = true,
                        onUnlock = {
                            store.unlockSettings(Defaults.SETTINGS_UNLOCK_MINUTES)
                            journal.log(Journal.Event.SETTINGS_UNLOCK)
                            toast("settings unlocked for ${Defaults.SETTINGS_UNLOCK_MINUTES} minutes")
                            finish()
                        },
                        onCancel = leave,
                    )
                } else {
                    val label = Apps.label(this, pkg).lowercase()
                    val left = Defaults.EMERGENCY_PER_WEEK - journal.count(Journal.Event.EMERGENCY_UNLOCK, 7)
                    UnlockScreen(
                        title = "emergency unlock",
                        body = if (left > 0) {
                            "$label for ${Defaults.EMERGENCY_MINUTES} minutes. $left of ${Defaults.EMERGENCY_PER_WEEK} left this week."
                        } else {
                            "no emergency unlocks left this week. they come back over the next few days."
                        },
                        waitSeconds = Defaults.EMERGENCY_WAIT_SECONDS,
                        phrase = Defaults.EMERGENCY_PHRASE,
                        action = "open $label",
                        available = left > 0,
                        onUnlock = {
                            store.setOverride(pkg, Defaults.EMERGENCY_MINUTES)
                            journal.log(Journal.Event.EMERGENCY_UNLOCK)
                            if (!Apps.launchDirect(this, pkg)) {
                                toast("unlocked for ${Defaults.EMERGENCY_MINUTES} minutes")
                            }
                            finish()
                        },
                        onCancel = leave,
                    )
                }
            }
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    companion object {
        private const val EXTRA_PKG = "pkg"

        fun forSettings(context: Context): Intent =
            Intent(context, UnlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

        fun forApp(context: Context, pkg: String): Intent =
            forSettings(context).putExtra(EXTRA_PKG, pkg)
    }
}

@Composable
private fun UnlockScreen(
    title: String,
    body: String,
    waitSeconds: Int,
    phrase: String,
    action: String,
    available: Boolean,
    onUnlock: () -> Unit,
    onCancel: () -> Unit,
) {
    var secondsLeft by remember { mutableIntStateOf(waitSeconds) }
    var typed by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
    }
    BackHandler(onBack = onCancel)
    val ready = available && secondsLeft == 0 && typed.trim().lowercase() == phrase

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(12.dp))
        Text(body, color = Dim, fontSize = 16.sp)

        if (available) {
            Spacer(Modifier.height(24.dp))
            Text(if (secondsLeft > 0) "$secondsLeft" else " ", color = Dim, fontSize = 56.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(16.dp))
            Text("type: $phrase", color = Faint, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            BasicTextField(
                value = typed,
                onValueChange = { typed = it },
                textStyle = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 18.sp)),
                cursorBrush = SolidColor(Ink),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { field ->
                    Box {
                        if (typed.isEmpty()) Text("…", color = Faint, fontSize = 18.sp)
                        field()
                    }
                },
            )
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = Faint)
        }

        Spacer(Modifier.height(40.dp))
        Row {
            Text(
                "never mind",
                color = Ink,
                fontSize = 18.sp,
                modifier = Modifier.clickable(onClick = onCancel).padding(vertical = 12.dp),
            )
            Spacer(Modifier.weight(1f))
            if (available) {
                Text(
                    action,
                    color = if (ready) Ink else Faint,
                    fontSize = 18.sp,
                    modifier = Modifier.clickable(enabled = ready, onClick = onUnlock).padding(vertical = 12.dp),
                )
            }
        }
    }
}
