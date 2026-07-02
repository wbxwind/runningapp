package com.example.runningapp.ui.login

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

private val INTERCEPT_SCRIPT = """
(function() {
  if (window.__nrcAuthInjected) return; window.__nrcAuthInjected = true;
  function tryCapture(text) {
    try { var d = JSON.parse(text);
      if (d && d.access_token && d.refresh_token) { NikeAuth.onTokens(d.access_token, d.refresh_token, d.expires_in || 3600); }
    } catch(e) {} }
  var _f = window.fetch; window.fetch = function() { return _f.apply(this,arguments).then(function(r){ r.clone().text().then(tryCapture).catch(function(){}); return r; }); };
  var _s = XMLHttpRequest.prototype.send; XMLHttpRequest.prototype.send = function() { this.addEventListener('load', function() { tryCapture(this.responseText); }); _s.apply(this,arguments); };
})();
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun NikeWebView(
    onAccessTokenCaptured: (token: String) -> Unit,
    onTokensReceived: (access: String, refresh: String, expiresIn: Long) -> Unit,
    modifier: Modifier
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled  = true
                    userAgentString    = settings.userAgentString.replace("; wv", "")
                }
                addJavascriptInterface(object : Any() {
                    @JavascriptInterface fun onTokens(a: String, r: String, e: Long) = onTokensReceived(a, r, e)
                }, "NikeAuth")
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        if ("api.nike.com" in request.url.toString()) {
                            val auth = request.requestHeaders?.get("Authorization") ?: ""
                            if (auth.startsWith("Bearer ")) {
                                val t = auth.removePrefix("Bearer ").trim()
                                if (t.length > 20) onAccessTokenCaptured(t)
                            }
                        }
                        return null
                    }
                    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) = view.evaluateJavascript(INTERCEPT_SCRIPT, null)
                    override fun onPageFinished(view: WebView, url: String) = view.evaluateJavascript(INTERCEPT_SCRIPT, null)
                }
                loadUrl("https://www.nike.com/login")
            }
        }
    )
}

@Composable
actual fun StravaOAuthLauncher(url: String, onLaunched: () -> Unit) {
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(url) {
        CustomTabsIntent.Builder().build().launchUrl(context, Uri.parse(url))
        onLaunched()
    }
}
