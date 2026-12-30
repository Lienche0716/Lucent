package com.lienche.lucent.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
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
 * Off-screen stealth WebView fallback extractor for both Douyin (`window._ROUTER_DATA`)
 * and Xiaohongshu (`window.__INITIAL_STATE__`).
 * Invoked ONLY when direct HTTP SSR encounters WAF or client-hydrated JS shells.
 */
class WebViewFallbackExtractor(
    private val context: Context,
) {
    suspend fun extractRouterData(url: String, userAgent: String, timeoutMs: Long = 12_000L): String? {
        val js = "(function(){ return window._ROUTER_DATA ? JSON.stringify(window._ROUTER_DATA) : null; })();"
        return extractJsVariable(url, userAgent, js, requiredToken = "loaderData", timeoutMs = timeoutMs)
    }

    suspend fun extractInitialState(url: String, userAgent: String, timeoutMs: Long = 13_000L): String? {
        val js = "(function(){ try { return window.__INITIAL_STATE__ ? JSON.stringify(window.__INITIAL_STATE__) : null; } catch(e){ return null; } })();"
        return extractJsVariable(url, userAgent, js, requiredToken = "note", timeoutMs = timeoutMs)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun extractJsVariable(
        url: String,
        userAgent: String,
        jsExpr: String,
        requiredToken: String,
        timeoutMs: Long,
    ): String? {
        return withTimeoutOrNull(timeoutMs) {
            withContext(Dispatchers.Main) {
                suspendCancellableCoroutine { cont ->
                    var finished = false
                    val handler = Handler(Looper.getMainLooper())
                    val webView = WebView(context.applicationContext)

                    fun finish(result: String?) {
                        if (!finished) {
                            finished = true
                            handler.removeCallbacksAndMessages(null)
                            runCatching {
                                webView.stopLoading()
                                webView.loadUrl("about:blank")
                                webView.destroy()
                            }
                            if (cont.isActive) cont.resume(result)
                        }
                    }

                    cont.invokeOnCancellation {
                        handler.removeCallbacksAndMessages(null)
                        runCatching {
                            webView.stopLoading()
                            webView.destroy()
                        }
                    }

                    fun pollJs(attemptsLeft: Int) {
                        if (finished || attemptsLeft <= 0) return
                        webView.evaluateJavascript(jsExpr) { raw ->
                            if (finished) return@evaluateJavascript
                            if (!raw.isNullOrBlank() && raw != "null") {
                                val unescaped = runCatching {
                                    JSONTokener(raw).nextValue() as? String
                                }.getOrNull()
                                if (!unescaped.isNullOrBlank() && unescaped.contains(requiredToken)) {
                                    finish(unescaped)
                                    return@evaluateJavascript
                                }
                            }
                            if (attemptsLeft > 1) {
                                handler.postDelayed({ pollJs(attemptsLeft - 1) }, 550L)
                            }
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
                            pollJs(attemptsLeft = 8)
                        }
                    }

                    webView.loadUrl(url)
                }
            }
        }
    }
}
