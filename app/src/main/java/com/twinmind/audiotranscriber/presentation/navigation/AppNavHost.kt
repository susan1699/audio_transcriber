package com.twinmind.audiotranscriber.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.twinmind.audiotranscriber.presentation.dashboard.DashboardScreen
import com.twinmind.audiotranscriber.presentation.summary.SummaryScreen

object Screen {
    const val DASHBOARD = "dashboard"
    const val SUMMARY = "summary/{sessionId}"
    fun summary(sessionId: Long) = "summary/$sessionId"
}

@Composable
fun AppNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = Screen.DASHBOARD,
        modifier = modifier
    ) {
        composable(Screen.DASHBOARD) {
            DashboardScreen(
                onNavigateToSummary = { sessionId ->
                    navController.navigate(Screen.summary(sessionId))
                }
            )
        }
        composable(Screen.SUMMARY) { backStackEntry ->
            val sessionId = backStackEntry.arguments?.getString("sessionId")?.toLongOrNull()
            if (sessionId != null) {
                SummaryScreen(sessionId = sessionId)
            }
        }
    }
}