package com.example.runningapp

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.example.runningapp.navigation.AppNavGraph

@Composable
fun App() {
    MaterialTheme {
        AppNavGraph()
    }
}
