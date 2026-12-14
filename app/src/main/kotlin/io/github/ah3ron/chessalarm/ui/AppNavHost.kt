package io.github.ah3ron.chessalarm.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    // Deletion happens in the editor, but the undo snackbar lives on the list,
    // so the id travels back through the nav host.
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

    NavHost(navController = navController, startDestination = Routes.ALARMS) {
        composable(Routes.ALARMS) {
            AlarmsListScreen(
                onEditAlarm = { alarmId -> navController.navigate("${Routes.EDIT}/$alarmId") },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                pendingDeleteId = pendingDeleteId,
                onPendingDeleteHandled = { pendingDeleteId = null },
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
                onDeleted = { alarmId ->
                    pendingDeleteId = alarmId
                    navController.popBackStack()
                },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
