package app.quiet.launcher.ui

import android.content.Context
import org.json.JSONObject

/**
 * How Quiet looks. Purely cosmetic, so changes apply at once: no waiting, no typing.
 * Everything here is stored as one small JSON object in the "look" prefs.
 */
data class Look(
    val skin: String = "night",
    /** "skin" uses the skin's own font. */
    val font: String = "skin",
    val textScale: Float = 1f,
    val align: String = "start",          // start | center
    val clock: String = "large",          // large | small | words | hidden
    val clockWeight: String = "thin",     // thin | regular | bold
    val greeting: Boolean = false,
    val showDate: Boolean = true,
    val showNotices: Boolean = true,
    val dayBar: Boolean = false,
    val stats: Boolean = false,
    val icons: String = "none",           // none | mono | color
    val labelCase: String = "lower",      // lower | normal | upper
    val appSize: String = "medium",       // small | medium | large
    val appsAt: String = "middle",        // middle | bottom
    val dock: Boolean = true,
    val drawer: Boolean = false,          // show every app in search before you type
    val wallpaper: Boolean = false,
    val wallpaperDim: Float = 0.6f,
) {
    fun label(text: String): String = when (labelCase) {
        "upper" -> text.uppercase()
        "normal" -> text
        else -> text.lowercase()
    }

    fun encode(): String = JSONObject()
        .put("skin", skin).put("font", font).put("textScale", textScale.toDouble())
        .put("align", align).put("clock", clock).put("clockWeight", clockWeight)
        .put("greeting", greeting).put("showDate", showDate).put("showNotices", showNotices)
        .put("dayBar", dayBar).put("stats", stats).put("icons", icons)
        .put("labelCase", labelCase).put("appSize", appSize).put("appsAt", appsAt)
        .put("dock", dock).put("drawer", drawer)
        .put("wallpaper", wallpaper).put("wallpaperDim", wallpaperDim.toDouble())
        .toString()

    companion object {
        fun decode(raw: String?): Look {
            if (raw.isNullOrBlank()) return Look()
            val o = runCatching { JSONObject(raw) }.getOrNull() ?: return Look()
            val d = Look()
            return Look(
                skin = o.optString("skin", d.skin).takeIf { Skins.byId(it) != null } ?: d.skin,
                font = o.optString("font", d.font),
                textScale = o.optDouble("textScale", d.textScale.toDouble()).toFloat().coerceIn(0.8f, 1.5f),
                align = o.optString("align", d.align),
                clock = o.optString("clock", d.clock),
                clockWeight = o.optString("clockWeight", d.clockWeight),
                greeting = o.optBoolean("greeting", d.greeting),
                showDate = o.optBoolean("showDate", d.showDate),
                showNotices = o.optBoolean("showNotices", d.showNotices),
                dayBar = o.optBoolean("dayBar", d.dayBar),
                stats = o.optBoolean("stats", d.stats),
                icons = o.optString("icons", d.icons),
                labelCase = o.optString("labelCase", d.labelCase),
                appSize = o.optString("appSize", d.appSize),
                appsAt = o.optString("appsAt", d.appsAt),
                dock = o.optBoolean("dock", d.dock),
                drawer = o.optBoolean("drawer", d.drawer),
                wallpaper = o.optBoolean("wallpaper", d.wallpaper),
                wallpaperDim = o.optDouble("wallpaperDim", d.wallpaperDim.toDouble()).toFloat().coerceIn(0f, 0.95f),
            )
        }

        /** Starting points, from bare to busy. Each keeps your skin and font. */
        val presets: List<Pair<String, (Look) -> Look>> = listOf(
            "bare" to { l ->
                l.copy(
                    align = "start", clock = "small", clockWeight = "thin", greeting = false, showDate = false,
                    showNotices = true, dayBar = false, stats = false, icons = "none", labelCase = "lower",
                    appSize = "medium", appsAt = "bottom", dock = false, drawer = false,
                )
            },
            "quiet" to { l ->
                l.copy(
                    align = "start", clock = "large", clockWeight = "thin", greeting = false, showDate = true,
                    showNotices = true, dayBar = false, stats = false, icons = "none", labelCase = "lower",
                    appSize = "medium", appsAt = "middle", dock = true, drawer = false,
                )
            },
            "centred" to { l ->
                l.copy(
                    align = "center", clock = "words", clockWeight = "regular", greeting = true, showDate = true,
                    showNotices = true, dayBar = false, stats = false, icons = "none", labelCase = "lower",
                    appSize = "medium", appsAt = "middle", dock = true, drawer = false,
                )
            },
            "full" to { l ->
                l.copy(
                    align = "start", clock = "large", clockWeight = "regular", greeting = true, showDate = true,
                    showNotices = true, dayBar = true, stats = true, icons = "color", labelCase = "normal",
                    appSize = "medium", appsAt = "middle", dock = true, drawer = true,
                )
            },
        )
    }
}

object LookStore {
    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("look", Context.MODE_PRIVATE)

    fun load(context: Context): Look = Look.decode(prefs(context).getString("look", null))

    fun save(context: Context, look: Look) = prefs(context).edit().putString("look", look.encode()).apply()
}

/** The time in words, to the nearest five minutes: "twenty past nine". */
object Words {
    private val HOURS = listOf(
        "twelve", "one", "two", "three", "four", "five", "six",
        "seven", "eight", "nine", "ten", "eleven",
    )
    private val MINUTES = mapOf(
        5 to "five", 10 to "ten", 15 to "quarter", 20 to "twenty", 25 to "twenty-five", 30 to "half",
    )

    fun time(hour: Int, minute: Int): String {
        val rounded = ((minute + 2) / 5) * 5
        val h = if (rounded > 30) hour + 1 else hour
        val name = HOURS[((h % 12) + 12) % 12]
        return when {
            rounded == 0 || rounded == 60 -> "$name o'clock"
            rounded <= 30 -> "${MINUTES.getValue(rounded)} past $name"
            else -> "${MINUTES.getValue(60 - rounded)} to $name"
        }
    }

    fun greeting(hour: Int): String = when (hour) {
        in 5..11 -> "good morning"
        in 12..16 -> "good afternoon"
        in 17..21 -> "good evening"
        else -> "late night"
    }
}
