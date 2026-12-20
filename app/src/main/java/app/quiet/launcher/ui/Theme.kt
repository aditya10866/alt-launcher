package app.quiet.launcher.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Ink = Color.White
val Dim = Color(0xFF8A8A8A)
val Faint = Color(0xFF3A3A3A)
val Warn = Color(0xFFD98C8C)

@Composable
fun QuietTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Color.Black,
            surface = Color.Black,
            primary = Ink,
            onPrimary = Color.Black,
            onBackground = Ink,
            onSurface = Ink,
        ),
        content = content,
    )
}
