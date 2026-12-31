package com.lienche.lucent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.ModeComment
import androidx.compose.material.icons.rounded.MotionPhotosOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.lienche.lucent.data.DouyinMedia
import com.lienche.lucent.data.MediaPlatform
import com.lienche.lucent.data.MediaType
import com.lienche.lucent.data.VideoQualityOption
import com.lienche.lucent.data.formatCompactCount
import com.lienche.lucent.ui.glass.LiquidGlassButton
import com.lienche.lucent.ui.glass.LiquidGlassCard
import com.lienche.lucent.ui.glass.LiquidGlassChip
import com.lienche.lucent.ui.theme.LocalLucentColors

@Composable
fun ParseScreen(
    uiState: LucentUiState,
    onInputChanged: (String) -> Unit,
    onPasteFromClipboard: () -> Unit,
    onClearInput: () -> Unit,
    onParseClick: () -> Unit,
    onSelectQuality: (VideoQualityOption) -> Unit,
    onAcceptClipboardSuggestion: () -> Unit,
    onDismissClipboardSuggestion: () -> Unit,
    onSaveToGallery: () -> Unit,
    onCancelDownload: () -> Unit,
    onSaveCoverImage: (DouyinMedia) -> Unit,
    onSaveSinglePhoto: (String, Int, DouyinMedia) -> Unit,
    onSaveLivePhotos: (DouyinMedia) -> Unit,
    onCopyDirectUrl: (String) -> Unit,
    onCopyCaption: (String, String) -> Unit,
    onShareUrl: (String) -> Unit,
    onPreviewVideo: (DouyinMedia) -> Unit,
    onOpenYuanbaoLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 82.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // --- Smart Clipboard Detection Banner ---
        AnimatedVisibility(
            visible = !uiState.clipboardSuggestion.isNullOrBlank(),
            enter = fadeIn(tween(220)) + expandVertically(spring(dampingRatio = 0.78f, stiffness = 360f)),
            exit = fadeOut(tween(160)) + shrinkVertically(),
        ) {
            val platformName = uiState.clipboardPlatform?.displayName ?: "视频"
            val bannerAccent = platformAccentColor(uiState.clipboardPlatform, colors)
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAcceptClipboardSuggestion),
                cornerRadius = 22.dp,
                accentTint = bannerAccent,
                blurRadius = 8.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(bannerAccent.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = bannerAccent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "检测到剪贴板中的${platformName}链接 · 点击一键解析",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = uiState.clipboardSuggestion.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "忽略",
                        tint = colors.textMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(onClick = onDismissClipboardSuggestion),
                    )
                }
            }
        }

        // --- Hero Liquid Glass Link Input Dock ---
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 380f)),
            cornerRadius = 28.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = colors.accentCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "粘贴分享链接或口令",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { PlatformMiniTag("抖音", colors.accentCyan) }
                        item { PlatformMiniTag("小红书", colors.accentRose) }
                        item { PlatformMiniTag("B站", Color(0xFFFB7299)) }
                        item { PlatformMiniTag("微信视频号", Color(0xFF2AD178)) }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.glassInputFill)
                        .border(
                            width = 1.dp,
                            color = colors.glassRimTop.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(20.dp),
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (uiState.inputText.isEmpty()) {
                        Text(
                            text = "支持 抖音 · 小红书 · B站(b23.tv/BV号) · 微信视频号(weixin.qq.com/sph)\n自动识别平台、多档位画质选择并一键存相册",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                        )
                    }
                    BasicTextField(
                        value = uiState.inputText,
                        onValueChange = onInputChanged,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accentCyan),
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onParseClick() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Single-line guaranteed action bar (fixed "立即解析" wrap bug!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassChip(onClick = onPasteFromClipboard) {
                        Icon(
                            imageVector = Icons.Rounded.ContentPaste,
                            contentDescription = "粘贴",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "粘贴",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    if (uiState.inputText.isNotBlank()) {
                        LiquidGlassChip(onClick = onClearInput) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清空",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "清空",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    val isParsing = uiState.parseState is ParseUiState.Parsing
                    LiquidGlassButton(
                        onClick = onParseClick,
                        enabled = !isParsing,
                        accentTint = colors.accentCyan,
                        height = 44.dp,
                    ) {
                        if (isParsing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "解析中",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = "立即解析",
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

        // --- Parse Result Showcase ---
        AnimatedContent(
            targetState = uiState.parseState,
            transitionSpec = {
                (fadeIn(tween(260)) + scaleIn(initialScale = 0.97f, animationSpec = spring(0.82f, 360f))) togetherWith
                    fadeOut(tween(170))
            },
            label = "parse_result_content",
        ) { state ->
            when (state) {
                is ParseUiState.Idle -> WelcomeGuideCard()
                is ParseUiState.Parsing -> ParsingGlassSkeletonCard(platformHint = state.platformHint)
                is ParseUiState.AuthRequired -> {
                    val accent = platformAccentColor(state.platform, colors)
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 28.dp,
                        accentTint = accent,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "需要一次授权解锁${state.platform.displayName}解析",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                            }
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                            LiquidGlassButton(
                                onClick = onOpenYuanbaoLogin,
                                accentTint = accent,
                                height = 48.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = null,
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "一键登录腾讯元宝并继续解析",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                is ParseUiState.Error -> {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 26.dp,
                        accentTint = colors.dangerRed,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.dangerRed,
                                modifier = Modifier.size(24.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "解析遇到一点问题",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                }
                is ParseUiState.Success -> {
                    ParsedMediaResultCard(
                        media = state.media,
                        selectedQuality = uiState.selectedQualityOption,
                        onSelectQuality = onSelectQuality,
                        downloadState = uiState.downloadState,
                        onSaveToGallery = onSaveToGallery,
                        onCancelDownload = onCancelDownload,
                        onSaveCoverImage = { onSaveCoverImage(state.media) },
                        onSaveSinglePhoto = { url, idx -> onSaveSinglePhoto(url, idx, state.media) },
                        onSaveLivePhotos = { onSaveLivePhotos(state.media) },
                        onCopyDirectUrl = onCopyDirectUrl,
                        onCopyCaption = onCopyCaption,
                        onShareUrl = onShareUrl,
                        onPreviewVideo = { onPreviewVideo(state.media) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformMiniTag(label: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.16f))
            .border(0.8.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun ParsingGlassSkeletonCard(platformHint: MediaPlatform?) {
    val colors = LocalLucentColors.current
    val shimmerTransition = rememberInfiniteTransition(label = "glass_shimmer")
    val shimmerX by shimmerTransition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_x",
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.25f),
            Color.White.copy(alpha = if (colors.isDark) 0.18f else 0.65f),
            Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.25f),
        ),
        start = Offset(shimmerX * 700f, 0f),
        end = Offset((shimmerX + 0.5f) * 700f, 350f),
    )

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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(shimmerBrush),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(30.dp),
                        strokeWidth = 2.6.dp,
                        color = colors.accentCyan,
                    )
                    Text(
                        text = "正在解析${platformHint?.displayName ?: "无水印"}原画资源...",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(shimmerBrush),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.48f)
                    .height(13.dp)
                    .clip(RoundedCornerShape(50))
                    .background(shimmerBrush),
            )
        }
    }
}

@Composable
private fun ParsedMediaResultCard(
    media: DouyinMedia,
    selectedQuality: VideoQualityOption?,
    onSelectQuality: (VideoQualityOption) -> Unit,
    downloadState: DownloadUiState,
    onSaveToGallery: () -> Unit,
    onCancelDownload: () -> Unit,
    onSaveCoverImage: () -> Unit,
    onSaveSinglePhoto: (String, Int) -> Unit,
    onSaveLivePhotos: () -> Unit,
    onCopyDirectUrl: (String) -> Unit,
    onCopyCaption: (String, String) -> Unit,
    onShareUrl: (String) -> Unit,
    onPreviewVideo: () -> Unit,
) {
    val colors = LocalLucentColors.current
    val haptic = LocalHapticFeedback.current
    val platformAccent = platformAccentColor(media.platform, colors)
    val qualities = media.effectiveQualityOptions
    val activeUrl = selectedQuality?.url?.takeIf { it.isNotBlank() } ?: media.videoUrl

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.82f, stiffness = 360f)),
        cornerRadius = 30.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // --- Cover / Photo Carousel Hero ---
            if (media.type == MediaType.VIDEO) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10.5f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF0A0E1B))
                        .clickable(onClick = onPreviewVideo),
                ) {
                    AsyncImage(
                        model = media.coverUrl,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x33000000),
                                        Color.Transparent,
                                        Color(0x88000000),
                                    ),
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .align(Alignment.Center)
                            .clip(CircleShape)
                            .background(Color(0x52FFFFFF))
                            .border(1.3.dp, Color(0xCCFFFFFF), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "播放预览",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MediaOverlayBadge(text = media.platform.displayName, accent = platformAccent)
                        MediaOverlayBadge(text = media.resolutionLabel)
                    }

                    if (media.durationLabel.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp),
                        ) {
                            MediaOverlayBadge(text = media.durationLabel)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Collections,
                                contentDescription = null,
                                tint = platformAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "${media.platform.displayName}无水印图文 · ${media.imageUrls.size} 张",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                        }
                        Text(
                            text = "点单张可单存",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted,
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                    ) {
                        itemsIndexed(media.imageUrls) { idx, imgUrl ->
                            Box(
                                modifier = Modifier
                                    .width(190.dp)
                                    .height(250.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF0A0E1B))
                                    .clickable { onSaveSinglePhoto(imgUrl, idx + 1) },
                            ) {
                                AsyncImage(
                                    model = imgUrl,
                                    contentDescription = "第 ${idx + 1} 张无水印图片",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp),
                                ) {
                                    MediaOverlayBadge(text = "${idx + 1} / ${media.imageUrls.size}")
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x88000000))
                                        .border(1.dp, Color(0x88FFFFFF), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "保存此图",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- Author & Metadata ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (media.authorAvatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = media.authorAvatarUrl,
                        contentDescription = media.authorName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(1.dp, colors.glassRimTop.copy(alpha = 0.6f), CircleShape),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "@${media.authorName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (media.musicTitle.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = media.musicTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                LiquidGlassChip {
                    Text(
                        text = media.engineUsed,
                        style = MaterialTheme.typography.labelSmall,
                        color = platformAccent,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            // --- Copyable & Expandable Caption Glass Box ---
            if (media.fullCaption.isNotBlank()) {
                CaptionGlassBox(
                    caption = media.fullCaption,
                    sectionLabel = if (media.description.isNotBlank()) "标题与简介文案" else "作品文案",
                    accentColor = platformAccent,
                    onCopyCaption = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onCopyCaption(media.fullCaption, "已一键复制完整文案")
                    },
                )
            }

            // --- Compact Stats Pills ---
            if (media.likeCount > 0 || media.commentCount > 0 || media.shareCount > 0) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (media.likeCount > 0) {
                        LiquidGlassChip {
                            Icon(
                                imageVector = Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                                tint = colors.accentRose,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = formatCompactCount(media.likeCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    if (media.commentCount > 0) {
                        LiquidGlassChip {
                            Icon(
                                imageVector = Icons.Rounded.ModeComment,
                                contentDescription = null,
                                tint = colors.accentCyan,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = formatCompactCount(media.commentCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                    if (media.shareCount > 0) {
                        LiquidGlassChip {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                tint = colors.accentViolet,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = formatCompactCount(media.shareCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }

            // --- Resolution / Quality Tier Picker (when Video has multiple quality tiers!) ---
            if (media.type == MediaType.VIDEO && qualities.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HighQuality,
                            contentDescription = null,
                            tint = platformAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "下载画质档位",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                        selectedQuality?.subLabel?.takeIf { it.isNotBlank() }?.let { sub ->
                            Text(
                                text = "· $sub",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(qualities, key = { it.id }) { option ->
                            val isSelected = selectedQuality?.id == option.id
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) {
                                            platformAccent.copy(alpha = if (colors.isDark) 0.24f else 0.18f)
                                        } else {
                                            colors.glassInputFill
                                        },
                                    )
                                    .border(
                                        width = if (isSelected) 1.3.dp else 0.9.dp,
                                        color = if (isSelected) {
                                            platformAccent.copy(alpha = 0.85f)
                                        } else {
                                            colors.glassRimTop.copy(alpha = 0.20f)
                                        },
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectQuality(option)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                if (option.subLabel.isNotBlank()) {
                                    Text(
                                        text = option.subLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) platformAccent else colors.textMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // --- Download & Gallery Saving Area ---
            val downloadButtonLabel = if (media.type == MediaType.VIDEO) {
                val tier = selectedQuality?.label?.takeIf { it.isNotBlank() }
                if (tier != null) "下载 $tier 无水印到相册" else "下载无水印视频到相册"
            } else {
                "一键保存全部 ${media.imageUrls.size} 张原图到相册"
            }

            when (downloadState) {
                is DownloadUiState.Downloading -> {
                    val animProgress by animateFloatAsState(
                        targetValue = downloadState.progress.fraction,
                        animationSpec = spring(stiffness = Spring.StiffnessLow),
                        label = "dl_progress",
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.glassInputFill)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = downloadState.progress.statusText.ifBlank { "正在保存到相册..." },
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "取消",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentRose,
                                modifier = Modifier
                                    .clickable(onClick = onCancelDownload)
                                    .padding(start = 10.dp),
                            )
                        }
                        if (downloadState.progress.fraction > 0f) {
                            LinearProgressIndicator(
                                progress = { animProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = platformAccent,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                strokeCap = StrokeCap.Round,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = platformAccent,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                strokeCap = StrokeCap.Round,
                            )
                        }
                    }
                }
                is DownloadUiState.Success -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.accentEmerald.copy(alpha = 0.16f))
                                .border(1.dp, colors.accentEmerald.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.accentEmerald,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "已保存到手机相册",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                )
                                Text(
                                    text = downloadState.result.displayLocation,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        LiquidGlassButton(
                            onClick = onSaveToGallery,
                            accentTint = platformAccent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "再次保存到相册",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                is DownloadUiState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "保存失败：${downloadState.message}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.dangerRed,
                        )
                        LiquidGlassButton(
                            onClick = onSaveToGallery,
                            accentTint = platformAccent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "重试保存到相册",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                is DownloadUiState.Idle -> {
                    LiquidGlassButton(
                        onClick = onSaveToGallery,
                        accentTint = platformAccent,
                        height = 54.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = downloadButtonLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // --- Secondary Quick Micro-Glass Chips ---
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (media.fullCaption.isNotBlank()) {
                    item {
                        LiquidGlassChip(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCopyCaption(media.fullCaption, "已一键复制完整文案")
                            },
                            accentTint = platformAccent,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = platformAccent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text("复制文案", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary, maxLines = 1)
                        }
                    }
                    if (media.hasHashtags && media.captionWithoutHashtags.isNotBlank()) {
                        item {
                            LiquidGlassChip(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onCopyCaption(media.captionWithoutHashtags, "已复制纯文案（已去除 #话题）")
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tag,
                                    contentDescription = null,
                                    tint = colors.accentViolet,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text("去话题复制", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary, maxLines = 1)
                            }
                        }
                    }
                }
                if (media.type == MediaType.VIDEO) {
                    item {
                        LiquidGlassChip(onClick = onPreviewVideo) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = colors.accentCyan,
                                modifier = Modifier.size(15.dp),
                            )
                            Text("原画预览", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary, maxLines = 1)
                        }
                    }
                    item {
                        LiquidGlassChip(onClick = { onCopyDirectUrl(activeUrl) }) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text("复制无水印直链", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary, maxLines = 1)
                        }
                    }
                }
                if (media.livePhotoVideoUrls.isNotEmpty()) {
                    item {
                        LiquidGlassChip(onClick = onSaveLivePhotos, accentTint = colors.accentRose) {
                            Icon(
                                imageVector = Icons.Rounded.MotionPhotosOn,
                                contentDescription = null,
                                tint = colors.accentRose,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                "保存 ${media.livePhotoVideoUrls.size} 条实况视频",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (media.coverUrl.isNotBlank() && media.type == MediaType.VIDEO) {
                    item {
                        LiquidGlassChip(onClick = onSaveCoverImage) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = colors.accentViolet,
                                modifier = Modifier.size(14.dp),
                            )
                            Text("保存封面", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary, maxLines = 1)
                        }
                    }
                }
                item {
                    val targetShare = if (media.type == MediaType.VIDEO) activeUrl else media.resolvedUrl
                    LiquidGlassChip(onClick = { onShareUrl(targetShare) }) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = colors.accentRose,
                            modifier = Modifier.size(14.dp),
                        )
                        Text("分享直链", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun CaptionGlassBox(
    caption: String,
    sectionLabel: String,
    accentColor: Color,
    onCopyCaption: () -> Unit,
) {
    val colors = LocalLucentColors.current
    var expanded by remember(caption) { mutableStateOf(false) }
    var hasOverflow by remember(caption) { mutableStateOf(false) }
    var justCopied by remember(caption) { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1800L)
            justCopied = false
        }
    }

    val isLongHint = caption.length > 110 || caption.count { it == '\n' } >= 4

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.glassInputFill)
            .border(
                width = 0.9.dp,
                color = colors.glassRimTop.copy(alpha = 0.22f),
                shape = RoundedCornerShape(18.dp),
            )
            .animateContentSize(spring(dampingRatio = 0.84f, stiffness = 400f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Subject,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = sectionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textSecondary,
                )
            }

            val pillAccent = if (justCopied) colors.accentEmerald else accentColor
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(pillAccent.copy(alpha = if (colors.isDark) 0.22f else 0.16f))
                    .border(
                        width = 0.9.dp,
                        color = pillAccent.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(50),
                    )
                    .clickable {
                        justCopied = true
                        onCopyCaption()
                    }
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (justCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "一键复制文案",
                    tint = pillAccent,
                    modifier = Modifier.size(13.dp),
                )
                Text(
                    text = if (justCopied) "已复制" else "一键复制",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        SelectionContainer {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                maxLines = if (expanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (!expanded) {
                        hasOverflow = result.hasVisualOverflow
                    }
                },
            )
        }

        if (hasOverflow || expanded || isLongHint) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = if (expanded) "收起文案" else "展开全部文案",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor,
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun MediaOverlayBadge(
    text: String,
    accent: Color? = null,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (accent != null) accent.copy(alpha = 0.88f) else Color(0x8A080D1B),
            )
            .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun WelcomeGuideCard() {
    val colors = LocalLucentColors.current
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 28.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "四大平台无水印 · 丝滑入库",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            GuideStepRow(
                step = "01",
                title = "复制任意平台分享链接",
                desc = "全面支持 抖音 · 小红书 · B站（b23.tv / BV号）· 微信视频号（sph 短链）",
            )
            GuideStepRow(
                step = "02",
                title = "自由选择清晰度档位",
                desc = "自动识别 4K / 1080P / 720P / H.264 / H.265 多档位无水印视频、高清图集与实况",
            )
            GuideStepRow(
                step = "03",
                title = "一键直存系统相册",
                desc = "原生写入 Movies/Lucent 与 Pictures/Lucent，解析记录支持按 4 大平台分类回顾",
            )
        }
    }
}

@Composable
private fun GuideStepRow(step: String, title: String, desc: String) {
    val colors = LocalLucentColors.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(colors.accentCyan.copy(alpha = 0.16f))
                .border(1.dp, colors.accentCyan.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = step,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.accentCyan,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
            )
            Text(
                text = desc,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}

internal fun platformAccentColor(
    platform: MediaPlatform?,
    colors: com.lienche.lucent.ui.theme.LucentColors,
): Color = when (platform) {
    MediaPlatform.XIAOHONGSHU -> colors.accentRose
    MediaPlatform.BILIBILI -> Color(0xFFFB7299)
    MediaPlatform.WECHAT_CHANNELS -> Color(0xFF2AD178)
    else -> colors.accentCyan
}
