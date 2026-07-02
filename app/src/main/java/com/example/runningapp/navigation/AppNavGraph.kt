package com.example.runningapp.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.runningapp.ui.activities.ActivityListScreen
import com.example.runningapp.ui.detail.ActivityDetailScreen
import com.example.runningapp.ui.login.WebViewLoginScreen
import com.example.runningapp.ui.provider.ProviderSelectionScreen
import com.example.runningapp.ui.strava.StravaActivityDetailScreen
import com.example.runningapp.ui.strava.StravaActivityListScreen
import com.example.runningapp.ui.strava.StravaLoginScreen

object Routes {
    const val PROVIDER_SELECTION = "provider_selection"

    // Nike
    const val LOGIN = "login"
    const val ACTIVITY_LIST = "activity_list"
    const val ACTIVITY_DETAIL = "activity_detail/{activityId}"
    fun activityDetail(id: String) = "activity_detail/$id"

    // Strava
    const val STRAVA_LOGIN = "strava_login"
    const val STRAVA_ACTIVITY_LIST = "strava_activity_list"
    const val STRAVA_ACTIVITY_DETAIL = "strava_activity_detail/{activityId}"
    fun stravaActivityDetail(id: Long) = "strava_activity_detail/$id"
}

@Composable
fun AppNavGraph(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Routes.PROVIDER_SELECTION) {

        // ── Provider selection ───────────────────────────────────────────────
        composable(Routes.PROVIDER_SELECTION) {
            ProviderSelectionScreen(
                onNike = { navController.navigate(Routes.LOGIN) },
                onStrava = { navController.navigate(Routes.STRAVA_LOGIN) }
            )
        }

        // ── Nike ─────────────────────────────────────────────────────────────
        composable(Routes.LOGIN) {
            WebViewLoginScreen(
                onLoginSuccess = {
                    navController.navigate(Routes.ACTIVITY_LIST) {
                        popUpTo(Routes.PROVIDER_SELECTION) { inclusive = false }
                    }
                }
            )
        }
        composable(Routes.ACTIVITY_LIST) {
            ActivityListScreen(
                onActivityClick = { id -> navController.navigate(Routes.activityDetail(id)) },
                onLogout = {
                    navController.navigate(Routes.PROVIDER_SELECTION) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.ACTIVITY_DETAIL) { back ->
            val id = back.arguments?.getString("activityId") ?: return@composable
            ActivityDetailScreen(activityId = id, onBack = { navController.popBackStack() })
        }

        // ── Strava ────────────────────────────────────────────────────────────
        composable(Routes.STRAVA_LOGIN) {
            StravaLoginScreen(
                onLoginSuccess = {
                    navController.navigate(Routes.STRAVA_ACTIVITY_LIST) {
                        popUpTo(Routes.PROVIDER_SELECTION) { inclusive = false }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.STRAVA_ACTIVITY_LIST) {
            StravaActivityListScreen(
                onActivityClick = { id -> navController.navigate(Routes.stravaActivityDetail(id)) },
                onLogout = {
                    navController.navigate(Routes.PROVIDER_SELECTION) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.STRAVA_ACTIVITY_DETAIL) { back ->
            val id = back.arguments?.getString("activityId")?.toLongOrNull() ?: return@composable
            StravaActivityDetailScreen(activityId = id, onBack = { navController.popBackStack() })
        }
    }
}
