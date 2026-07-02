package com.example.runningapp.ui.login

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Platform-specific WebView for Nike login.
 * Android: full WebView with JS injection + shouldInterceptRequest bearer capture.
 * iOS / Web: shows a "not yet available" placeholder.
 */
@Composable
expect fun NikeWebView(
    onAccessTokenCaptured: (token: String) -> Unit,
    onTokensReceived: (access: String, refresh: String, expiresIn: Long) -> Unit,
    modifier: Modifier = Modifier
)

/**
 * Platform-specific launcher for the Strava OAuth URL (Chrome Custom Tabs on Android,
 * ASWebAuthenticationSession stub on iOS, window.location stub on Web).
 */
@Composable
expect fun StravaOAuthLauncher(
    url: String,
    onLaunched: () -> Unit
)
