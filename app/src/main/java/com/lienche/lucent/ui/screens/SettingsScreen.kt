package com.lienche.lucent.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lienche.lucent.BuildConfig
import com.lienche.lucent.data.AppSettings
import com.lienche.lucent.ui.glass.LiquidGlassButton
import com.lienche.lucent.ui.glass.LiquidGlassCard
import com.lienche.lucent.ui.glass.LiquidGlassChip
import com.lienche.lucent.ui.theme.LocalLucentColors
import com.lienche.lucent.ui.theme.ThemeMode
import com.lienche.lucent.ui.theme.WallpaperStyle

@Composable
fun SettingsScreen(
    settings: AppSettings,
    updateState: UpdateUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectWallpaper: (WallpaperStyle) -> Unit,
    onCheckForUpdate: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onOpenWebAuth: (WebAuthTarget) -> Unit,
    onClearPlatformAuth: (WebAuthTarget) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    val scrollState = rememberScrollState()
    var showRepoEditor by remember { mutableStateOf(false) }
    var showManualCookieEditor by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 82.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // --- 1. Multi-Channel Online Update Card ---
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
            accentTint = if (updateState is UpdateUiState.Available) colors.accentRose else colors.accentCyan,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            tint = colors.accentCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "多通道在线更新",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                    }
                    LiquidGlassChip {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentCyan,
                        )
                    }
                }

                val statusText = when (updateState) {
                    is UpdateUiState.Idle -> "更新源：${settings.githubOwner}/${settings.githubRepo}（已启用 jsDelivr + gh-proxy 多线路容灾）"
                    is UpdateUiState.Checking -> "正在通过 GitHub API 与国内加速节点检测最新版本..."
                    is UpdateUiState.UpToDate -> "已是最新版本 (${updateState.latestTag ?: "v${BuildConfig.VERSION_NAME}"}) · 检测线路：${updateState.channel}"
                    is UpdateUiState.Available -> "发现新版本 ${updateState.release.tagName}（${updateState.release.sourceChannel}）"
                    is UpdateUiState.Downloading -> "正在下载更新包：${updateState.progress.statusText}"
                    is UpdateUiState.ReadyToInstall -> "新版本 ${updateState.release.tagName} 已就绪，可立即安装"
                    is UpdateUiState.Error -> updateState.message
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (updateState is UpdateUiState.Error) colors.dangerRed else colors.textSecondary,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val isChecking = updateState is UpdateUiState.Checking
                    val hasUpdate = updateState is UpdateUiState.Available ||
                        updateState is UpdateUiState.Downloading ||
                        updateState is UpdateUiState.ReadyToInstall

                    LiquidGlassButton(
                        onClick = if (hasUpdate) onOpenUpdateDialog else onCheckForUpdate,
                        enabled = !isChecking,
                        accentTint = if (hasUpdate) colors.accentRose else colors.accentCyan,
                        height = 46.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.textPrimary,
                            )
                            Text("检测中...", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                        } else {
                            Icon(
                                imageVector = if (hasUpdate) Icons.Rounded.CloudDownload else Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (hasUpdate) "查看更新并安装" else "立即检查更新",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                            )
                        }
                    }

                    LiquidGlassButton(
                        onClick = { showRepoEditor = !showRepoEditor },
                        height = 46.dp,
                    ) {
                        Text(
                            text = if (showRepoEditor) "收起" else "仓库源",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                    }
                }

                SettingsSwitchRow(
                    title = "启动时自动检查更新",
                    subtitle = "优先通过高速镜像与 GitHub API 自动感知新版本",
                    checked = settings.autoCheckUpdates,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(autoCheckUpdates = checked) } },
                )

                SettingsSwitchRow(
                    title = "国内加速节点优先（推荐开启）",
                    subtitle = "无需代理直连检测更新并加速拉取 APK（gh-proxy / jsDelivr）",
                    checked = settings.useGithubMirror,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(useGithubMirror = checked) } },
                )

                if (showRepoEditor) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "自定义 GitHub 更新仓库",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassCompactInput(
                                label = "Owner",
                                value = settings.githubOwner,
                                onValueChange = { v -> onUpdateSettings { it.copy(githubOwner = v.trim()) } },
                                modifier = Modifier.weight(1f),
                            )
                            GlassCompactInput(
                                label = "Repo",
                                value = settings.githubRepo,
                                onValueChange = { v -> onUpdateSettings { it.copy(githubRepo = v.trim()) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (settings.useGithubMirror) {
                            GlassCompactInput(
                                label = "首选加速代理前缀",
                                value = settings.githubMirrorPrefix,
                                onValueChange = { v -> onUpdateSettings { it.copy(githubMirrorPrefix = v.trim()) } },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        // --- 2. Sculpted Silk Wallpaper & Liquid Glass Optics Card ---
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = colors.accentViolet,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "丝绸质感背景与液态玻璃",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }

                // 2x2 Curated Studio Wallpaper Grid
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WallpaperSwatchCard(
                            style = WallpaperStyle.ABYSSAL_SILK,
                            selected = settings.wallpaperStyle == WallpaperStyle.ABYSSAL_SILK,
                            swatchColors = listOf(Color(0xFF060B16), Color(0xFF1A3A6A), Color(0xFF9AC8FF)),
                            onClick = { onSelectWallpaper(WallpaperStyle.ABYSSAL_SILK) },
                            modifier = Modifier.weight(1f),
                        )
                        WallpaperSwatchCard(
                            style = WallpaperStyle.PORCELAIN_MIST,
                            selected = settings.wallpaperStyle == WallpaperStyle.PORCELAIN_MIST,
                            swatchColors = listOf(Color(0xFFE7EEF7), Color(0xFFB5CFF2), Color(0xFFFFFFFF)),
                            onClick = { onSelectWallpaper(WallpaperStyle.PORCELAIN_MIST) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WallpaperSwatchCard(
                            style = WallpaperStyle.MOLTEN_AMBER,
                            selected = settings.wallpaperStyle == WallpaperStyle.MOLTEN_AMBER,
                            swatchColors = listOf(Color(0xFF120C08), Color(0xFF7D4822), Color(0xFFFFD8A8)),
                            onClick = { onSelectWallpaper(WallpaperStyle.MOLTEN_AMBER) },
                            modifier = Modifier.weight(1f),
                        )
                        WallpaperSwatchCard(
                            style = WallpaperStyle.ALPINE_GLASS,
                            selected = settings.wallpaperStyle == WallpaperStyle.ALPINE_GLASS,
                            swatchColors = listOf(Color(0xFF061418), Color(0xFF1E6E74), Color(0xFFB8FAF0)),
                            onClick = { onSelectWallpaper(WallpaperStyle.ALPINE_GLASS) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Follow-system quick toggle row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) colors.accentCyan.copy(alpha = 0.22f) else colors.glassInputFill,
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.accentCyan.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50),
                                )
                                .clickable { onSelectTheme(mode) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected) colors.textPrimary else colors.textSecondary,
                            )
                        }
                    }
                }

                val supportsAgsl = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                SettingsSwitchRow(
                    title = "七色棱镜色散 (Chromatic Dispersion)",
                    subtitle = if (supportsAgsl) {
                        "在液态玻璃透镜曲面边缘启用 AGSL 7 通道光谱色散"
                    } else {
                        "需要 Android 13+（当前设备自动使用高透磨砂质感）"
                    },
                    checked = settings.chromaticDispersion && supportsAgsl,
                    enabled = supportsAgsl,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(chromaticDispersion = checked) } },
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "液态凸透镜折射强度",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "${(settings.refractionStrength * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentCyan,
                        )
                    }
                    Slider(
                        value = settings.refractionStrength,
                        onValueChange = { v -> onUpdateSettings { it.copy(refractionStrength = v) } },
                        valueRange = 0f..1.4f,
                        enabled = supportsAgsl,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accentCyan,
                            activeTrackColor = colors.accentCyan,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f),
                        ),
                    )
                }
            }
        }

        // --- 3. Parser Engine Settings ---
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = colors.accentEmerald,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "多平台解析与相册保存",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }

                SettingsSwitchRow(
                    title = "剪贴板链接自动感知",
                    subtitle = "返回应用时自动识别抖音、小红书、B站与视频号分享链接",
                    checked = settings.autoClipboardDetect,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(autoClipboardDetect = checked) } },
                )

                SettingsSwitchRow(
                    title = "优先匹配最高画质无水印流",
                    subtitle = "自动按分辨率与码率优先提取最高清晰度视频与原图",
                    checked = settings.preferHdStream,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(preferHdStream = checked) } },
                )

                SettingsSwitchRow(
                    title = "启用多线路兜底解析",
                    subtitle = "当直连 SSR 与内置浏览器引擎受限时，自动切换备用接口",
                    checked = settings.enableFallbackApis,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(enableFallbackApis = checked) } },
                )
            }
        }

        // --- 3.5 Platform Session Authorization (WeChat Channels Yuanbao & Optional Bilibili 1080P+) ---
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = Color(0xFF2AD178),
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "视频号 / B站 授权（仅存本机）",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                    }
                    Text(
                        text = if (showManualCookieEditor) "收起手动" else "手动 Cookie",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accentCyan,
                        modifier = Modifier.clickable { showManualCookieEditor = !showManualCookieEditor },
                    )
                }

                // WeChat Channels Yuanbao row
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "微信视频号 · 腾讯元宝授权",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = if (settings.hasYuanbaoAuth) {
                                    "已授权登录态，可直接解析 weixin.qq.com/sph 链接"
                                } else {
                                    "视频号官方限制匿名直连，登录一次元宝即可解锁"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.hasYuanbaoAuth) Color(0xFF2AD178) else colors.textMuted,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LiquidGlassChip(
                                onClick = { onOpenWebAuth(WebAuthTarget.YUANBAO) },
                                accentTint = Color(0xFF2AD178),
                            ) {
                                Text(
                                    text = if (settings.hasYuanbaoAuth) "重登" else "登录",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            if (settings.hasYuanbaoAuth) {
                                LiquidGlassChip(onClick = { onClearPlatformAuth(WebAuthTarget.YUANBAO) }) {
                                    Text(
                                        text = "清除",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                    // Bilibili optional 1080P+ row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "B站高清增强（可选）",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = if (settings.hasBilibiliAuth) {
                                    "已保存 B站登录态，优先解锁 1080P 高清 MP4"
                                } else {
                                    "免登录默认支持 720P/360P，登录可解锁 1080P+"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.hasBilibiliAuth) Color(0xFFFB7299) else colors.textMuted,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            LiquidGlassChip(
                                onClick = { onOpenWebAuth(WebAuthTarget.BILIBILI) },
                                accentTint = Color(0xFFFB7299),
                            ) {
                                Text(
                                    text = if (settings.hasBilibiliAuth) "重登" else "登录",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            if (settings.hasBilibiliAuth) {
                                LiquidGlassChip(onClick = { onClearPlatformAuth(WebAuthTarget.BILIBILI) }) {
                                    Text(
                                        text = "清除",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    if (showManualCookieEditor) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                        GlassCompactInput(
                            label = "元宝 Cookie（手动粘贴备用）",
                            value = settings.yuanbaoCookie,
                            onValueChange = { v -> onUpdateSettings { it.copy(yuanbaoCookie = v.trim()) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        GlassCompactInput(
                            label = "B站 SESSDATA / Cookie（可选）",
                            value = settings.bilibiliCookie,
                            onValueChange = { v -> onUpdateSettings { it.copy(bilibiliCookie = v.trim()) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // --- 4. About & Open Source Credits ---
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = colors.accentRose,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "关于 琉璃 Lucent",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }
                Text(
                    text = "支持抖音、小红书、B站与微信视频号无水印解析的 Android 液态玻璃美学应用。光学折射着色器致敬 Kyant0/AndroidLiquidGlass (Apache-2.0)；解析实现参考 JoeanAmier/XHS-Downloader、ga-ven/douyin-wx-video-download、ltaoo/wx_channels_download、BSY-shuo/douyin-dl 与 noctiro/DouyinDL。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiquidGlassChip(
                        onClick = {
                            onOpenExternalUrl("https://github.com/${settings.githubOwner}/${settings.githubRepo}")
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = colors.accentCyan,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "项目主页",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                        )
                    }
                    LiquidGlassChip(
                        onClick = {
                            onOpenExternalUrl("https://github.com/${settings.githubOwner}/${settings.githubRepo}/releases")
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accentViolet,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "历史版本",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperSwatchCard(
    style: WallpaperStyle,
    selected: Boolean,
    swatchColors: List<Color>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) colors.accentCyan.copy(alpha = 0.16f) else colors.glassInputFill,
            )
            .border(
                width = if (selected) 1.4.dp else 1.dp,
                color = if (selected) colors.accentCyan.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .padding(11.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(swatchColors))
                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (style.isLightPalette) Color(0xFF0C1524) else Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = style.label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
            Text(
                text = style.subtitle.substringBefore(" ·"),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalLucentColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) colors.textPrimary else colors.textMuted,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.accentCyan.copy(alpha = 0.78f),
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = Color.White.copy(alpha = 0.14f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.24f),
            ),
        )
    }
}

@Composable
private fun GlassCompactInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.glassInputFill)
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accentCyan),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
