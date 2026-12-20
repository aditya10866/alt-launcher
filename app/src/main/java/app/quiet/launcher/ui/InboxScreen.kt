package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.Inbox

/** Held notifications, grouped by app. Tapping a group opens the app (its rule still applies). */
@Composable
fun InboxScreen(
    held: List<Inbox.Held>,
    onOpenApp: (String) -> Unit,
    onClearAll: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val groups = held.groupBy { it.pkg }.entries.sortedByDescending { e -> e.value.maxOf { it.at } }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 32.dp),
        contentPadding = PaddingValues(vertical = 48.dp),
    ) {
        item {
            Text("held", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
            Text(if (held.isEmpty()) "nothing waiting." else "${held.size} notifications waited for you.", color = Dim, fontSize = 14.sp)
            Spacer(Modifier.height(24.dp))
        }
        items(groups, key = { it.key }) { (pkg, list) ->
            Spacer(Modifier.height(12.dp))
            Text(
                "${list.first().app.lowercase()} · ${list.size}",
                color = Ink,
                fontSize = 20.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.fillMaxWidth().clickable { onOpenApp(pkg) }.padding(vertical = 6.dp),
            )
            list.take(4).forEach {
                Text(
                    listOf(it.title, it.text).filter { t -> t.isNotBlank() }.joinToString(": "),
                    color = Dim,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
            if (list.size > 4) Text("and ${list.size - 4} more", color = Faint, fontSize = 13.sp)
        }
        if (held.isNotEmpty()) {
            item {
                Spacer(Modifier.height(32.dp))
                Text("clear all", color = Faint, fontSize = 16.sp, modifier = Modifier.clickable(onClick = onClearAll).padding(vertical = 12.dp))
            }
        }
    }
}
