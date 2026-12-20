package app.quiet.launcher.ui

import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.AppInfo
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM")

/** A quiet line under the date: time left, a timer, held notifications… */
data class Notice(val text: String, val bright: Boolean = false, val onClick: (() -> Unit)? = null)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    favorites: List<AppInfo>,
    notices: List<Notice>,
    setupWarning: String?,
    onFixSetup: () -> Unit,
    onOpen: (AppInfo) -> Unit,
    onRemoveFavorite: (AppInfo) -> Unit,
    onSearch: () -> Unit,
    onFocus: () -> Unit,
    onStudy: () -> Unit,
    onDate: () -> Unit,
    onSettings: () -> Unit,
) {
    val context = LocalContext.current
    val timeFormat = remember {
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm")
    }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1_000)
        }
    }
    val openSearch by rememberUpdatedState(onSearch)

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                // Swipe up anywhere to search.
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -150f) openSearch() },
                ) { _, dy -> total += dy }
            }
            .padding(horizontal = 32.dp, vertical = 48.dp)
    ) {
        Text(
            now.format(timeFormat),
            color = Ink,
            fontSize = 64.sp,
            fontWeight = FontWeight.Light,
            // Long-press the clock for settings: out of sight, out of mind.
            modifier = Modifier.combinedClickable(onClick = {}, onLongClick = onSettings),
        )
        Text(
            now.format(DATE).lowercase(),
            color = Dim,
            fontSize = 16.sp,
            // Tap the date to set today's one thing.
            modifier = Modifier.clickable(onClick = onDate),
        )

        if (notices.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            notices.forEach { notice ->
                val click = notice.onClick
                Text(
                    notice.text,
                    color = if (notice.bright) Dim else Faint,
                    fontSize = 14.sp,
                    modifier = if (click != null) Modifier.clickable(onClick = click).padding(vertical = 2.dp) else Modifier,
                )
            }
        }

        if (setupWarning != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                setupWarning,
                color = Warn,
                fontSize = 14.sp,
                modifier = Modifier.clickable(onClick = onFixSetup),
            )
        }

        Spacer(Modifier.weight(1f))

        if (favorites.isEmpty()) {
            Text("long-press an app in search to pin it here", color = Faint, fontSize = 14.sp)
        }
        favorites.forEach { app ->
            Text(
                app.label.lowercase(),
                color = Ink,
                fontSize = 26.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onOpen(app) },
                        onLongClick = { onRemoveFavorite(app) },
                    )
                    .padding(vertical = 10.dp),
            )
        }

        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth()) {
            Text(
                "search",
                color = Dim,
                fontSize = 18.sp,
                modifier = Modifier
                    .clickable(onClick = onSearch)
                    .padding(vertical = 12.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                "study",
                color = Dim,
                fontSize = 18.sp,
                modifier = Modifier
                    .clickable(onClick = onStudy)
                    .padding(vertical = 12.dp),
            )
            Spacer(Modifier.weight(1f))
            Text(
                "focus",
                color = Dim,
                fontSize = 18.sp,
                modifier = Modifier
                    .clickable(onClick = onFocus)
                    .padding(vertical = 12.dp),
            )
        }
    }
}
