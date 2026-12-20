package app.quiet.launcher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.ui.Dim
import app.quiet.launcher.ui.Ink
import app.quiet.launcher.ui.QuietTheme

class BlockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pkg = intent.getStringExtra(EXTRA_PKG) ?: run { finish(); return }
        val label = Apps.label(this, pkg).lowercase()

        setContent {
            QuietTheme {
                BackHandler(onBack = ::leave)
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("$label is blocked.", color = Ink, fontSize = 32.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.height(12.dp))
                    Text("you decided this when you were thinking clearly.", color = Dim, fontSize = 16.sp)
                    Spacer(Modifier.height(48.dp))
                    Text(
                        "go home",
                        color = Ink,
                        fontSize = 20.sp,
                        modifier = Modifier
                            .clickable(onClick = ::leave)
                            .padding(vertical = 12.dp),
                    )
                }
            }
        }
    }

    private fun leave() {
        Apps.goHome(this)
        finish()
    }

    companion object {
        private const val EXTRA_PKG = "pkg"

        fun intent(context: Context, pkg: String): Intent =
            Intent(context, BlockActivity::class.java)
                .putExtra(EXTRA_PKG, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
