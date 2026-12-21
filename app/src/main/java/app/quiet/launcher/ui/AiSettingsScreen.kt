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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.AiConfig
import app.quiet.launcher.Provider
import kotlinx.coroutines.launch

/** Choose the AI provider, model and key. */
@Composable
fun AiSettingsScreen(
    config: AiConfig,
    nudgesOn: Boolean,
    onProvider: (Provider) -> Unit,
    onSave: (model: String, key: String?, baseUrl: String) -> Unit,
    onNudges: (Boolean) -> Unit,
    test: suspend () -> Result<String>,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    var model by remember(config.provider) { mutableStateOf(config.model) }
    var key by remember(config.provider) { mutableStateOf("") }
    var baseUrl by remember(config.provider) { mutableStateOf(config.baseUrl) }
    var status by remember(config.provider) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 48.dp),
    ) {
        Text("assistant", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
        Text(
            "your question and a short summary of your day (time, focus, minutes left) go to the provider you pick. keys stay on this phone.",
            color = Faint,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(24.dp))

        Text("provider", color = Dim, fontSize = 14.sp)
        Provider.entries.forEach { p ->
            Text(
                p.label,
                color = if (p == config.provider) Ink else Faint,
                fontSize = 22.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.fillMaxWidth().clickable { onProvider(p) }.padding(vertical = 6.dp),
            )
        }

        Spacer(Modifier.height(20.dp))
        Field("model", model, { model = it }, config.provider.defaultModel)
        Field(
            label = "api key " + if (config.key.isNotBlank()) "(saved ••••${config.key.takeLast(4)})" else "(${config.provider.keyHint})",
            value = key,
            onChange = { key = it },
            hint = if (config.key.isNotBlank()) "paste a new key to replace it" else "paste your key",
            secret = true,
        )
        if (config.provider == Provider.OPENAI) {
            Field("base url", baseUrl, { baseUrl = it }, "https://api.openai.com/v1")
        }

        Spacer(Modifier.height(16.dp))
        Text(
            "save",
            color = Ink,
            fontSize = 20.sp,
            modifier = Modifier.clickable {
                onSave(model, key.takeIf { it.isNotBlank() }, baseUrl)
                key = ""
                status = "saved."
            }.padding(vertical = 10.dp),
        )
        Text(
            "test",
            color = Dim,
            fontSize = 18.sp,
            modifier = Modifier.clickable {
                status = "asking…"
                scope.launch {
                    status = test().fold({ "works: ${it.take(80)}" }, { "didn't work: ${it.message}" })
                }
            }.padding(vertical = 10.dp),
        )
        status?.let { Text(it, color = Dim, fontSize = 14.sp) }

        Spacer(Modifier.height(24.dp))
        Text(
            "a short honest note on the pause screen: " + if (nudgesOn) "on" else "off",
            color = Ink,
            fontSize = 16.sp,
            modifier = Modifier.clickable { onNudges(!nudgesOn) }.padding(vertical = 10.dp),
        )
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, hint: String, secret: Boolean = false) {
    Text(label, color = Dim, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 17.sp)),
        cursorBrush = SolidColor(Ink),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        decorationBox = { field ->
            Box {
                if (value.isEmpty()) Text(hint, color = Faint, fontSize = 17.sp)
                field()
            }
        },
    )
    HorizontalDivider(color = Faint)
}
