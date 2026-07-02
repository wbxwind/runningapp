package com.example.runningapp.ui.login

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

@Composable
actual fun NikeWebView(
    onAccessTokenCaptured: (token: String) -> Unit,
    onTokensReceived: (access: String, refresh: String, expiresIn: Long) -> Unit,
    modifier: Modifier
) {
    // TODO: implement with WKWebView via UIKitView
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Nike login — iOS implementation coming soon")
    }
}

@Composable
actual fun StravaOAuthLauncher(url: String, onLaunched: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(url) {
        NSURL.URLWithString(url)?.let { UIApplication.sharedApplication.openURL(it) }
        onLaunched()
    }
}
