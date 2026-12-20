package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.AppInfo

/**
 * No app drawer to scroll through: nothing shows until you type,
 * so you only open what you came for.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    apps: List<AppInfo>,
    onOpen: (AppInfo) -> Unit,
    onPin: (AppInfo) -> Unit,
    onAsk: ((String) -> Unit)?,
    onClose: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(onBack = onClose)

    val q = query.trim()
    val results = if (q.isEmpty()) emptyList() else apps
        .filter { it.label.contains(q, ignoreCase = true) }
        .sortedBy { !it.label.startsWith(q, ignoreCase = true) }
        .take(8)

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 32.dp, vertical = 48.dp)
    ) {
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Light),
            cursorBrush = SolidColor(Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                val first = results.firstOrNull()
                if (first != null) onOpen(first) else if (q.isNotEmpty()) onAsk?.invoke(q)
            }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focus),
            decorationBox = { field ->
                Box {
                    if (query.isEmpty()) {
                        Text("type an app name", color = Faint, fontSize = 28.sp, fontWeight = FontWeight.Light)
                    }
                    field()
                }
            },
        )

        Spacer(Modifier.height(24.dp))

        results.forEach { app ->
            Text(
                app.label.lowercase(),
                color = Ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onOpen(app) },
                        onLongClick = { onPin(app) },
                    )
                    .padding(vertical = 10.dp),
            )
        }

        if (results.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("long-press to pin to home", color = Faint, fontSize = 13.sp)
        }
        if (q.isNotEmpty() && onAsk != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                "ask: $q",
                color = Dim,
                fontSize = 18.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = { onAsk(q) })
                    .padding(vertical = 10.dp),
            )
        }
    }
}
