package app.quiet.launcher

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.quiet.launcher.ui.Dim
import app.quiet.launcher.ui.Faint
import app.quiet.launcher.ui.Ink
import app.quiet.launcher.ui.Bg
import app.quiet.launcher.ui.LookStore
import app.quiet.launcher.ui.QuietTheme
import app.quiet.launcher.ui.applyWindow
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/**
 * The alarm itself: rings (gently ramping up if chosen) until you solve the
 * problems. Then a calm morning screen asks for today's one thing. A few
 * minutes later a "still up?" check rings again unless you answer it.
 */
class AlarmActivity : ComponentActivity() {

    private enum class Stage { RINGING, CHECKING, MORNING }

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var stage by mutableStateOf(Stage.RINGING)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val id = intent.getIntExtra(EXTRA_ID, 0)
        val snoozed = intent.getBooleanExtra(EXTRA_SNOOZED, false)
        val alarm = Alarms.find(this, id)
        val isCheck = id == Alarms.WAKE_CHECK_ID
        if (savedInstanceState == null) {
            if (isCheck) Alarms.clearOneShots(this) else { Alarms.clearOneShots(this); Alarms.fired(this, id) }
        }
        val challenge = if (isCheck) 1 else alarm?.challenge ?: 1
        val gentle = alarm?.gentle ?: false

        if (isCheck) {
            stage = Stage.CHECKING
            vibrateSoftly()
        } else {
            startRinging(gentle)
        }

        applyWindow(this, LookStore.load(this))
        setContent {
            QuietTheme {
                BackHandler { /* an alarm can't be backed out of */ }
                when (stage) {
                    Stage.CHECKING -> WakeCheck(
                        onUp = {
                            stopRinging()
                            stage = Stage.MORNING
                        },
                        onTimeout = {
                            startRinging(gentle = false)
                            stage = Stage.RINGING
                        },
                    )
                    Stage.RINGING -> Ringing(
                        problems = challenge,
                        canSnooze = !snoozed && !isCheck,
                        onSnooze = {
                            stopRinging()
                            Alarms.snooze(this, id)
                            finish()
                        },
                        onDismiss = {
                            stopRinging()
                            if (!isCheck && alarm?.wakeCheck == true) Alarms.scheduleWakeCheck(this, 1)
                            stage = Stage.MORNING
                        },
                    )
                    Stage.MORNING -> Morning(
                        current = Today.intention(this).orEmpty(),
                        onDone = { text ->
                            if (text.isNotBlank()) Today.setIntention(this, text)
                            Apps.goHome(this)
                            finish()
                        },
                    )
                }
            }
        }

