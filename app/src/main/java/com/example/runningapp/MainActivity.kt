package com.example.runningapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import com.example.runningapp.navigation.AppNavGraph

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            MaterialTheme {
                AppNavGraph()
            }
        }
    }

    // singleTop: called when the app is already running and a new intent arrives —
    // i.e. when Strava redirects to myapp://strava-callback after OAuth.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent) {
        val data = intent.data ?: return
        if (data.scheme == "myapp" && data.host == "strava-callback") {
            val code = data.getQueryParameter("code") ?: return
            (application as RunningApp).stravaAuthCode.value = code
        }
    }
}
