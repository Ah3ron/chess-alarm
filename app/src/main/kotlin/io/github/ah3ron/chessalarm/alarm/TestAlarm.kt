package io.github.ah3ron.chessalarm.alarm

import android.content.Context
import android.content.Intent
import io.github.ah3ron.chessalarm.RingActivity
import io.github.ah3ron.chessalarm.RingtoneService

/**
 * Fires a test ringing session: starts the ringtone service and opens the
 * ring screen right away with the given settings. Nothing is scheduled and
 * the alarm database is not touched ([TEST_ALARM_ID] is never persisted, so
 * dismissing or snoozing a test simply stops the ringing).
 */
object TestAlarm {
    const val TEST_ALARM_ID = -1L

    fun start(
        context: Context,
        title: String,
        text: String,
        ringtoneId: String,
        vibrate: Boolean,
        difficulty: Int,
        puzzleCount: Int,
    ) {
        val appContext = context.applicationContext
        appContext.startForegroundService(
            Intent(appContext, RingtoneService::class.java)
                .setAction(RingtoneService.ACTION_START)
                .putExtra(RingtoneService.EXTRA_ALARM_ID, TEST_ALARM_ID)
                .putExtra(RingtoneService.EXTRA_TITLE, title)
                .putExtra(RingtoneService.EXTRA_TEXT, text)
                .putExtra(RingtoneService.EXTRA_RINGTONE_ID, ringtoneId)
                .putExtra(RingtoneService.EXTRA_VIBRATE, vibrate)
                .putExtra(RingtoneService.EXTRA_DIFFICULTY, difficulty)
                .putExtra(RingtoneService.EXTRA_PUZZLE_COUNT, puzzleCount),
        )
        appContext.startActivity(
            Intent(appContext, RingActivity::class.java)
                .setAction(RingActivity.ACTION_RING)
                .putExtra(RingtoneService.EXTRA_ALARM_ID, TEST_ALARM_ID)
                .putExtra(RingtoneService.EXTRA_DIFFICULTY, difficulty)
                .putExtra(RingtoneService.EXTRA_PUZZLE_COUNT, puzzleCount)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}
