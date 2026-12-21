package app.quiet.launcher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.AppInfo

/** Skins, fonts and layout. Every change shows at once, here and on home. */
@Composable
fun LookScreen(
    look: Look,
    sample: List<AppInfo>,
    onChange: (Look) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .padding(horizontal = 32.dp),
        contentPadding = PaddingValues(vertical = 48.dp),
    ) {
        item {
            Text("look", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
            Text("changes apply straight away", color = Faint, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))
            Preview(look, sample)
        }

        item {
            Heading("start from")
            Options(Look.presets.map { it.first }, selected = null) { name ->
                Look.presets.first { it.first == name }.second(look).let(onChange)
            }
        }

        item {
            Heading("skin")
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Skins.all.forEach { skin ->
                    val p = skin.palette(context)
                    val chosen = skin.id == look.skin
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onChange(look.copy(skin = skin.id)) }
                            .padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(p.bg)
                                .border(if (chosen) 2.dp else 1.dp, if (chosen) Accent else Faint, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Aa", color = p.ink, fontSize = 16.sp)
                            Box(
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 8.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(p.accent),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(skin.name, color = if (chosen) Ink else Dim, fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            Heading("text")
            Label("font")
            Options(Skins.fonts, look.font, names = mapOf("skin" to "skin's own")) { onChange(look.copy(font = it)) }
            Label("size")
            Options(
                listOf("0.9", "1.0", "1.15", "1.3"),
                look.textScale.toString().let { s -> listOf("0.9", "1.0", "1.15", "1.3").firstOrNull { it.toFloat() == look.textScale } ?: s },
                names = mapOf("0.9" to "small", "1.0" to "normal", "1.15" to "big", "1.3" to "bigger"),
            ) { onChange(look.copy(textScale = it.toFloat())) }
            Label("app names")
            Options(listOf("lower", "normal", "upper"), look.labelCase, names = mapOf("lower" to "lowercase", "normal" to "As Named", "upper" to "CAPS")) {
                onChange(look.copy(labelCase = it))
            }
        }

        item {
            Heading("home")
            Label("clock")
            Options(listOf("large", "small", "words", "hidden"), look.clock) { onChange(look.copy(clock = it)) }
            Label("clock weight")
            Options(listOf("thin", "regular", "bold"), look.clockWeight) { onChange(look.copy(clockWeight = it)) }
            Label("line up")
            Options(listOf("start", "center"), look.align, names = mapOf("start" to "left", "center" to "centre")) {
                onChange(look.copy(align = it))
            }
            Label("app size")
            Options(listOf("small", "medium", "large"), look.appSize) { onChange(look.copy(appSize = it)) }
            Label("apps sit")
            Options(listOf("middle", "bottom"), look.appsAt, names = mapOf("middle" to "in the middle", "bottom" to "near the bottom")) {
                onChange(look.copy(appsAt = it))
            }
            Label("icons")
            Options(listOf("none", "mono", "color"), look.icons, names = mapOf("mono" to "grey", "color" to "colour")) {
                onChange(look.copy(icons = it))
            }
        }

        item {
            Heading("show on home")
            Toggle("greeting", "good morning, good evening…", look.greeting) { onChange(look.copy(greeting = it)) }
            Toggle("date", "tap it to set today's one thing", look.showDate) { onChange(look.copy(showDate = it)) }
            Toggle("notices", "focus timer, time left, held notifications", look.showNotices) { onChange(look.copy(showNotices = it)) }
            Toggle("day bar", "how much of your waking day is left", look.dayBar) { onChange(look.copy(dayBar = it)) }
            Toggle("stats", "focus today, cards due, time left, battery", look.stats) { onChange(look.copy(stats = it)) }
            Toggle("bottom row", "search · study · focus. swipe up still searches", look.dock) { onChange(look.copy(dock = it)) }
            Toggle("full app list", "search shows every app before you type", look.drawer) { onChange(look.copy(drawer = it)) }
        }

        item {
            Heading("wallpaper")
            Toggle("show wallpaper", "behind home, under a veil of your skin", look.wallpaper) { onChange(look.copy(wallpaper = it)) }
            if (look.wallpaper) {
                Label("veil")
                Options(
                    listOf("0.3", "0.6", "0.85"),
                    listOf("0.3", "0.6", "0.85").firstOrNull { it.toFloat() == look.wallpaperDim },
                    names = mapOf("0.3" to "light", "0.6" to "medium", "0.85" to "heavy"),
                ) { onChange(look.copy(wallpaperDim = it.toFloat())) }
            }
        }

        item {
            Spacer(Modifier.height(32.dp))
            Text(
                "reset to default",
                color = Dim,
                fontSize = 16.sp,
                modifier = Modifier
                    .clickable { onChange(Look()) }
                    .padding(vertical = 12.dp),
            )
        }
    }
}

/** A small, static picture of home in the current look. */
@Composable
private fun Preview(look: Look, sample: List<AppInfo>) {
    val centred = look.align == "center"
    val align = if (centred) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centred) TextAlign.Center else TextAlign.Start
    val apps = sample.take(3).map { it.label }.ifEmpty { listOf("phone", "messages", "notes") }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, Faint, RoundedCornerShape(20.dp))
            .padding(20.dp),
        horizontalAlignment = align,
    ) {
        if (look.greeting) Text("good evening", color = Dim, fontSize = 11.sp)
        when (look.clock) {
            "hidden" -> {}
            "words" -> Text("twenty past nine", color = Ink, fontSize = 22.sp, textAlign = textAlign, fontWeight = FontWeight.Light)
            "small" -> Text("21:20", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Light)
            else -> Text("21:20", color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Light)
        }
        if (look.showDate) Text(look.label("Monday, 21 December"), color = Dim, fontSize = 11.sp)
        if (look.dayBar) {
            Spacer(Modifier.height(6.dp))
            Box(Modifier.width(90.dp).height(2.dp).background(Faint)) {
                Box(Modifier.fillMaxWidth(0.7f).height(2.dp).background(Accent))
            }
        }
        if (look.stats) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("42m", "3", "18m").forEach {
                    Text(
                        it,
                        color = Accent,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .border(1.dp, Faint, RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        if (look.showNotices) Text("focus · 12 min left", color = Faint, fontSize = 10.sp)
        Spacer(Modifier.height(if (look.appsAt == "bottom") 28.dp else 16.dp))
        val size = when (look.appSize) {
            "small" -> 12
            "large" -> 18
            else -> 15
        }
        apps.forEach { name ->
            Text(
                look.label(name),
                color = Ink,
                fontSize = size.sp,
                fontWeight = FontWeight.Light,
                modifier = Modifier.padding(vertical = 3.dp),
            )
        }
        if (look.dock) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("search", "study", "focus").forEach { Text(look.label(it), color = Dim, fontSize = 11.sp) }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Spacer(Modifier.height(28.dp))
    Text(text, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Light)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun Label(text: String) {
    Spacer(Modifier.height(10.dp))
    Text(text, color = Faint, fontSize = 13.sp)
}

/** A row of words; the chosen one is bright. */
@Composable
private fun Options(
    values: List<String>,
    selected: String?,
    names: Map<String, String> = emptyMap(),
    onSelect: (String) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.forEach { value ->
            val chosen = value == selected
            Text(
                names[value] ?: value,
                color = if (chosen) Ink else Dim,
                fontSize = 15.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .border(1.dp, if (chosen) Accent else Faint, RoundedCornerShape(50))
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Toggle(title: String, hint: String, on: Boolean, onSet: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onSet(!on) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Light)
            Text(hint, color = Faint, fontSize = 12.sp)
        }
        Spacer(Modifier.width(16.dp))
        Text(if (on) "on" else "off", color = if (on) Accent else Dim, fontSize = 14.sp)
    }
}
