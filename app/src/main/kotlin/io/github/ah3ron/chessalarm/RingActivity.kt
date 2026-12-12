package io.github.ah3ron.chessalarm

import android.app.KeyguardManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.ah3ron.chessalarm.ui.ring.RingScreen
import io.github.ah3ron.chessalarm.ui.ring.RingViewModel
import io.github.ah3ron.chessalarm.ui.theme.ChessAlarmTheme

/**
 * Full-screen activity shown when an alarm fires. Runs immersive (no system
 * bars), stays on above the lock screen and keeps the screen on; the ringtone
 * keeps playing until the user either solves the required puzzles (dismiss
 * unlocks) or snoozes.
 */
class RingActivity : ComponentActivity() {
    private var alarmId = -1L

    companion object {
        const val ACTION_RING = "io.github.ah3ron.chessalarm.action.RING"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        alarmId = intent.getLongExtra(RingtoneService.EXTRA_ALARM_ID, -1L)

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val viewModel: RingViewModel by viewModels {
            RingViewModel.factory(
                application,
                intent.getIntExtra(RingtoneService.EXTRA_DIFFICULTY, 0),
                intent.getIntExtra(RingtoneService.EXTRA_PUZZLE_COUNT, 1),
            )
        }

        setContent {
            ChessAlarmTheme(forceDark = true) {
                RingScreen(
                    viewModel = viewModel,
                    onDismiss = {
                        sendRingtoneAction(RingtoneService.ACTION_STOP, alarmId)
                        finish()
                    },
                    onSnooze = { minutes ->
                        sendRingtoneAction(RingtoneService.ACTION_SNOOZE, alarmId, minutes)
                        finish()
                    },
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    /** Hides status and navigation bars; a swipe brings them back temporarily. */
    private fun applyImmersiveMode() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
