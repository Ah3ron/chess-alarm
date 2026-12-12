package io.github.ah3ron.chessalarm

import android.app.KeyguardManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import io.github.ah3ron.chessalarm.sendRingtoneAction
import io.github.ah3ron.chessalarm.ui.ring.RingScreen
import io.github.ah3ron.chessalarm.ui.ring.RingViewModel
import io.github.ah3ron.chessalarm.ui.theme.ChessAlarmTheme

/**
 * Full-screen activity shown when an alarm fires. Visible and interactive
 * above the lock screen; the ringtone keeps playing until the user either
 * solves the required puzzles (dismiss unlocks) or snoozes.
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
}
