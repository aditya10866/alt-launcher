package app.quiet.launcher.ui

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.WindowManager
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat

/** A skin: background, three shades of text, a warning colour and one accent. */
data class Palette(
    val bg: Color,
    val ink: Color,
    val dim: Color,
    val faint: Color,
    val warn: Color,
    val accent: Color,
    val light: Boolean = false,
)

data class Skin(val id: String, val name: String, val font: String, val palette: (Context) -> Palette)

private fun fixed(p: Palette): (Context) -> Palette = { p }

object Skins {
    val all: List<Skin> = listOf(
        Skin("night", "night", "sans", fixed(Palette(Color(0xFF000000), Color(0xFFFFFFFF), Color(0xFF8A8A8A), Color(0xFF3A3A3A), Color(0xFFD98C8C), Color(0xFFFFFFFF)))),
        Skin("graphite", "graphite", "sans", fixed(Palette(Color(0xFF141414), Color(0xFFE8E8E8), Color(0xFF8C8C8C), Color(0xFF3D3D3D), Color(0xFFE0A0A0), Color(0xFFA8C7FA)))),
        Skin("dusk", "dusk", "sans", fixed(Palette(Color(0xFF0D1120), Color(0xFFE4E7F2), Color(0xFF8890AB), Color(0xFF2E3550), Color(0xFFE89A9A), Color(0xFF9DB4FF)))),
        Skin("forest", "forest", "serif", fixed(Palette(Color(0xFF0E1611), Color(0xFFE2EBDD), Color(0xFF8A9A86), Color(0xFF2E3D31), Color(0xFFE0A08C), Color(0xFF9CC9A0)))),
        Skin("ember", "ember", "sans", fixed(Palette(Color(0xFF140C08), Color(0xFFF3E5D8), Color(0xFFA08C7C), Color(0xFF3E2E24), Color(0xFFF09070), Color(0xFFF0A35E)))),
        Skin("rose", "rose", "serif", fixed(Palette(Color(0xFF180F12), Color(0xFFF6E3E8), Color(0xFFA58C93), Color(0xFF3F2C32), Color(0xFFF08C8C), Color(0xFFF2A7BD)))),
        Skin("terminal", "terminal", "mono", fixed(Palette(Color(0xFF000000), Color(0xFF9CF5A8), Color(0xFF4FA35C), Color(0xFF1F4426), Color(0xFFFF8A7A), Color(0xFF9CF5A8)))),
        Skin("paper", "paper", "serif", fixed(Palette(Color(0xFFF4F1EA), Color(0xFF1C1B19), Color(0xFF6E6A62), Color(0xFFC2BDB2), Color(0xFFB0473F), Color(0xFF3B5BA5), light = true))),
        Skin("sand", "sand", "sans", fixed(Palette(Color(0xFFE9DFCC), Color(0xFF2B2418), Color(0xFF75694F), Color(0xFFBBAE93), Color(0xFFA2402F), Color(0xFF8A5A2B), light = true))),
        Skin("eink", "e-ink", "serif", fixed(Palette(Color(0xFFFFFFFF), Color(0xFF000000), Color(0xFF555555), Color(0xFFBBBBBB), Color(0xFFA00000), Color(0xFF000000), light = true))),
        Skin("you", "wallpaper colours", "sans") { context ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val s = dynamicDarkColorScheme(context)
                Palette(s.background, s.onBackground, s.onSurfaceVariant, s.outlineVariant, s.error, s.primary)
            } else {
                Palette(Color(0xFF141414), Color(0xFFE8E8E8), Color(0xFF8C8C8C), Color(0xFF3D3D3D), Color(0xFFE0A0A0), Color(0xFFA8C7FA))
            }
        },
    )

    fun byId(id: String): Skin? = all.firstOrNull { it.id == id }

    fun palette(context: Context, look: Look): Palette = (byId(look.skin) ?: all.first()).palette(context)

    val fonts = listOf("skin", "sans", "serif", "mono", "condensed", "light")

    fun fontFamily(look: Look): FontFamily {
        val name = if (look.font == "skin") (byId(look.skin) ?: all.first()).font else look.font
        return when (name) {
            "serif" -> FontFamily.Serif
            "mono" -> FontFamily.Monospace
            "condensed" -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
            "light" -> FontFamily(Typeface.create("sans-serif-light", Typeface.NORMAL))
            else -> FontFamily.SansSerif
        }
    }
}

