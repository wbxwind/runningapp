package com.example.runningapp.ui.login

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel

// Secondary capture: wraps fetch + XHR to grab auth response bodies that contain both tokens.
// Guard flag prevents double-injection.
private val INTERCEPT_SCRIPT = """
(function() {
  if (window.__nrcAuthInjected) return;
  window.__nrcAuthInjected = true;

  function tryCapture(text) {
    try {
      var d = JSON.parse(text);
      if (d && d.access_token && d.refresh_token) {
        NikeAuth.onTokens(d.access_token, d.refresh_token, d.expires_in || 3600);
      }
    } catch(e) {}
  }

  var _fetch = window.fetch;
  window.fetch = function() {
    return _fetch.apply(this, arguments).then(function(response) {
      response.clone().text().then(tryCapture).catch(function(){});
      return response;
    });
  };

  var _send = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.send = function() {
    this.addEventListener('load', function() { tryCapture(this.responseText); });
    _send.apply(this, arguments);
  };
})();
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebViewLoginScreen(
    viewModel: WebViewLoginViewModel = viewModel(),
    onLoginSuccess: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var pageTitle by remember { mutableStateOf("Sign in to Nike") }
    val webViewRef = remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(state) {
        if (state is WebViewLoginViewModel.State.Success) onLoginSuccess()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(pageTitle) },
                navigationIcon = {
                    IconButton(onClick = { webViewRef.value?.goBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (state) {
                is WebViewLoginViewModel.State.Checking,
                is WebViewLoginViewModel.State.Success -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is WebViewLoginViewModel.State.Saving -> {
                    NikeWebView(viewModel, webViewRef, onTitleChanged = { pageTitle = it })
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                else -> NikeWebView(viewModel, webViewRef, onTitleChanged = { pageTitle = it })
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun NikeWebView(
    viewModel: WebViewLoginViewModel,
    webViewRef: androidx.compose.runtime.MutableState<WebView?>,
    onTitleChanged: (String) -> Unit
) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                webViewRef.value = this

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    setSupportMultipleWindows(false)
                    // Drop "wv" so Nike doesn't block the WebView user-agent
                    userAgentString = settings.userAgentString.replace("; wv", "")
                }

                addJavascriptInterface(
                    NikeAuthBridge(
                        onTokens = { access, refresh, expiresIn ->
                            viewModel.onTokensReceived(access, refresh, expiresIn)
                        }
                    ),
                    "NikeAuth"
                )

                webViewClient = object : WebViewClient() {

                    // PRIMARY: intercept any request to api.nike.com and grab the Bearer token
                    // from the Authorization header. This fires the moment Nike's SPA makes its
                    // first authenticated API call after login — no need to parse response bodies.
                    override fun shouldInterceptRequest(
                        view: WebView,
                        request: WebResourceRequest
                    ): WebResourceResponse? {
                        val url = request.url.toString()
                        if ("api.nike.com" in url) {
                            val auth = request.requestHeaders?.get("Authorization") ?: ""
                            if (auth.startsWith("Bearer ")) {
                                val token = auth.removePrefix("Bearer ").trim()
                                if (token.length > 20) {
                                    viewModel.onAccessTokenCaptured(token)
                                }
                            }
                        }
                        return null
                    }

                    // SECONDARY: inject script to also try to capture refresh_token from the
                    // auth response body (gives us silent-refresh capability if successful)
                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                        view.evaluateJavascript(INTERCEPT_SCRIPT, null)
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        view.title?.takeIf { it.isNotBlank() }?.let(onTitleChanged)
                        view.evaluateJavascript(INTERCEPT_SCRIPT, null)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest
                    ): Boolean {
                        view.evaluateJavascript(INTERCEPT_SCRIPT, null)
                        return false
                    }
                }

                loadUrl("https://www.nike.com/login")
            }
        }
    )
}

private class NikeAuthBridge(
    private val onTokens: (accessToken: String, refreshToken: String, expiresIn: Long) -> Unit
) {
    @JavascriptInterface
    fun onTokens(accessToken: String, refreshToken: String, expiresIn: Long) {
        onTokens.invoke(accessToken, refreshToken, expiresIn)
    }
}
