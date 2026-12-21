package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Today's one thing that matters. */
@Composable
fun IntentionScreen(current: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var text by remember { mutableStateOf(current) }
    Column(
        Modifier.fillMaxSize().background(Bg).padding(32.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("today", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
        Text("what's the one thing that matters?", color = Dim, fontSize = 16.sp)
        Spacer(Modifier.height(16.dp))
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(80) },
            singleLine = true,
            textStyle = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 20.sp)),
            cursorBrush = SolidColor(Ink),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSave(text) }),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { field ->
                Box {
                    if (text.isEmpty()) Text("finish the lab report…", color = Faint, fontSize = 20.sp)
                    field()
                }
            },
        )
        HorizontalDivider(color = Faint)
        Spacer(Modifier.height(32.dp))
        Text("save", color = Ink, fontSize = 20.sp, modifier = Modifier.clickable { onSave(text) }.padding(vertical = 12.dp))
    }
}
