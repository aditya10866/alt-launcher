package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import app.quiet.launcher.Alarms
import app.quiet.launcher.Bedtime

/** Alarm list and editor. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AlarmsScreen(
    alarms: List<Alarms.Alarm>,
    canSchedule: Boolean,
    onSave: (Alarms.Alarm) -> Unit,
    onDelete: (Int) -> Unit,
    onClose: () -> Unit,
) {
    var editing by remember { mutableStateOf<Alarms.Alarm?>(null) }
    BackHandler { if (editing != null) editing = null else onClose() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 48.dp),
    ) {
        val e = editing
        if (e == null) {
            Text("alarms", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
            Text("tap to switch on or off. hold to edit.", color = Faint, fontSize = 13.sp)
            if (!canSchedule) Text("alarms need permission: settings → apps → quiet → alarms & reminders", color = Warn, fontSize = 13.sp)
            Spacer(Modifier.height(24.dp))
            alarms.forEach { a ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(onClick = { onSave(a.copy(on = !a.on)) }, onLongClick = { editing = a })
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Bedtime.clock(a.minuteOfDay), color = if (a.on) Ink else Faint, fontSize = 36.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.width(16.dp))
                    Text(a.daysText() + if (a.on) "" else " · off", color = if (a.on) Dim else Faint, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("+ alarm", color = Ink, fontSize = 20.sp, modifier = Modifier.clickable { editing = Alarms.Alarm(id = 0, minuteOfDay = 7 * 60) }.padding(vertical = 8.dp))
        } else {
            var draft by remember(e) { mutableStateOf(e) }
            Text(if (e.id == 0) "new alarm" else "edit alarm", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(24.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("−", color = Ink, fontSize = 30.sp, modifier = Modifier.clickable { draft = draft.copy(minuteOfDay = (draft.minuteOfDay - 5 + 1440) % 1440) }.padding(horizontal = 14.dp))
                Text(Bedtime.clock(draft.minuteOfDay), color = Ink, fontSize = 48.sp, fontWeight = FontWeight.Light, textAlign = TextAlign.Center, modifier = Modifier.width(150.dp))
                Text("+", color = Ink, fontSize = 30.sp, modifier = Modifier.clickable { draft = draft.copy(minuteOfDay = (draft.minuteOfDay + 5) % 1440) }.padding(horizontal = 14.dp))
            }
            Row {
                Text("−1 h", color = Dim, fontSize = 15.sp, modifier = Modifier.clickable { draft = draft.copy(minuteOfDay = (draft.minuteOfDay - 60 + 1440) % 1440) }.padding(14.dp))
                Spacer(Modifier.width(120.dp))
                Text("+1 h", color = Dim, fontSize = 15.sp, modifier = Modifier.clickable { draft = draft.copy(minuteOfDay = (draft.minuteOfDay + 60) % 1440) }.padding(14.dp))
            }
            val sleepBy = Alarms.sleepSuggestions(draft.minuteOfDay).joinToString(", ") { Bedtime.clock(it) }
            Text("to wake between sleep cycles, fall asleep around $sleepBy", color = Faint, fontSize = 13.sp)

            Spacer(Modifier.height(20.dp))
            Row {
                listOf("m", "t", "w", "t", "f", "s", "s").forEachIndexed { i, d ->
                    val on = draft.days and (1 shl i) != 0
                    Text(
                        d,
                        color = if (on) Ink else Faint,
                        fontSize = 20.sp,
                        modifier = Modifier.clickable { draft = draft.copy(days = draft.days xor (1 shl i)) }.padding(end = 18.dp, top = 6.dp, bottom = 6.dp),
                    )
                }
            }
            Text(draft.daysText(), color = Dim, fontSize = 13.sp)

            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("problems to solve", color = Dim, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("−", color = Ink, fontSize = 24.sp, modifier = Modifier.clickable { draft = draft.copy(challenge = (draft.challenge - 1).coerceAtLeast(0)) }.padding(horizontal = 12.dp))
                Text("${draft.challenge}", color = Ink, fontSize = 18.sp)
                Text("+", color = Ink, fontSize = 24.sp, modifier = Modifier.clickable { draft = draft.copy(challenge = (draft.challenge + 1).coerceAtMost(5)) }.padding(horizontal = 12.dp))
            }
            Toggle("gentle start (volume rises over a minute)", draft.gentle) { draft = draft.copy(gentle = it) }
            Toggle("\"still up?\" check ${Alarms.WAKE_CHECK_MINUTES} min later", draft.wakeCheck) { draft = draft.copy(wakeCheck = it) }

            Spacer(Modifier.height(24.dp))
            Row {
                Text("save", color = Ink, fontSize = 20.sp, modifier = Modifier.clickable { onSave(draft.copy(on = true)); editing = null }.padding(end = 32.dp, top = 8.dp, bottom = 8.dp))
                if (e.id != 0) Text("delete", color = Warn, fontSize = 20.sp, modifier = Modifier.clickable { onDelete(e.id); editing = null }.padding(vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 10.dp)) {
        Text(label, color = Dim, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(if (on) "on" else "off", color = if (on) Ink else Faint, fontSize = 16.sp)
    }
}
