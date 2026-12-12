package io.github.ah3ron.chessalarm.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.ah3ron.chessalarm.MainActivity
import io.github.ah3ron.chessalarm.data.AlarmEntity
import java.util.concurrent.TimeUnit

/**
 * Schedules alarms through [AlarmManager.setAlarmClock] - the most reliable
 * alarm primitive on Android (shows an alarm icon in the status bar, fires
 * even in Doze, and requires no special battery whitelisting).
 */
class AlarmScheduler(
    private val context: Context,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    /** API 31+: false when the user revoked exact-alarm permission. */
    fun canScheduleExactAlarms(): Boolean = alarmManager.canScheduleExactAlarms()

    /** Schedules the next occurrence of [alarm] from "now". */
    fun scheduleNext(alarm: AlarmEntity) {
        val trigger = AlarmTimeCalculator.nextTrigger(alarm.hour, alarm.minute, alarm.repeatDays)
        scheduleAt(alarm.id, trigger)
    }

    /** Schedules a firing for [alarmId] at an absolute time (snooze, rescheduling). */
    fun scheduleAt(
        alarmId: Long,
        triggerAtMillis: Long,
    ) {
        val fireIntent = firePendingIntent(alarmId)
        val info = AlarmManager.AlarmClockInfo(triggerAtMillis, openAppPendingIntent())
        try {
            alarmManager.setAlarmClock(info, fireIntent)
        } catch (securityException: SecurityException) {
            // Exact-alarm permission revoked: degrade to a bounded inexact window
            // instead of crashing, and let the UI banner tell the user to fix it.
            alarmManager.setWindow(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                TimeUnit.MINUTES.toMillis(10),
                fireIntent,
            )
        }
    }

    fun cancel(alarmId: Long) {
        alarmManager.cancel(firePendingIntent(alarmId))
        alarmManager.cancel(snoozePendingIntent(alarmId))
    }

    fun firePendingIntent(alarmId: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(AlarmReceiver.ACTION_FIRE)
                .putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun snoozePendingIntent(alarmId: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            (alarmId.toInt() + SNOOZE_REQUEST_OFFSET),
            Intent(context, AlarmReceiver::class.java)
                .setAction(AlarmReceiver.ACTION_FIRE)
                .putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun openAppPendingIntent(): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private companion object {
        /** Keeps snooze request codes away from regular alarm codes. */
        const val SNOOZE_REQUEST_OFFSET = 100_000
    }
}
