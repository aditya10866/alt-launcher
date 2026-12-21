package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.Defaults
import app.quiet.launcher.Focus
import kotlinx.coroutines.delay

/** Start a focus round, or watch the one that's running. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusScreen(
    state: Focus.State?,
    recentSubjects: List<String>,
    studiedTodayMin: Int,
    onStart: (minutes: Int, subject: String) -> Unit,
    onStop: () -> Unit,
    onPhaseOver: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(horizontal = 32.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        if (state == null) {
            var minutes by remember { mutableIntStateOf(Defaults.FOCUS_MINUTES) }
            var subject by remember { mutableStateOf(recentSubjects.firstOrNull().orEmpty()) }

            Text("focus", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
            Text("only your home apps open until it's done.", color = Dim, fontSize = 14.sp)
            if (studiedTodayMin > 0) Text("$studiedTodayMin min focused today", color = Faint, fontSize = 13.sp)
            Spacer(Modifier.height(32.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("−", color = Ink, fontSize = 30.sp, modifier = Modifier.clickable { minutes = (minutes - 5).coerceAtLeast(5) }.padding(horizontal = 16.dp))
                Text("$minutes min", color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Light, textAlign = TextAlign.Center, modifier = Modifier.width(140.dp))
                Text("+", color = Ink, fontSize = 30.sp, modifier = Modifier.clickable { minutes = (minutes + 5).coerceAtMost(120) }.padding(horizontal = 16.dp))
            }

            Spacer(Modifier.height(24.dp))
            Text("working on", color = Dim, fontSize = 14.sp)
            BasicTextField(
                value = subject,
                onValueChange = { subject = it.take(40) },
                singleLine = true,
                textStyle = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 20.sp)),
                cursorBrush = SolidColor(Ink),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                decorationBox = { field ->
                    Box {
                        if (subject.isEmpty()) Text("math, essay, reading…", color = Faint, fontSize = 20.sp)
                        field()
                    }
                },
            )
            HorizontalDivider(color = Faint)
            if (recentSubjects.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row {
                    recentSubjects.take(4).forEach { s ->
                        Text(s, color = Faint, fontSize = 14.sp, modifier = Modifier.clickable { subject = s }.padding(end = 16.dp, top = 4.dp, bottom = 4.dp))
                    }
                }
            }

            Spacer(Modifier.height(40.dp))
            Text(
                "start",
                color = Ink,
                fontSize = 22.sp,
                modifier = Modifier.clickable { onStart(minutes, subject) }.padding(vertical = 12.dp),
            )
        } else {
            var left by remember(state) { mutableLongStateOf(state.leftMs) }
            LaunchedEffect(state) {
                while (left > 0) {
                    delay(1_000)
                    left = state.leftMs
                }
                onPhaseOver()
            }
            val focusing = state.phase == Focus.Phase.FOCUS
            Text(
                if (focusing) "round ${state.round}" + (if (state.subject.isNotBlank()) " · ${state.subject}" else "")
                else "break",
                color = Dim,
                fontSize = 16.sp,
            )
            Text(
                "%d:%02d".format(left / 60_000, left / 1_000 % 60),
                color = Ink,
                fontSize = 80.sp,
                fontWeight = FontWeight.Light,
            )
            Text(
                if (focusing) "only your home apps open right now." else "stand up, look far away, drink water.",
                color = Faint,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(48.dp))
            Text(
                if (focusing) "hold to stop early" else "skip break",
                color = Faint,
                fontSize = 14.sp,
                modifier = Modifier
                    .combinedClickable(onClick = { if (!focusing) onStop() }, onLongClick = onStop)
                    .padding(vertical = 12.dp),
            )
        }
    }
}
