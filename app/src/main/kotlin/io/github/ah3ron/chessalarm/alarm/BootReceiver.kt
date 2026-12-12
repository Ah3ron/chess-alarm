package io.github.ah3ron.chessalarm.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.ah3ron.chessalarm.ChessAlarmApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Re-schedules every enabled alarm after reboot, time/timezone changes and
 * app updates - without this, alarms would silently die in those events.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> restoreAll(context)

            else -> Unit
        }
    }

    private fun restoreAll(context: Context) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val container = ChessAlarmApp.container(appContext)
                container.alarmDao.getEnabled().forEach { alarm ->
                    container.alarmScheduler.scheduleNext(alarm)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
