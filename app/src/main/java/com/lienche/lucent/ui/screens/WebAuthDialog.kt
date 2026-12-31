package com.lienche.lucent.ui.screens

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lienche.lucent.ui.glass.LiquidGlassButton
import com.lienche.lucent.ui.glass.LiquidGlassCard
import com.lienche.lucent.ui.theme.LocalLucentColors

enum class WebAuthTarget(
    val title: String,
    val subtitle: String,
    val loginUrl: String,
    val cookieDomain: String,
) {
    YUANBAO(
        title = "登录腾讯元宝（解锁视频号）",
        subtitle = "登录后点击下方「已完成登录」，凭据仅保存在你的本机",
        loginUrl = "https://yuanbao.tencent.com/",
        cookieDomain = "https://yuanbao.tencent.com",
    ),
    BILIBILI(
        title = "登录 B站（解锁 1080P+）",
        subtitle = "可选登录以获取 SESSDATA，免登录默认支持 720P 高清",
        loginUrl = "https://passport.bilibili.com/login",
        cookieDomain = "https://www.bilibili.com",
    ),
}

/**
 * Floating Liquid Glass Built-in WebView Login Dialog.
 * Lets the user log into their own Yuanbao (for WeChat Channels) or Bilibili account directly
 * on their phone, then captures the local WebView cookie cleanly without needing a PC browser.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebAuthDialog(
    target: WebAuthTarget,
    onDismiss: () -> Unit,
    onCookieCaptured: (String) -> Unit,
) {
    val colors = LocalLucentColors.current
    var statusTip by remember { mutableStateOf(target.subtitle) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xC8050812))
                .padding(horizontal = 14.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 28.dp,
                usePageBackdrop = true,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text(
                                text = target.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = statusTip,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 2,
                            )
                        }
                        LiquidGlassButton(onClick = onDismiss, height = 38.dp) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(true)
                                WebView(ctx).apply {
                                    cm.setAcceptThirdPartyCookies(this, true)
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        databaseEnabled = true
                                        useWideViewPort = true
                                        loadWithOverviewMode = true
                                        cacheMode = WebSettings.LOAD_DEFAULT
                                        userAgentString =
                                            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                        ): Boolean {
                                            val scheme = request?.url?.scheme?.lowercase()
                                            return scheme != "http" && scheme != "https"
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            CookieManager.getInstance().flush()
                                            val cookies = CookieManager.getInstance().getCookie(target.cookieDomain).orEmpty()
                                            if (target == WebAuthTarget.YUANBAO &&
                                                (cookies.contains("hy_token") || cookies.contains("hy_user") || cookies.length > 120)
                                            ) {
                                                statusTip = "已检测到元宝登录状态，点击下方按钮即可保存授权"
                                            } else if (target == WebAuthTarget.BILIBILI && cookies.contains("SESSDATA=")) {
                                                statusTip = "已检测到 B站 SESSDATA，点击下方按钮即可解锁 1080P+"
                                            }
                                        }
                                    }
                                    loadUrl(target.loginUrl)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    LiquidGlassButton(
                        onClick = {
                            val cm = CookieManager.getInstance()
                            cm.flush()
                            val cookie = cm.getCookie(target.cookieDomain).orEmpty().trim()
                            if (cookie.isBlank()) {
                                statusTip = "尚未检测到有效登录 Cookie，请先完成页面登录再点击"
                            } else if (target == WebAuthTarget.BILIBILI && !cookie.contains("SESSDATA=")) {
                                statusTip = "未检测到 B站登录态（SESSDATA），请先完成登录"
                            } else {
                                onCookieCaptured(cookie)
                            }
                        },
                        accentTint = colors.accentEmerald,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "已完成登录，保存授权",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
