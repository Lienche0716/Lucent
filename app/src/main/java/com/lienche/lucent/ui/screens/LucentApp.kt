package com.lienche.lucent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lienche.lucent.BuildConfig
import com.lienche.lucent.data.DouyinMedia
import com.lienche.lucent.data.GitHubReleaseInfo
import com.lienche.lucent.data.formatFileSize
import com.lienche.lucent.ui.glass.LiquidGlassBottomNav
import com.lienche.lucent.ui.glass.LiquidGlassButton
import com.lienche.lucent.ui.glass.LiquidGlassCard
import com.lienche.lucent.ui.glass.LiquidGlassChip
import com.lienche.lucent.ui.glass.LiquidGlassConfig
import com.lienche.lucent.ui.glass.LiquidNavTab
import com.lienche.lucent.ui.glass.LocalLiquidBackdrop
import com.lienche.lucent.ui.glass.LocalPageBackdrop
import com.lienche.lucent.ui.glass.captureLiquidBackdrop
import com.lienche.lucent.ui.glass.liquidGlass
import com.lienche.lucent.ui.glass.rememberLiquidBackdrop
import com.lienche.lucent.ui.theme.AuroraBackdrop
import com.lienche.lucent.ui.theme.LocalLucentColors
import com.lienche.lucent.ui.theme.LucentTheme
import java.io.File

