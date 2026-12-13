package io.github.ah3ron.chessalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.ah3ron.chessalarm.ChessAlarmApp
import io.github.ah3ron.chessalarm.R
import io.github.ah3ron.chessalarm.RingtoneService
import io.github.ah3ron.chessalarm.data.RingtoneCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Calendar

/**
 * Fires an alarm: starts the ringtone service and posts the full-screen
 * notification. Also reschedules the next occurrence for repeating alarms
 * (or disables finished one-shots) so no occurrence is ever lost.
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != ACTION_FIRE) return
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        if (alarmId <= 0L) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = ChessAlarmApp.container(appContext)
                val alarm = container.alarmDao.getById(alarmId) ?: return@launch
                if (!alarm.enabled) return@launch

                // Reserve the next occurrence immediately: one-shot alarms are
                // disabled on dismissal, repeating alarms must not lose a week.
                if (alarm.repeatDays != 0) {
                    container.alarmScheduler.scheduleNext(alarm)
                }

                val title =
                    DateFormat
                        .getTimeInstance(DateFormat.SHORT)
                        .format(
                            Calendar
                                .getInstance()
                                .apply {
                                    set(Calendar.HOUR_OF_DAY, alarm.hour)
                                    set(Calendar.MINUTE, alarm.minute)
                                }.time,
                        )
                val text =
                    appContext.resources.getQuantityString(
                        R.plurals.ringing_text,
                        alarm.puzzleCount,
                        alarm.puzzleCount,
                    )

                appContext
                    .getSystemService(android.app.NotificationManager::class.java)
                    .notify(
                        AlarmNotification.RINGING_NOTIFICATION_ID,
                        AlarmNotification.ringing(
                            appContext,
                            alarm.id,
                            title,
                            text,
                            alarm.difficulty,
                            alarm.puzzleCount,
                        ),
                    )

                val serviceIntent =
                    Intent(appContext, RingtoneService::class.java)
                        .setAction(RingtoneService.ACTION_START)
                        .putExtra(RingtoneService.EXTRA_ALARM_ID, alarm.id)
                        .putExtra(RingtoneService.EXTRA_TITLE, title)
                        .putExtra(RingtoneService.EXTRA_TEXT, text)
                        .putExtra(RingtoneService.EXTRA_RINGTONE_ID, RingtoneCatalog.byIdOrDefault(alarm.ringtoneId).id)
                        .putExtra(RingtoneService.EXTRA_VIBRATE, alarm.vibrate)
                        .putExtra(RingtoneService.EXTRA_DIFFICULTY, alarm.difficulty)
                        .putExtra(RingtoneService.EXTRA_PUZZLE_COUNT, alarm.puzzleCount)
                appContext.startForegroundService(serviceIntent)

                // A one-shot alarm is finished once it has fired; snoozing
                // revives it explicitly. Repeating alarms keep their next
                // occurrence, scheduled above.
                if (alarm.repeatDays == 0) {
                    container.alarmDao.update(alarm.copy(enabled = false))
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "io.github.ah3ron.chessalarm.action.FIRE_ALARM"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
    }
}
