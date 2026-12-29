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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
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

@Composable
fun SettingsScreen(
    settings: AppSettings,
    updateState: UpdateUiState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onCheckForUpdate: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    val scrollState = rememberScrollState()
    var showRepoEditor by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "偏好与更新",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary,
            )
            Text(
                text = "液态玻璃光学参数、解析引擎与在线版本推送",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }

        // --- 1. In-App Online Update Card (GitHub Releases) ---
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
                            text = "在线版本更新",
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
                    is UpdateUiState.Idle -> "更新源：github.com/${settings.githubOwner}/${settings.githubRepo}"
                    is UpdateUiState.Checking -> "正在查询 GitHub Releases 最新版本..."
                    is UpdateUiState.UpToDate -> "已是最新版本 (${updateState.latestTag ?: "v${BuildConfig.VERSION_NAME}"})"
                    is UpdateUiState.Available -> "发现新版本 ${updateState.release.tagName}：${updateState.release.releaseTitle}"
                    is UpdateUiState.Downloading -> "正在下载更新包：${updateState.progress.statusText}"
                    is UpdateUiState.ReadyToInstall -> "新版本 ${updateState.release.tagName} 已下载，可立即安装"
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
                            Text("检查中...", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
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
                    subtitle = "检测到 GitHub 新 Release 时自动弹出版本说明",
                    checked = settings.autoCheckUpdates,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(autoCheckUpdates = checked) } },
                )

                SettingsSwitchRow(
                    title = "APK 下载加速通道",
                    subtitle = "直连 GitHub 较慢时，通过镜像代理加速拉取安装包",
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
                                label = "加速前缀",
                                value = settings.githubMirrorPrefix,
                                onValueChange = { v -> onUpdateSettings { it.copy(githubMirrorPrefix = v.trim()) } },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        // --- 2. Liquid Glass Visual & Theme Tuning Card ---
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
                        text = "液态玻璃与外观",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }

                // Theme Segmented Pills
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
                                    if (selected) colors.accentCyan.copy(alpha = 0.24f) else colors.glassInputFill,
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.accentCyan.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(50),
                                )
                                .clickable { onSelectTheme(mode) }
                                .padding(vertical = 10.dp),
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
                        "在液态玻璃边缘启用 AGSL 光谱折射色散效果"
                    } else {
                        "需要 Android 13+ (当前设备自动使用高质感磨砂玻璃)"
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
                            text = "液态折射透镜强度",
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
                        text = "解析与相册保存",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }

                SettingsSwitchRow(
                    title = "剪贴板抖音链接自动感知",
                    subtitle = "返回应用时自动识别复制的抖音口令并弹出快捷提示",
                    checked = settings.autoClipboardDetect,
                    onCheckedChange = { checked -> onUpdateSettings { it.copy(autoClipboardDetect = checked) } },
                )

                SettingsSwitchRow(
                    title = "优先匹配 1080p 原画无水印流",
                    subtitle = "自动按码率与分辨率排序选择最高清晰度无水印视频",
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
                    text = "开源优雅的 Android 抖音无水印解析下载工具。液态玻璃 AGSL 折射与色散光学着色器灵感及数学模型致敬 Kyant0/AndroidLiquidGlass (Apache-2.0)；多引擎直连解析与相册入库架构参考 BSY-shuo/douyin-dl 与 noctiro/DouyinDL。",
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