@Composable
fun LucentApp(
    uiState: LucentUiState,
    viewModel: MainViewModel,
    onPasteFromClipboard: () -> Unit,
    onCopyDirectUrl: (String) -> Unit,
    onCopyCaption: (String, String) -> Unit,
    onShareUrl: (String) -> Unit,
    onRequestSaveToGallery: (DouyinMedia) -> Unit,
    onRequestInstallApk: (File) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
) {
    LucentTheme(
        themeMode = uiState.settings.themeMode,
        wallpaperStyle = uiState.settings.wallpaperStyle,
    ) {
        val colors = LocalLucentColors.current

        val wallpaperBackdrop = rememberLiquidBackdrop(
            chromaticDispersionEnabled = uiState.settings.chromaticDispersion,
            refractionStrength = uiState.settings.refractionStrength,
        )
        val pageBackdrop = rememberLiquidBackdrop(
            chromaticDispersionEnabled = uiState.settings.chromaticDispersion,
            refractionStrength = uiState.settings.refractionStrength,
        )

        CompositionLocalProvider(
            LocalLiquidBackdrop provides wallpaperBackdrop,
            LocalPageBackdrop provides pageBackdrop,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // --- Captured Full-Page Layer (Wallpaper + Scrolling Content) ---
                // Both Pinned Top Liquid Glass Bar & Pinned Bottom Liquid Glass Dock sample this live!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .captureLiquidBackdrop(pageBackdrop),
                ) {
                    AuroraBackdrop(
                        ambientCoverUrl = uiState.activeCoverForAurora,
                        modifier = Modifier
                            .fillMaxSize()
                            .captureLiquidBackdrop(wallpaperBackdrop),
                    )

                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = uiState.selectedTab,
                            transitionSpec = {
                                val forward = targetState > initialState
                                val slideSpec = tween<androidx.compose.ui.unit.IntOffset>(
                                    durationMillis = 280,
                                    easing = FastOutSlowInEasing,
                                )
                                val enter = slideInHorizontally(slideSpec) { w ->
                                    if (forward) w / 9 else -w / 9
                                } + fadeIn(tween(240)) + scaleIn(
                                    initialScale = 0.985f,
                                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                                )
                                val exit = slideOutHorizontally(slideSpec) { w ->
                                    if (forward) -w / 10 else w / 10
                                } + fadeOut(tween(170))
                                enter togetherWith exit
                            },
                            label = "lucent_tabs",
                        ) { tabIndex ->
                            when (tabIndex) {
                                0 -> ParseScreen(
                                    uiState = uiState,
                                    onInputChanged = viewModel::onInputChanged,
                                    onPasteFromClipboard = onPasteFromClipboard,
                                    onClearInput = viewModel::clearInput,
                                    onParseClick = viewModel::parseCurrentInput,
                                    onSelectQuality = viewModel::selectQuality,
                                    onAcceptClipboardSuggestion = viewModel::acceptClipboardSuggestion,
                                    onDismissClipboardSuggestion = viewModel::dismissClipboardSuggestion,
                                    onSaveToGallery = {
                                        val media = (uiState.parseState as? ParseUiState.Success)?.media
                                        if (media != null) onRequestSaveToGallery(media)
                                    },
                                    onCancelDownload = viewModel::cancelDownload,
                                    onSaveCoverImage = { media ->
                                        viewModel.saveSingleImageToGallery(
                                            imageUrl = media.coverUrl,
                                            fileBaseName = "${media.safeFileName}_cover",
                                            media = media,
                                        )
                                    },
                                    onSaveSinglePhoto = { url, idx, media ->
                                        viewModel.saveSingleImageToGallery(
                                            imageUrl = url,
                                            fileBaseName = "${media.safeFileName}_$idx",
                                            media = media,
                                            backupUrl = media.backupImageUrls.getOrNull(idx - 1),
                                        )
                                    },
                                    onSaveLivePhotos = viewModel::saveLivePhotosToGallery,
                                    onCopyDirectUrl = onCopyDirectUrl,
                                    onCopyCaption = onCopyCaption,
                                    onShareUrl = onShareUrl,
                                    onPreviewVideo = viewModel::openVideoPreview,
                                    onOpenYuanbaoLogin = { viewModel.openWebAuth(WebAuthTarget.YUANBAO) },
                                )
                                1 -> HistoryScreen(
                                    records = uiState.history,
                                    selectedFilter = uiState.historyFilter,
                                    onSelectFilter = viewModel::setHistoryFilter,
                                    onSelectRecord = viewModel::loadFromHistory,
                                    onCopyCaption = { record ->
                                        onCopyCaption(record.media.fullCaption, "已一键复制完整文案")
                                    },
                                    onQuickDownload = { record -> onRequestSaveToGallery(record.media) },
                                    onDeleteRecord = viewModel::deleteHistoryRecord,
                                )
                                else -> SettingsScreen(
                                    settings = uiState.settings,
                                    updateState = uiState.updateState,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onSelectTheme = viewModel::setThemeMode,
                                    onSelectWallpaper = viewModel::setWallpaperStyle,
                                    onCheckForUpdate = { viewModel.checkForUpdates(silent = false) },
                                    onOpenUpdateDialog = viewModel::openUpdateDialog,
                                    onOpenWebAuth = viewModel::openWebAuth,
                                    onClearPlatformAuth = viewModel::clearPlatformAuth,
                                    onOpenExternalUrl = onOpenExternalUrl,
                                )
                            }
                        }
                    }
                }

                // --- Soft Top Status-Bar Scrim so clock/battery never clash with scrolling content ---
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    colors.backgroundBase.copy(alpha = 0.72f),
                                    colors.backgroundBase.copy(alpha = 0.28f),
                                    Color.Transparent,
                                ),
                            ),
                        ),
                )

                // --- Pinned Floating Liquid Glass Top Header Bar (Refracts scrolling content live!) ---
                LucentPinnedTopBar(
                    uiState = uiState,
                    onOpenUpdateDialog = viewModel::openUpdateDialog,
                    onClearHistory = viewModel::clearAllHistory,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 8.dp)
                        .fillMaxWidth(),
                )

                // --- Floating Draggable iOS 26 Liquid Glass Bottom Navigation Dock ---
                LiquidGlassBottomNav(
                    tabs = listOf(
                        LiquidNavTab("解析", Icons.Rounded.AutoAwesome),
                        LiquidNavTab("记录", Icons.Rounded.History),
                        LiquidNavTab("设置", Icons.Rounded.Tune, badgeDot = uiState.hasAvailableUpdate),
                    ),
                    selectedIndex = uiState.selectedTab,
                    onSelect = viewModel::selectTab,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 26.dp, vertical = 14.dp)
                        .fillMaxWidth(),
                )

                // --- Dynamic-Island Crystal Glass Toast Pill (positioned cleanly below pinned Top Bar) ---
                AnimatedVisibility(
                    visible = !uiState.toastMessage.isNullOrBlank(),
                    enter = fadeIn(tween(180)) + slideInVertically(
                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                    ) { -it },
                    exit = fadeOut(tween(180)) + slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 74.dp, start = 24.dp, end = 24.dp),
                ) {
                    LiquidGlassChip(
                        accentTint = colors.accentCyan,
                        floatingOverlay = true,
                    ) {
                        Text(
                            text = uiState.toastMessage.orEmpty(),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // --- In-App HD Watermark-Free Video Preview Modal ---
                uiState.previewMedia?.let { previewMedia ->
                    VideoPreviewDialog(
                        media = previewMedia,
                        selectedQuality = uiState.selectedQualityOption,
                        onDismiss = viewModel::closeVideoPreview,
                        onSaveClick = { onRequestSaveToGallery(previewMedia) },
                    )
                }

                // --- Built-in WebView Auth Dialog (WeChat Channels Yuanbao / Bilibili optional) ---
                uiState.webAuthDialogTarget?.let { authTarget ->
                    WebAuthDialog(
                        target = authTarget,
                        onDismiss = viewModel::closeWebAuth,
                        onCookieCaptured = { cookie -> viewModel.onWebAuthCaptured(authTarget, cookie) },
                    )
                }

                // --- Floating Liquid Glass Online Update Dialog ---
                if (uiState.showUpdateDialog) {
                    val release = when (val s = uiState.updateState) {
                        is UpdateUiState.Available -> s.release
                        is UpdateUiState.Downloading -> s.release
                        is UpdateUiState.ReadyToInstall -> s.release
                        else -> null
                    }
                    if (release != null) {
                        LiquidUpdateDialog(
                            release = release,
                            updateState = uiState.updateState,
                            onDismiss = viewModel::dismissUpdateDialog,
                            onDownload = { viewModel.startUpdateDownload(release) },
                            onCancelDownload = { viewModel.cancelUpdateDownload(release) },
                            onInstall = onRequestInstallApk,
                            onOpenReleasePage = { onOpenExternalUrl(release.htmlUrl) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pinned Floating Liquid Glass Top Header Bar.
 * Remains anchored cleanly beneath the status bar while refracting scrolling cards & media underneath.
 */
@Composable
private fun LucentPinnedTopBar(
    uiState: LucentUiState,
    onOpenUpdateDialog: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    val pageBackdrop = LocalPageBackdrop.current ?: LocalLiquidBackdrop.current

    Row(
        modifier = modifier
            .height(58.dp)
            .liquidGlass(
                backdrop = pageBackdrop,
                shape = RoundedCornerShape(50),
                config = LiquidGlassConfig(
                    blurRadius = 7.dp,
                    refractionHeight = 18.dp,
                    refractionAmount = 28.dp,
                    vibrancySaturation = 1.56f,
                    surfaceTint = if (colors.isDark) Color(0x52101521) else Color(0x66FFFFFF),
                    elevation = 16.dp,
                    rimWidth = 1.3.dp,
                    dispersionBoost = 1.5f,
                ),
                isDark = colors.isDark,
                rimColor = colors.glassRimTop,
                shadowColor = colors.shadowColor,
            )
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = uiState.selectedTab,
            transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
            label = "pinned_top_title",
            modifier = Modifier.weight(1f),
        ) { tab ->
            when (tab) {
                0 -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "琉璃",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Lucent",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                        color = colors.accentCyan,
                    )
                    Text(
                        text = "· 4 平台无水印",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted,
                        maxLines = 1,
                    )
                }
                1 -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "解析记录",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "共 ${uiState.history.size} 条",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textMuted,
                    )
                }
                else -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "偏好与更新",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Lucent",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentCyan,
                    )
                }
            }
        }

        // Right contextual pill
        when {
            uiState.selectedTab == 1 && uiState.history.isNotEmpty() -> {
                LiquidGlassChip(onClick = onClearHistory, accentTint = colors.dangerRed) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "清空记录",
                        tint = colors.dangerRed,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "清空",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            uiState.hasAvailableUpdate -> {
                LiquidGlassChip(
                    onClick = onOpenUpdateDialog,
                    accentTint = colors.accentRose,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdateAlt,
                        contentDescription = "有新版本",
                        tint = colors.accentRose,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "新版本",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            else -> {
                LiquidGlassChip {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textSecondary,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiquidUpdateDialog(
    release: GitHubReleaseInfo,
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: (File) -> Unit,
    onOpenReleasePage: () -> Unit,
) {
    val colors = LocalLucentColors.current
    Dialog(
        onDismissRequest = {
            if (updateState !is UpdateUiState.Downloading) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB3050812))
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center,
        ) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 30.dp,
                accentTint = colors.accentCyan,
                usePageBackdrop = true,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "发现新版本 ${release.tagName}",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} → ${release.tagName} · ${formatFileSize(release.apkSizeBytes)} · ${release.sourceChannel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentCyan,
                            )
                        }
                        if (updateState !is UpdateUiState.Downloading) {
                            LiquidGlassButton(onClick = onDismiss, height = 38.dp) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "关闭",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 72.dp, max = 230.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.glassInputFill)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                            .padding(14.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = release.changelog,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }

                    when (updateState) {
                        is UpdateUiState.Downloading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = updateState.progress.statusText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary,
                                )
                                LinearProgressIndicator(
                                    progress = { updateState.progress.fraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = colors.accentCyan,
                                    trackColor = Color.White.copy(alpha = 0.15f),
                                    strokeCap = StrokeCap.Round,
                                )
                                LiquidGlassButton(
                                    onClick = onCancelDownload,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("取消下载", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                }
                            }
                        }
                        is UpdateUiState.ReadyToInstall -> {
                            LiquidGlassButton(
                                onClick = { onInstall(updateState.apkFile) },
                                accentTint = colors.accentEmerald,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.InstallMobile,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text("立即安装更新", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                            }
                        }
                        else -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (release.htmlUrl.isNotBlank()) {
                                    LiquidGlassButton(onClick = onOpenReleasePage) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text("详情", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                    }
                                }
                                LiquidGlassButton(
                                    onClick = onDownload,
                                    accentTint = colors.accentCyan,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDownload,
                                        contentDescription = null,
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text("在线下载更新", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
