package io.github.ah3ron.chessalarm

import android.app.Application
import android.content.Context
import androidx.room.Room
import io.github.ah3ron.chessalarm.alarm.AlarmScheduler
import io.github.ah3ron.chessalarm.chess.PuzzleRepository
import io.github.ah3ron.chessalarm.data.AlarmDao
import io.github.ah3ron.chessalarm.data.AppDatabase
import io.github.ah3ron.chessalarm.data.SettingsRepository

/** Manual dependency container - small app, no DI framework needed. */
class AppContainer(
    context: Context,
) {
    private val database: AppDatabase =
        Room
            .databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "chess-alarm.db",
            ).build()

    val alarmDao: AlarmDao get() = database.alarmDao()
    val alarmScheduler = AlarmScheduler(context.applicationContext)
    val puzzleRepository = PuzzleRepository(context.applicationContext)
    val settingsRepository = SettingsRepository(context.applicationContext)
}

class ChessAlarmApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        io.github.ah3ron.chessalarm.alarm.AlarmNotification
            .createChannel(this)
    }

    companion object {
        fun container(context: Context): AppContainer = (context.applicationContext as ChessAlarmApp).container
    }
}
