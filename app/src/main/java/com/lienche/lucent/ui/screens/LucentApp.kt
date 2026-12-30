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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.InstallMobile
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import com.lienche.lucent.ui.glass.LiquidNavTab
import com.lienche.lucent.ui.glass.LocalLiquidBackdrop
import com.lienche.lucent.ui.glass.LocalPageBackdrop
import com.lienche.lucent.ui.glass.captureLiquidBackdrop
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

        // Two-tier real-time optical backdrop:
        // Tier 1 (wallpaperBackdrop): captures sculpted silk studio wallpaper for main cards
        // Tier 2 (pageBackdrop): captures wallpaper + ALL scrolling page cards/photos/text for floating nav bar & overlays!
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
                // Everything inside here is live-sampled & optically refracted by the floating Liquid Glass Dock & Modals!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .captureLiquidBackdrop(pageBackdrop),
                ) {
                    // 1. Sculpted Silk GPU Studio Wallpaper + Ambient Cover Canvas
                    AuroraBackdrop(
                        ambientCoverUrl = uiState.activeCoverForAurora,
                        modifier = Modifier
                            .fillMaxSize()
                            .captureLiquidBackdrop(wallpaperBackdrop),
                    )

                    // 2. Main Tab Content with silky directional slide + subtle scale transitions
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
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
                                    onShareUrl = onShareUrl,
                                    onPreviewVideo = viewModel::openVideoPreview,
                                    onOpenUpdateDialog = viewModel::openUpdateDialog,
                                )
                                1 -> HistoryScreen(
                                    records = uiState.history,
                                    onSelectRecord = viewModel::loadFromHistory,
                                    onQuickDownload = { record -> onRequestSaveToGallery(record.media) },
                                    onDeleteRecord = viewModel::deleteHistoryRecord,
                                    onClearAll = viewModel::clearAllHistory,
                                )
                                else -> SettingsScreen(
                                    settings = uiState.settings,
                                    updateState = uiState.updateState,
                                    onUpdateSettings = viewModel::updateSettings,
                                    onSelectTheme = viewModel::setThemeMode,
                                    onSelectWallpaper = viewModel::setWallpaperStyle,
                                    onCheckForUpdate = { viewModel.checkForUpdates(silent = false) },
                                    onOpenUpdateDialog = viewModel::openUpdateDialog,
                                    onOpenExternalUrl = onOpenExternalUrl,
                                )
                            }
                        }
                    }
                }

                // 3. Floating Draggable iOS 26 Liquid Glass Bottom Navigation Dock
                //    Samples `pageBackdrop` — watch scrolling video covers & text bend through the curved glass!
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

                // 4. Floating Dynamic-Island Crystal Glass Toast Pill (samples live page backdrop!)
                AnimatedVisibility(
                    visible = !uiState.toastMessage.isNullOrBlank(),
                    enter = fadeIn(tween(180)) + slideInVertically(
                        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
                    ) { -it },
                    exit = fadeOut(tween(180)) + slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 12.dp, start = 24.dp, end = 24.dp),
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

                // 5. In-App HD Watermark-Free Video Preview Modal
                uiState.previewMedia?.let { previewMedia ->
                    VideoPreviewDialog(
                        media = previewMedia,
                        onDismiss = viewModel::closeVideoPreview,
                        onSaveClick = { onRequestSaveToGallery(previewMedia) },
                    )
                }

                // 6. Floating Liquid Glass Online Update Dialog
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
