package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import app.quiet.launcher.Bedtime
import app.quiet.launcher.Defaults

@Composable
fun BedtimeScreen(
    current: Bedtime.Config,
    pending: Pair<Bedtime.Config, Long>?,
    grayscaleReady: Boolean,
    onSave: (Bedtime.Config) -> String,
    onCancelPending: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    var draft by remember(current) { mutableStateOf(current) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 48.dp),
    ) {
        Text("bedtime", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
        Text("only home apps, calls and the clock. now: ${current.summary()}", color = Dim, fontSize = 14.sp)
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

        Text(
            if (draft.on) "on" else "off",
            color = Ink,
            fontSize = 22.sp,
            modifier = Modifier.clickable { draft = draft.copy(on = !draft.on) }.padding(vertical = 8.dp),
        )
        if (draft.on) {
            TimeStepper("from", draft.startMin) { draft = draft.copy(startMin = it) }
            TimeStepper("until", draft.endMin) { draft = draft.copy(endMin = it) }
            Spacer(Modifier.height(8.dp))
            Text(
                "grayscale: " + when {
                    !grayscaleReady -> "needs a one-time setup (see README)"
                    draft.grayscale -> "on"
                    else -> "off"
                },
                color = if (grayscaleReady) Ink else Faint,
                fontSize = 18.sp,
                modifier = Modifier
                    .clickable(enabled = grayscaleReady) { draft = draft.copy(grayscale = !draft.grayscale) }
                    .padding(vertical = 8.dp),
            )
            val sleepMin = draft.durationMin
            Text("${sleepMin / 60} h ${sleepMin % 60} min of rest", color = Faint, fontSize = 13.sp)
        }

        Spacer(Modifier.height(32.dp))
        Text(
            "save",
            color = if (draft != current) Ink else Faint,
            fontSize = 20.sp,
            modifier = Modifier.clickable(enabled = draft != current) { message = onSave(draft) }.padding(vertical = 12.dp),
        )
        message?.let { Text(it, color = Dim, fontSize = 14.sp) }
        Spacer(Modifier.height(16.dp))
        Text(
            "longer bedtimes apply right away. shorter ones, or turning it off, wait ${Defaults.LOOSEN_DELAY_HOURS} hours.",
            color = Faint,
            fontSize = 13.sp,
        )
    }
}

@Composable
fun TimeStepper(label: String, minuteOfDay: Int, onChange: (Int) -> Unit) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Dim, fontSize = 16.sp, modifier = Modifier.width(72.dp))
        Text("−", color = Ink, fontSize = 26.sp, modifier = Modifier.clickable { onChange((minuteOfDay - 15 + 1440) % 1440) }.padding(horizontal = 14.dp))
        Text(Bedtime.clock(minuteOfDay), color = Ink, fontSize = 20.sp, textAlign = TextAlign.Center, modifier = Modifier.width(84.dp))
        Text("+", color = Ink, fontSize = 26.sp, modifier = Modifier.clickable { onChange((minuteOfDay + 15) % 1440) }.padding(horizontal = 14.dp))
    }
}