data class Themed(val look: Look, val palette: Palette, val wallpaper: Boolean)

val LocalThemed = staticCompositionLocalOf {
    Themed(Look(), Palette(Color.Black, Color.White, Color(0xFF8A8A8A), Color(0xFF3A3A3A), Color(0xFFD98C8C), Color.White), false)
}

val Ink: Color @Composable @ReadOnlyComposable get() = LocalThemed.current.palette.ink
val Dim: Color @Composable @ReadOnlyComposable get() = LocalThemed.current.palette.dim
val Faint: Color @Composable @ReadOnlyComposable get() = LocalThemed.current.palette.faint
val Warn: Color @Composable @ReadOnlyComposable get() = LocalThemed.current.palette.warn
val Accent: Color @Composable @ReadOnlyComposable get() = LocalThemed.current.palette.accent

/** The screen background. Over the wallpaper it becomes a see-through veil. */
val Bg: Color
    @Composable @ReadOnlyComposable get() {
        val t = LocalThemed.current
        return if (t.wallpaper) t.palette.bg.copy(alpha = t.look.wallpaperDim) else t.palette.bg
    }

val CurrentLook: Look @Composable @ReadOnlyComposable get() = LocalThemed.current.look

/**
 * Wraps a screen in the chosen skin. [look] defaults to what's saved. Pass [wallpaper] = true
 * only for the home screen itself: every other screen stays solid so nothing shows through.
 */
@Composable
fun QuietTheme(
    look: Look = LookStore.load(LocalContext.current),
    wallpaper: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val p = Skins.palette(context, look)
    val scheme = if (p.light) {
        lightColorScheme(background = p.bg, surface = p.bg, primary = p.ink, onPrimary = p.bg, onBackground = p.ink, onSurface = p.ink)
    } else {
        darkColorScheme(background = p.bg, surface = p.bg, primary = p.ink, onPrimary = p.bg, onBackground = p.ink, onSurface = p.ink)
    }
    val density = LocalDensity.current
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalThemed provides Themed(look, p, wallpaper && look.wallpaper),
            LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = Skins.fontFamily(look)),
            LocalDensity provides Density(density.density, density.fontScale * look.textScale),
            content = content,
        )
    }
}

/** Matches the window (background, wallpaper, bars) to the skin. */
fun applyWindow(activity: Activity, look: Look, allowWallpaper: Boolean = false) {
    val p = Skins.palette(activity, look)
    val window = activity.window
    if (allowWallpaper && look.wallpaper) {
        window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
    } else {
        window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(ColorDrawable(p.bg.toArgb()))
    }
    applyBars(activity, look, overWallpaper = allowWallpaper && look.wallpaper)
}

/**
 * Colours the status and navigation bars. Over the wallpaper (home only) they take the
 * same veil as the screen; everywhere else they're the skin's solid background.
 */
fun applyBars(activity: Activity, look: Look, overWallpaper: Boolean) {
    val p = Skins.palette(activity, look)
    val window = activity.window
    val bar = if (overWallpaper) p.bg.copy(alpha = look.wallpaperDim).toArgb() else p.bg.toArgb()
    @Suppress("DEPRECATION")
    window.statusBarColor = bar
    @Suppress("DEPRECATION")
    window.navigationBarColor = bar
    val light = p.light && !(overWallpaper && look.wallpaperDim < 0.5f)
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = light
        isAppearanceLightNavigationBars = light
    }
}
