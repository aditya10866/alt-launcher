package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.AppInfo
import app.quiet.launcher.Defaults
import app.quiet.launcher.Policy
import app.quiet.launcher.Rule
import app.quiet.launcher.hourLabel

/** Edit one app's rule. Stricter changes apply now, looser ones are delayed. */
@Composable
fun AppRuleScreen(
    app: AppInfo,
    current: Policy,
    pending: Pair<Policy, Long>?,
    onSave: (Policy) -> String,
    onCancelPending: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    var draft by remember(app.packageName, current) { mutableStateOf(current) }
    var message by remember(app.packageName) { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 48.dp)
    ) {
        Text(app.label.lowercase(), color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
        Text("now: ${current.summary()}", color = Dim, fontSize = 14.sp)

        if (pending != null) {
            val hours = ((pending.second - System.currentTimeMillis()) / 3_600_000L).coerceAtLeast(0) + 1
            Spacer(Modifier.height(8.dp))
            Text(
                "${pending.first.summary()} starts in about $hours h. tap to cancel",
                color = Warn,
                fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onCancelPending),
            )
        }

        Spacer(Modifier.height(32.dp))

        Rule.entries.forEach { rule ->
            Text(
                rule.label,
                color = if (draft.rule == rule) Ink else Faint,
                fontSize = 22.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { draft = draft.copy(rule = rule) }
                    .padding(vertical = 8.dp),
            )
        }

        if (draft.rule == Rule.LIMITED) {
            Spacer(Modifier.height(24.dp))
            Stepper(
                "a day", "${draft.dailyMinutes} min",
                onMinus = {
                    val daily = (draft.dailyMinutes - 5).coerceAtLeast(5)
                    draft = draft.copy(dailyMinutes = daily, sessionMinutes = draft.sessionMinutes.coerceAtMost(daily))
                },
                onPlus = { draft = draft.copy(dailyMinutes = (draft.dailyMinutes + 5).coerceAtMost(240)) },
            )
            Stepper(
                "each time", "${draft.sessionMinutes} min",
                onMinus = { draft = draft.copy(sessionMinutes = (draft.sessionMinutes - 5).coerceAtLeast(5)) },
                onPlus = { draft = draft.copy(sessionMinutes = (draft.sessionMinutes + 5).coerceAtMost(draft.dailyMinutes)) },
            )
            Stepper(
                "from", hourLabel(draft.windowStart),
                onMinus = { draft = draft.copy(windowStart = (draft.windowStart - 1).coerceAtLeast(0)) },
                onPlus = { draft = draft.copy(windowStart = (draft.windowStart + 1).coerceAtMost(draft.windowEnd - 1)) },
            )
            Stepper(
                "until", hourLabel(draft.windowEnd),
                onMinus = { draft = draft.copy(windowEnd = (draft.windowEnd - 1).coerceAtLeast(draft.windowStart + 1)) },
                onPlus = { draft = draft.copy(windowEnd = (draft.windowEnd + 1).coerceAtMost(24)) },
            )
        }

        Spacer(Modifier.height(32.dp))
        Text(
            "save",
            color = if (draft != current) Ink else Faint,
            fontSize = 20.sp,
            modifier = Modifier
                .clickable(enabled = draft != current) { message = onSave(draft) }
                .padding(vertical = 12.dp),
        )
        message?.let { Text(it, color = Dim, fontSize = 14.sp) }
        Spacer(Modifier.height(16.dp))
        Text(
            "stricter changes apply right away. looser ones wait ${Defaults.LOOSEN_DELAY_HOURS} hours.",
            color = Faint,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Dim, fontSize = 16.sp, modifier = Modifier.width(96.dp))
        Text("−", color = Ink, fontSize = 26.sp, modifier = Modifier.clickable(onClick = onMinus).padding(horizontal = 14.dp))
        Text(value, color = Ink, fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.width(84.dp))
        Text("+", color = Ink, fontSize = 26.sp, modifier = Modifier.clickable(onClick = onPlus).padding(horizontal = 14.dp))
    }
}
