package com.lienche.lucent.data

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONTokener
import kotlin.coroutines.resume

/**
 * Off-screen stealth WebView fallback extractor.
 * Invoked ONLY if direct HTTP SSR parsing encounters an anti-bot JS shell,
 * allowing Android's built-in Chromium runtime to hydrate `window._ROUTER_DATA` cleanly on-device.
 */
class WebViewFallbackExtractor(
    private val context: Context,
) {
    @SuppressLint("SetJavaScriptEnabled")
    suspend fun extractRouterData(url: String, userAgent: String, timeoutMs: Long = 12_000L): String? {
        return withTimeoutOrNull(timeoutMs) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    var finished = false
                    val webView = WebView(context.applicationContext)

                    fun finish(result: String?) {
                        if (!finished) {
                            finished = true
                            runCatching {
                                webView.stopLoading()
                                webView.loadUrl("about:blank")
                                webView.destroy()
                            }
                            if (cont.isActive) cont.resume(result)
                        }
                    }

                    cont.invokeOnCancellation {
                        runCatching {
                            webView.stopLoading()
                            webView.destroy()
                        }
                    }

                    webView.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadsImagesAutomatically = false
                        blockNetworkImage = true
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        userAgentString = userAgent
                    }

                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val scheme = request?.url?.scheme?.lowercase()
                            return scheme != "http" && scheme != "https"
                        }

                        override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                            if (finished || view == null) return
                            view.evaluateJavascript(
                                "(function(){ return window._ROUTER_DATA ? JSON.stringify(window._ROUTER_DATA) : null; })();",
                            ) { raw ->
                                if (raw.isNullOrBlank() || raw == "null") return@evaluateJavascript
                                val unescaped = runCatching {
                                    JSONTokener(raw).nextValue() as? String
                                }.getOrNull()
                                if (!unescaped.isNullOrBlank() && unescaped.contains("loaderData")) {
                                    finish(unescaped)
                                }
                            }
                        }
                    }

                    webView.loadUrl(url)
                }
            }
        }
    }
}
