package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One quiet page a week: what happened, and the reasons you gave. */
@Composable
fun ReflectionScreen(
    title: String,
    stats: List<Pair<String, String>>,
    reasons: List<String>,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 32.dp),
        contentPadding = PaddingValues(vertical = 48.dp),
    ) {
        item {
            Text(title, color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
            Text("the last 7 days", color = Faint, fontSize = 13.sp)
            Spacer(Modifier.height(24.dp))
        }
        items(stats) { (label, value) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(label, color = Dim, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(16.dp))
                Text(value, color = Ink, fontSize = 16.sp)
            }
        }
        if (reasons.isNotEmpty()) {
            item {
                Spacer(Modifier.height(32.dp))
                Text("why you opened things", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Light)
                Spacer(Modifier.height(8.dp))
            }
            items(reasons) { Text(it, color = Dim, fontSize = 14.sp, modifier = Modifier.padding(vertical = 4.dp)) }
        }
    }
}
