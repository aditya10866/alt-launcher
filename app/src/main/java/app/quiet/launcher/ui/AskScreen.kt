package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.Ai
import kotlinx.coroutines.launch

/**
 * One short conversation with the assistant. Nothing is kept afterwards and
 * it's capped at a few turns, so it can't become a feed.
 */
@Composable
fun AskScreen(
    initial: String,
    ready: Boolean,
    providerLabel: String,
    ask: suspend (List<Ai.Turn>) -> Result<String>,
    onSetup: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val turns = remember { mutableStateListOf<Ai.Turn>() }
    var input by remember { mutableStateOf(initial) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val maxTurns = 6

    fun send() {
        val q = input.trim()
        if (q.isEmpty() || busy || !ready || turns.size >= maxTurns * 2) return
        turns.add(Ai.Turn(true, q))
        input = ""
        busy = true
        error = null
        scope.launch {
            ask(turns.toList())
                .onSuccess { turns.add(Ai.Turn(false, it)) }
                .onFailure {
                    turns.removeAt(turns.lastIndex)
                    input = q
                    error = it.message ?: "couldn't reach $providerLabel"
                }
            busy = false
        }
    }

    LaunchedEffect(Unit) { if (initial.isNotBlank() && ready) send() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .imePadding()
            .padding(horizontal = 32.dp, vertical = 48.dp),
    ) {
        Text("ask", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
        Text(if (ready) "via $providerLabel. nothing is saved." else "the assistant isn't set up yet.", color = Faint, fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (!ready) {
                Text(
                    "set it up: add a gemini, claude or other api key",
                    color = Ink,
                    fontSize = 18.sp,
                    modifier = Modifier.clickable(onClick = onSetup).padding(vertical = 8.dp),
                )
            }
            if (turns.isEmpty() && ready) {
                listOf(
                    "plan my day around the one thing",
                    "explain photosynthesis simply",
                    "quiz me on world war 1",
                    "should i watch youtube now?",
                ).forEach { hint ->
                    Text(hint, color = Faint, fontSize = 16.sp, modifier = Modifier.clickable { input = hint }.padding(vertical = 6.dp))
                }
            }
            turns.forEach { t ->
                Text(
                    t.text,
                    color = if (t.fromUser) Dim else Ink,
                    fontSize = if (t.fromUser) 15.sp else 18.sp,
                    fontWeight = if (t.fromUser) FontWeight.Normal else FontWeight.Light,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            if (busy) Text("…", color = Dim, fontSize = 22.sp)
            error?.let { Text(it, color = Warn, fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp)) }
        }

        if (ready && turns.size < maxTurns * 2) {
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                textStyle = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 18.sp)),
                cursorBrush = SolidColor(Ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                decorationBox = { field ->
                    Box {
                        if (input.isEmpty()) Text(if (turns.isEmpty()) "ask anything…" else "follow up…", color = Faint, fontSize = 18.sp)
                        field()
                    }
                },
            )
            HorizontalDivider(color = Faint)
        } else if (ready) {
            Text("that's enough for one go. back to your day.", color = Faint, fontSize = 13.sp)
        }
    }
}