        // Never ring forever.
        handler.postDelayed({ if (stage == Stage.RINGING) stopRinging() }, 10 * 60_000L)
    }

    private fun startRinging(gentle: Boolean) {
        stopRinging()
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(this@AlarmActivity, uri)
                isLooping = true
                prepare()
                val start = if (gentle) 0.05f else 1f
                setVolume(start, start)
                start()
            }
        }.getOrNull()

        if (gentle) {
            // Ramp from a whisper to full volume over about a minute.
            var volume = 0.05f
            val ramp = object : Runnable {
                override fun run() {
                    val p = player ?: return
                    volume = (volume + 0.05f).coerceAtMost(1f)
                    p.setVolume(volume, volume)
                    if (volume < 1f) handler.postDelayed(this, 3_000L)
                }
            }
            handler.postDelayed(ramp, 3_000L)
        }

        @Suppress("DEPRECATION")
        vibrator = getSystemService(Vibrator::class.java)
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 900), 0))
    }

    private fun vibrateSoftly() {
        @Suppress("DEPRECATION")
        vibrator = getSystemService(Vibrator::class.java)
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 200, 1800), 0))
    }

    private fun stopRinging() {
        handler.removeCallbacksAndMessages(null)
        player?.runCatching { stop(); release() }
        player = null
        vibrator?.cancel()
    }

    override fun onDestroy() {
        stopRinging()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_ID = "id"
        private const val EXTRA_SNOOZED = "snoozed"

        fun intent(context: Context, id: Int, snoozed: Boolean): Intent =
            Intent(context, AlarmActivity::class.java)
                .putExtra(EXTRA_ID, id)
                .putExtra(EXTRA_SNOOZED, snoozed)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun Ringing(problems: Int, canSnooze: Boolean, onSnooze: () -> Unit, onDismiss: () -> Unit) {
    var solved by remember { mutableIntStateOf(0) }
    var a by remember { mutableIntStateOf(Random.nextInt(12, 49)) }
    var b by remember { mutableIntStateOf(Random.nextInt(3, 9)) }
    var c by remember { mutableIntStateOf(Random.nextInt(10, 99)) }
    var answer by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().background(Bg).padding(32.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(LocalDateTime.now().format(CLOCK), color = Ink, fontSize = 72.sp, fontWeight = FontWeight.Light)
        Text("good morning.", color = Dim, fontSize = 18.sp)
        Spacer(Modifier.height(40.dp))

        if (solved < problems) {
            Text("$a × $b + $c", color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Light)
            Text("${solved + 1} of $problems", color = Faint, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                value = answer,
                onValueChange = { v ->
                    answer = v.filter { it.isDigit() }.take(5)
                    if (answer.toIntOrNull() == a * b + c) {
                        solved++
                        answer = ""
                        a = Random.nextInt(12, 49); b = Random.nextInt(3, 9); c = Random.nextInt(10, 99)
                    }
                },
                singleLine = true,
                textStyle = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 28.sp)),
                cursorBrush = SolidColor(Ink),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { field ->
                    Box {
                        if (answer.isEmpty()) Text("answer", color = Faint, fontSize = 28.sp)
                        field()
                    }
                },
            )
            HorizontalDivider(color = Faint)
        } else {
            LaunchedEffect(Unit) { onDismiss() }
        }

        if (problems == 0) {
            Text(
                "i'm up",
                color = Ink,
                fontSize = 24.sp,
                modifier = Modifier.clickable(onClick = onDismiss).padding(vertical = 12.dp),
            )
        }

        Spacer(Modifier.height(48.dp))
        if (canSnooze) {
            Text(
                "snooze ${Alarms.SNOOZE_MINUTES} min (once)",
                color = Faint,
                fontSize = 15.sp,
                modifier = Modifier.clickable(onClick = onSnooze).padding(vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun WakeCheck(onUp: () -> Unit, onTimeout: () -> Unit) {
    var left by remember { mutableIntStateOf(60) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1_000)
            left--
        }
        onTimeout()
    }
    Column(
        Modifier.fillMaxSize().background(Bg).padding(32.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("still up?", color = Ink, fontSize = 40.sp, fontWeight = FontWeight.Light)
        Text("the alarm comes back in $left seconds.", color = Dim, fontSize = 16.sp)
        Spacer(Modifier.height(40.dp))
        Text(
            "yes, i'm up",
            color = Ink,
            fontSize = 24.sp,
            modifier = Modifier.clickable(onClick = onUp).padding(vertical = 12.dp),
        )
    }
}

@Composable
private fun Morning(current: String, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(current) }
    Column(
        Modifier.fillMaxSize().background(Bg).padding(32.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("good morning.", color = Ink, fontSize = 36.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(8.dp))
        Text("what's the one thing that matters today?", color = Dim, fontSize = 17.sp)
        Spacer(Modifier.height(16.dp))
        BasicTextField(
            value = text,
            onValueChange = { text = it.take(80) },
            textStyle = LocalTextStyle.current.merge(TextStyle(color = Ink, fontSize = 20.sp)),
            cursorBrush = SolidColor(Ink),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { field ->
                Box {
                    if (text.isEmpty()) Text("finish the lab report…", color = Faint, fontSize = 20.sp)
                    field()
                }
            },
        )
        HorizontalDivider(color = Faint)
        Spacer(Modifier.height(40.dp))
        Row {
            Text("start the day", color = Ink, fontSize = 20.sp, modifier = Modifier.clickable { onDone(text) }.padding(vertical = 12.dp))
        }
        Text("drink some water. the phone can wait.", color = Faint, fontSize = 13.sp)
    }
}
