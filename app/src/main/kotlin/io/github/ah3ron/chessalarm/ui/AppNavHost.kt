package io.github.ah3ron.chessalarm.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.ah3ron.chessalarm.ui.settings.SettingsScreen

object Routes {
    const val ALARMS = "alarms"
    const val EDIT = "edit"
    const val SETTINGS = "settings"
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Routes.ALARMS) {
        composable(Routes.ALARMS) {
            AlarmsListScreen(
                onEditAlarm = { alarmId -> navController.navigate("${Routes.EDIT}/$alarmId") },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(
            route = "${Routes.EDIT}/{alarmId}",
            arguments =
                listOf(
                    navArgument("alarmId") {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                ),
        ) { entry ->
            EditAlarmScreen(
                alarmId = entry.arguments?.getLong("alarmId") ?: -1L,
                onDone = { navController.popBackStack() },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
