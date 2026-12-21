package app.quiet.launcher

import android.content.Context
import android.content.Intent
import android.os.Bundle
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
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch

/** A short wait plus "why?" before an app you want to use less. */
class PauseActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: run { finish(); return }
        val label = Apps.label(this, pkg).lowercase()
        val store = RuleStore(this)
        val policy = store.policyFor(pkg)
        val note = if (policy.rule == Rule.LIMITED) {
            val left = (Enforcer.remainingTodayMs(store, policy, pkg) + 59_999) / 60_000
            "$left min left today. ${minOf(left, policy.sessionMinutes.toLong())} min max this time."
        } else null

        val canNudge = Ai.config(this).ready && Ai.nudgesOn(this)

        applyWindow(this, LookStore.load(this))
        setContent {
            QuietTheme {
                PauseScreen(
                    label = label,
                    note = note,
                    askAi = if (canNudge) { reason -> Assistant.nudge(this, label, reason) } else null,
                    onOpen = { reason ->
                        Journal(this).apply {
                            log(Journal.Event.PAUSE_OPENED)
                            addReason(label, reason)
                        }
                        RuleStore(this).approve(pkg)
                        Apps.launchDirect(this, pkg)
                        finish()
                    },
                    onCancel = {
                        Journal(this).log(Journal.Event.PAUSE_TURNED_BACK)
                        Apps.goHome(this)
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_PKG = "pkg"

        fun intent(context: Context, pkg: String): Intent =
            Intent(context, PauseActivity::class.java)
                .putExtra(EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}

@Composable
private fun PauseScreen(
    label: String,
    note: String?,
    askAi: (suspend (String) -> Result<String>)?,
    onOpen: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var aiNote by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var secondsLeft by remember { mutableIntStateOf(Defaults.PAUSE_SECONDS) }
    var reason by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft--
        }
    }
    BackHandler(onBack = onCancel)

    val ready = secondsLeft == 0 && reason.trim().length >= 3

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("take a breath.", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(8.dp))
        Text(
            if (secondsLeft > 0) "$secondsLeft" else " ",
            color = Dim,
            fontSize = 64.sp,
            fontWeight = FontWeight.Light,
        )
        Spacer(Modifier.height(24.dp))
        if (note != null) {
            Text(note, color = Dim, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
        }
        Text("why are you opening $label?", color = Dim, fontSize = 18.sp)
        Spacer(Modifier.height(12.dp))
        BasicTextField(
            value = reason,
            onValueChange = { reason = it },
            textStyle = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 20.sp)),
            cursorBrush = SolidColor(Ink),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { field ->
                Box {
                    if (reason.isEmpty()) Text("to…", color = Faint, fontSize = 20.sp)
                    field()
                }
            },
        )
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = Faint)
        if (askAi != null) {
            Spacer(Modifier.height(16.dp))
            val n = aiNote
            if (n == null) {
                Text(
                    "ask quiet",
                    color = if (reason.trim().length >= 3) Dim else Faint,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clickable(enabled = reason.trim().length >= 3) {
                            aiNote = "…"
                            scope.launch { aiNote = askAi(reason).fold({ it }, { "couldn't ask: ${it.message}" }) }
                        }
                        .padding(vertical = 8.dp),
                )
            } else {
                Text(n, color = Ink, fontSize = 16.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
        Spacer(Modifier.height(48.dp))
        Row {
            Text(
                "never mind",
                color = Ink,
                fontSize = 18.sp,
                modifier = Modifier
                    .clickable(onClick = onCancel)
                    .padding(vertical = 12.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                "open $label",
                color = if (ready) Ink else Faint,
                fontSize = 18.sp,
                modifier = Modifier
                    .clickable(enabled = ready) { onOpen(reason) }
                    .padding(vertical = 12.dp),
            )
        }
    }
}
