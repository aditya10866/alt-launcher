package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.AppInfo

/**
 * By default there's no app drawer to scroll through: nothing shows until you type,
 * so you only open what you came for. The "full list" look option turns the list on.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SearchScreen(
    apps: List<AppInfo>,
    onOpen: (AppInfo) -> Unit,
    onPin: (AppInfo) -> Unit,
    onAsk: ((String) -> Unit)?,
    shortcuts: List<Pair<String, () -> Unit>> = emptyList(),
    onClose: () -> Unit,
) {
    val look = CurrentLook
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(onBack = onClose)

    val q = query.trim()
    val results = when {
        q.isNotEmpty() -> apps
            .filter { it.label.contains(q, ignoreCase = true) }
            .sortedBy { !it.label.startsWith(q, ignoreCase = true) }
            .take(8)
        look.drawer -> apps
        else -> emptyList()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(horizontal = 32.dp, vertical = 48.dp)
    ) {
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Light),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                val first = results.firstOrNull().takeIf { q.isNotEmpty() }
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

        LazyColumn(Modifier.weight(1f)) {
            items(results, key = { it.packageName }) { app ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onOpen(app) },
                            onLongClick = { onPin(app) },
                        )
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app.packageName, 26.dp)
                    Text(look.label(app.label), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Light)
                }
            }
            if (results.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    Text("long-press to pin to home", color = Faint, fontSize = 13.sp)
                }
            }
            if (q.isNotEmpty() && onAsk != null) {
                item {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "ask: $q",
                        color = Dim,
                        fontSize = 18.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onAsk(q) }
                            .padding(vertical = 10.dp),
                    )
                }
            }
        }

        if (q.isEmpty() && shortcuts.isNotEmpty()) {
            Row(Modifier.fillMaxWidth()) {
                shortcuts.forEachIndexed { i, (name, action) ->
                    if (i > 0) Spacer(Modifier.width(24.dp))
                    Text(
                        look.label(name),
                        color = Dim,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .clickable(onClick = action)
                            .padding(vertical = 12.dp),
                    )
                }
            }
        }
    }
}
