package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.AppInfo
import app.quiet.launcher.Policy
import app.quiet.launcher.Rule

data class SettingItem(
    val title: String,
    val value: String,
    val highlight: Boolean = false,
    val onClick: () -> Unit,
)

/** A titled group of rows. */
data class SettingGroup(val title: String?, val items: List<SettingItem>)

@Composable
fun SettingsScreen(
    groups: List<SettingGroup>,
    apps: List<AppInfo>,
    policies: Map<String, Policy>,
    pendingPkgs: Set<String>,
    onOpenApp: (AppInfo) -> Unit,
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
            Text("settings", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(16.dp))
        }
        groups.forEach { group ->
            if (group.title != null) {
                item {
                    Spacer(Modifier.height(24.dp))
                    Text(group.title, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Light)
                }
            }
            items(group.items) { SettingRow(it.title, it.value, it.highlight, it.onClick) }
        }
        item {
            Spacer(Modifier.height(32.dp))
            Text("apps", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Light)
            Text("tap an app to change its rule", color = Faint, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
        }
        items(apps, key = { it.packageName }) { app ->
            val policy = policies[app.packageName] ?: Policy(Rule.ALLOWED)
            val value = policy.summary() + if (app.packageName in pendingPkgs) " · change pending" else ""
            SettingRow(app.label.lowercase(), value, policy.rule == Rule.BLOCKED) { onOpenApp(app) }
        }
    }
}

@Composable
fun SettingRow(title: String, value: String, highlight: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Light, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(16.dp))
        Text(value, color = if (highlight) Warn else Dim, fontSize = 14.sp)
    }
}
