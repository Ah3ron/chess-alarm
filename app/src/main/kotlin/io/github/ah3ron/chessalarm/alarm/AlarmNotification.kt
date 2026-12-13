package io.github.ah3ron.chessalarm.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import io.github.ah3ron.chessalarm.R
import io.github.ah3ron.chessalarm.RingActivity
import io.github.ah3ron.chessalarm.RingtoneService

object AlarmNotification {
    // v3: importance must stay IMPORTANCE_HIGH - the system only launches the
    // full-screen intent (RingActivity) from a high-importance channel. The
    // previous "alarms_v2" channel was DEFAULT, which silently broke it.
    // Deleting and recreating a channel is the only way to change importance.
    const val CHANNEL_ID = "alarms_v3"
    private val LEGACY_CHANNEL_IDS = listOf("alarms", "alarms_v2")
    const val RINGING_NOTIFICATION_ID = 1001

    private const val REQUEST_FULL_SCREEN = 3001
    private const val REQUEST_SNOOZE = 3002
    private const val REQUEST_DISMISS = 3003
    private const val REQUEST_DELETED = 3004

    /**
     * Whether launching the ring screen as a full-screen intent is allowed.
     * Android 14+ gates this behind a user-grantable permission; on older
     * versions the manifest declaration is enough.
     */
    fun canUseFullScreenIntent(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() ?: true
        } else {
            true
        }

    fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        // Drop channels left over from earlier versions so they disappear from
        // system settings.
        LEGACY_CHANNEL_IDS.forEach(manager::deleteNotificationChannel)
        val channel =
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_alarms),
                // Full-screen intents only launch from high-importance
                // channels; the service keeps the channel itself silent.
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.notification_channel_alarms_description)
                // The ringtone service plays sound and vibrates itself; a channel
                // sound would double up and be uncontrolled.
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }
        manager.createNotificationChannel(channel)
    }

    /** The heads-up / full-screen "ringing now" notification. */
    fun ringing(
        context: Context,
        alarmId: Long,
        title: String,
        text: String,
        difficulty: Int,
        puzzleCount: Int,
    ): android.app.Notification {
        val fullScreenIntent =
            Intent(context, RingActivity::class.java)
                .setAction(RingActivity.ACTION_RING)
                .putExtra(RingtoneService.EXTRA_ALARM_ID, alarmId)
                .putExtra(RingtoneService.EXTRA_DIFFICULTY, difficulty)
                .putExtra(RingtoneService.EXTRA_PUZZLE_COUNT, puzzleCount)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val fullScreenPendingIntent =
            PendingIntent.getActivity(
                context,
                REQUEST_FULL_SCREEN,
                fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        return NotificationCompat
            .Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pawn)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            // When the full-screen permission is revoked (Android 14+), the
            // notification falls back to heads-up; tapping it must still open
            // the ring screen.
            .setContentIntent(fullScreenPendingIntent)
            .setDeleteIntent(
                // If the user swipes the notification away, the still-ringing
                // service immediately re-posts it.
                serviceAction(context, REQUEST_DELETED, RingtoneService.ACTION_NOTIFICATION_DELETED, alarmId),
            ).addAction(
                0,
                context.getString(R.string.action_snooze),
                serviceAction(context, REQUEST_SNOOZE, RingtoneService.ACTION_SNOOZE, alarmId),
            ).addAction(
                0,
                context.getString(R.string.action_dismiss),
                serviceAction(context, REQUEST_DISMISS, RingtoneService.ACTION_STOP, alarmId),
            ).build()
    }

    private fun serviceAction(
        context: Context,
        requestCode: Int,
        action: String,
        alarmId: Long,
    ): PendingIntent =
        PendingIntent.getService(
            context,
            requestCode,
            Intent(context, RingtoneService::class.java)
                .setAction(action)
                .putExtra(RingtoneService.EXTRA_ALARM_ID, alarmId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
