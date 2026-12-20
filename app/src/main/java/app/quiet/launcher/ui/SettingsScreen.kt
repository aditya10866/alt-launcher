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
import app.quiet.launcher.Rule

@Composable
fun SettingsScreen(
    apps: List<AppInfo>,
    rules: Map<String, Rule>,
    isDefault: Boolean,
    guardOn: Boolean,
    onSetDefault: () -> Unit,
    onOpenGuardSettings: () -> Unit,
    onCycleRule: (AppInfo) -> Unit,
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
            Spacer(Modifier.height(24.dp))
        }
        item {
            SettingRow("home screen", if (isDefault) "set" else "tap to set", !isDefault, onSetDefault)
        }
        item {
            SettingRow("guard", if (guardOn) "on" else "off, tap to turn on", !guardOn, onOpenGuardSettings)
        }
        item {
            Spacer(Modifier.height(32.dp))
            Text("apps", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Light)
            Text("tap to change: allowed → pause first → blocked", color = Faint, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
        }
        items(apps, key = { it.packageName }) { app ->
            val rule = rules[app.packageName] ?: Rule.ALLOWED
            SettingRow(app.label.lowercase(), rule.label, rule == Rule.BLOCKED) { onCycleRule(app) }
        }
    }
}

@Composable
private fun SettingRow(title: String, value: String, highlight: Boolean, onClick: () -> Unit) {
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
