package com.example.runningapp.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.runningapp.ui.login.NikeLoginScreen
import com.example.runningapp.ui.provider.ProviderSelectionScreen
import com.example.runningapp.ui.strava.StravaLoginScreen

object Routes {
    const val PROVIDER_SELECTION   = "provider_selection"
    const val NIKE_LOGIN           = "nike_login"
    const val NIKE_ACTIVITY_LIST   = "nike_activity_list"
    const val NIKE_ACTIVITY_DETAIL = "nike_activity_detail/{activityId}"
    fun nikeDetail(id: String)     = "nike_activity_detail/$id"

    const val STRAVA_LOGIN           = "strava_login"
    const val STRAVA_ACTIVITY_LIST   = "strava_activity_list"
    const val STRAVA_ACTIVITY_DETAIL = "strava_activity_detail/{activityId}"
    fun stravaDetail(id: Long)       = "strava_activity_detail/$id"
}

@Composable
fun AppNavGraph(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Routes.PROVIDER_SELECTION) {

        composable(Routes.PROVIDER_SELECTION) {
            ProviderSelectionScreen(
                onNike   = { navController.navigate(Routes.NIKE_LOGIN) },
                onStrava = { navController.navigate(Routes.STRAVA_LOGIN) }
            )
        }

        // ── Nike ─────────────────────────────────────────────────────────────
        composable(Routes.NIKE_LOGIN) {
            NikeLoginScreen(
                onLoginSuccess = {
                    navController.navigate(Routes.NIKE_ACTIVITY_LIST) {
                        popUpTo(Routes.PROVIDER_SELECTION) { inclusive = false }
                    }
                },
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.NIKE_ACTIVITY_LIST) {
            // Placeholder — wire up ActivityListScreen here
            androidx.compose.material3.Text("Nike Activity List — TODO")
        }

        composable(Routes.NIKE_ACTIVITY_DETAIL) { back ->
            val id = back.arguments?.getString("activityId") ?: return@composable
            androidx.compose.material3.Text("Nike Detail $id — TODO")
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
            androidx.compose.material3.Text("Strava Activity List — TODO")
        }

        composable(Routes.STRAVA_ACTIVITY_DETAIL) { back ->
            val id = back.arguments?.getString("activityId")?.toLongOrNull() ?: return@composable
            androidx.compose.material3.Text("Strava Detail $id — TODO")
        }
    }
}
