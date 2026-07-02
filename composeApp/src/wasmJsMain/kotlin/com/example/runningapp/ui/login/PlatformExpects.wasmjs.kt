package com.example.runningapp.ui.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

// js() can only be a single expression in a top-level function in Kotlin/Wasm
@JsFun("(url) => { window.location.href = url; }")
private external fun jsNavigate(url: String)

@Composable
actual fun NikeWebView(
    onAccessTokenCaptured: (token: String) -> Unit,
    onTokensReceived: (access: String, refresh: String, expiresIn: Long) -> Unit,
    modifier: Modifier
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Nike login — Web implementation coming soon")
    }
}

@Composable
actual fun StravaOAuthLauncher(url: String, onLaunched: () -> Unit) {
    LaunchedEffect(url) {
        jsNavigate(url)
        onLaunched()
    }
}
