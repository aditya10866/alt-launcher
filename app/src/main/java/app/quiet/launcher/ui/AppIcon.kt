package app.quiet.launcher.ui

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap

/** App icons, loaded once and kept small. */
object AppIcons {
    private val cache = HashMap<String, ImageBitmap?>()

    fun get(context: Context, pkg: String): ImageBitmap? = synchronized(cache) {
        cache.getOrPut(pkg) {
            runCatching {
                context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
            }.getOrNull()
        }
    }

    fun clear() = synchronized(cache) { cache.clear() }
}

private val GRAY = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** The icon beside an app's name, if the look asks for one. Draws nothing otherwise. */
@Composable
fun AppIcon(pkg: String, size: Dp) {
    val mode = CurrentLook.icons
    if (mode == "none") return
    val context = LocalContext.current
    val bitmap = remember(pkg) { AppIcons.get(context, pkg) } ?: return
    Image(
        bitmap = bitmap,
        contentDescription = null,
        colorFilter = if (mode == "mono") GRAY else null,
        alpha = if (mode == "mono") 0.8f else 1f,
        modifier = Modifier.size(size),
    )
    Spacer(Modifier.width(size * 0.6f))
}
