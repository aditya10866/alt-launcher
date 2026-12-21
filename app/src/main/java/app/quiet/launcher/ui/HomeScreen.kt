package app.quiet.launcher.ui

import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.AppInfo
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM")

/** A quiet line under the date: time left, a timer, held notifications… */
data class Notice(val text: String, val bright: Boolean = false, val onClick: (() -> Unit)? = null)

/** A small number on the home screen, like "42m · focus". */
data class Stat(val value: String, val label: String, val onClick: (() -> Unit)? = null)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    favorites: List<AppInfo>,
    notices: List<Notice>,
    stats: List<Stat>,
    dayStartMin: Int,
    dayEndMin: Int,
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
    val look = CurrentLook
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
    val openSettings by rememberUpdatedState(onSettings)
    val centred = look.align == "center"
    val horizontal = if (centred) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centred) TextAlign.Center else TextAlign.Start
    val clockWeight = when (look.clockWeight) {
        "bold" -> FontWeight.Medium
        "regular" -> FontWeight.Normal
        else -> FontWeight.Light
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .pointerInput(Unit) {
                // Swipe up anywhere to search.
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -150f) openSearch() },
                ) { _, dy -> total += dy }
            }
            // Long-press empty space for settings (the clock works too, if it's shown).
            .pointerInput(Unit) { detectTapGestures(onLongPress = { openSettings() }) }
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = horizontal,
    ) {
        if (look.greeting) {
            Text(Words.greeting(now.hour), color = Dim, fontSize = 16.sp, textAlign = textAlign)
            Spacer(Modifier.height(4.dp))
        }

        val clockText = when (look.clock) {
            "hidden" -> null
            "words" -> Words.time(now.hour, now.minute)
            else -> now.format(timeFormat)
        }
        if (clockText != null) {
            Text(
                clockText,
                color = Ink,
                fontSize = when (look.clock) {
                    "small" -> 32.sp
                    "words" -> 40.sp
                    else -> 64.sp
                },
                lineHeight = if (look.clock == "words") 46.sp else 72.sp,
                fontWeight = clockWeight,
                textAlign = textAlign,
                // Long-press the clock for settings: out of sight, out of mind.
                modifier = Modifier.combinedClickable(onClick = {}, onLongClick = onSettings),
            )
        }
        if (look.showDate) {
            Text(
                now.format(DATE).let(look::label),
                color = Dim,
                fontSize = 16.sp,
                textAlign = textAlign,
                // Tap the date to set today's one thing.
                modifier = Modifier.clickable(onClick = onDate),
            )
        }

        if (look.dayBar) {
            Spacer(Modifier.height(14.dp))
            DayBar(now, dayStartMin, dayEndMin, centred)
        }

        if (look.stats && stats.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            // Scrolls sideways if big text makes the tiles wider than the screen.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp, if (centred) Alignment.CenterHorizontally else Alignment.Start),
            ) {
                stats.take(4).forEach { stat ->
                    val click = stat.onClick
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, Faint, RoundedCornerShape(14.dp))
                            .then(if (click != null) Modifier.clickable(onClick = click) else Modifier)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(stat.value, color = Accent, fontSize = 18.sp)
                        Text(stat.label, color = Dim, fontSize = 11.sp)
                    }
                }
            }
        }

        if (look.showNotices && notices.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            notices.forEach { notice ->
                val click = notice.onClick
                Text(
                    notice.text,
                    color = if (notice.bright) Dim else Faint,
                    fontSize = 14.sp,
                    textAlign = textAlign,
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
                textAlign = textAlign,
                modifier = Modifier.clickable(onClick = onFixSetup),
            )
        }

        Spacer(Modifier.weight(1f))

        if (favorites.isEmpty()) {
            Text("long-press an app in search to pin it here", color = Faint, fontSize = 14.sp, textAlign = textAlign)
        }
        val (size, pad) = when (look.appSize) {
            "small" -> 20 to 7
            "large" -> 32 to 12
            else -> 26 to 10
        }
        favorites.forEach { app ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onOpen(app) },
                        onLongClick = { onRemoveFavorite(app) },
                    )
                    .padding(vertical = pad.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (centred) Arrangement.Center else Arrangement.Start,
            ) {
                AppIcon(app.packageName, (size + 6).dp)
                Text(look.label(app.label), color = Ink, fontSize = size.sp, fontWeight = FontWeight.Light)
            }
        }

        if (look.appsAt == "bottom") Spacer(Modifier.height(24.dp)) else Spacer(Modifier.weight(1f))

        if (look.dock) {
            Row(Modifier.fillMaxWidth()) {
                listOf("search" to onSearch, "study" to onStudy, "focus" to onFocus).forEachIndexed { i, (name, action) ->
                    if (i > 0) Spacer(Modifier.weight(1f))
                    Text(
                        look.label(name),
                        color = Dim,
                        fontSize = 18.sp,
                        modifier = Modifier
                            .clickable(onClick = action)
                            .padding(vertical = 12.dp),
                    )
                }
            }
        }
    }
}

/** How much of the waking day is left: a thin line and a few words. */
@Composable
private fun DayBar(now: LocalDateTime, startMin: Int, endMin: Int, centred: Boolean) {
    val nowMin = now.hour * 60 + now.minute
    val length = ((endMin - startMin) + 1440) % 1440
    val gone = ((nowMin - startMin) + 1440) % 1440
    val awake = length > 0 && gone < length
    val fraction = if (awake) gone.toFloat() / length else 1f
    val left = length - gone
    Column(horizontalAlignment = if (centred) Alignment.CenterHorizontally else Alignment.Start) {
        Box(
            Modifier
                .width(180.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Faint),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(3.dp)
                    .background(Accent),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (awake) "${left / 60}h ${left % 60}m of your day left" else "your day is done, rest",
            color = Faint,
            fontSize = 12.sp,
        )
    }
}
