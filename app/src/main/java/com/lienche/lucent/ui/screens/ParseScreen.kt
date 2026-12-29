package com.lienche.lucent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.ModeComment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.lienche.lucent.BuildConfig
import com.lienche.lucent.data.DouyinMedia
import com.lienche.lucent.data.MediaType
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
    onAcceptClipboardSuggestion: () -> Unit,
    onDismissClipboardSuggestion: () -> Unit,
    onSaveToGallery: () -> Unit,
    onCancelDownload: () -> Unit,
    onSaveCoverImage: (DouyinMedia) -> Unit,
    onSaveSinglePhoto: (String, Int, DouyinMedia) -> Unit,
    onCopyDirectUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onPreviewVideo: (DouyinMedia) -> Unit,
    onOpenUpdateDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // --- Top Brand Header ---
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "琉璃",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        text = "Lucent",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                        color = colors.accentCyan,
                    )
                }
                Text(
                    text = "抖音无水印极速解析 · 液态玻璃美学",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }

            if (uiState.hasAvailableUpdate) {
                LiquidGlassChip(
                    onClick = onOpenUpdateDialog,
                    accentTint = colors.accentRose,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdateAlt,
                        contentDescription = "有新版本",
                        tint = colors.accentRose,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "新版本",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary,
                    )
                }
            } else {
                LiquidGlassChip {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        // --- Smart Clipboard Detection Banner ---
        AnimatedVisibility(
            visible = !uiState.clipboardSuggestion.isNullOrBlank(),
            enter = fadeIn() + expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)),
            exit = fadeOut() + shrinkVertically(),
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onAcceptClipboardSuggestion),
                cornerRadius = 22.dp,
                accentTint = colors.accentCyan,
                blurRadius = 16.dp,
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
                            .background(colors.accentCyan.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accentCyan,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "检测到剪贴板中的抖音链接",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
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
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = colors.accentCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "粘贴抖音链接或分享口令",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }

                // Recessed translucent input well
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.glassInputFill)
                        .border(
                            width = 1.dp,
                            color = colors.glassRimTop.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(20.dp),
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    if (uiState.inputText.isEmpty()) {
                        Text(
                            text = "例如：复制打开抖音 https://v.douyin.com/...\n支持无水印视频、高清图文，也支持从抖音直接分享到本应用",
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

                // Action Buttons Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    val isParsing = uiState.parseState is ParseUiState.Parsing
                    LiquidGlassButton(
                        onClick = onParseClick,
                        enabled = !isParsing,
                        accentTint = colors.accentCyan,
                        height = 46.dp,
                    ) {
                        if (isParsing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(17.dp),
                                strokeWidth = 2.dp,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "解析中...",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "解析无水印",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                            )
                        }
                    }
                }
            }
        }

        // --- Parse Output Area ---
        AnimatedContent(
            targetState = uiState.parseState,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "parse_result_content",
        ) { state ->
            when (state) {
                is ParseUiState.Idle -> {
                    WelcomeGuideCard()
                }
                is ParseUiState.Parsing -> {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 28.dp,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(34.dp),
                                strokeWidth = 3.dp,
                                color = colors.accentCyan,
                            )
                            Text(
                                text = "正在穿透短链并提取无水印原画流...",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "优先使用直连引擎，保障高清与私密安全",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted,
                            )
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
                        downloadState = uiState.downloadState,
                        onSaveToGallery = onSaveToGallery,
                        onCancelDownload = onCancelDownload,
                        onSaveCoverImage = { onSaveCoverImage(state.media) },
                        onSaveSinglePhoto = { url, idx -> onSaveSinglePhoto(url, idx, state.media) },
                        onCopyDirectUrl = onCopyDirectUrl,
                        onShareUrl = onShareUrl,
                        onPreviewVideo = { onPreviewVideo(state.media) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ParsedMediaResultCard(
    media: DouyinMedia,
    downloadState: DownloadUiState,
    onSaveToGallery: () -> Unit,
    onCancelDownload: () -> Unit,
    onSaveCoverImage: () -> Unit,
    onSaveSinglePhoto: (String, Int) -> Unit,
    onCopyDirectUrl: (String) -> Unit,
    onShareUrl: (String) -> Unit,
    onPreviewVideo: () -> Unit,
) {
    val colors = LocalLucentColors.current

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 30.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // --- Cover / Media Visual Hero ---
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
                    // Subtle gradient vignette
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
                    // Center Floating Play Glass Orb
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .align(Alignment.Center)
                            .clip(CircleShape)
                            .background(Color(0x55FFFFFF))
                            .border(1.2.dp, Color(0xBBFFFFFF), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "播放预览",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }

                    // Top-left & bottom-right quality badges
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MediaOverlayBadge(text = "无水印", accent = colors.accentCyan)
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
                // Photo Carousel (图文) Horizontal Gallery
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
                                tint = colors.accentCyan,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "无水印图文 · 共 ${media.imageUrls.size} 张",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                        }
                        Text(
                            text = "点击单张可单独存相册",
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
                        color = colors.accentCyan,
                    )
                }
            }

            // --- Video Caption ---
            Text(
                text = media.title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textPrimary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )

            // --- Stats Pills ---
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

            // --- Primary Download / Gallery Progress Section ---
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
                                color = colors.accentCyan,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                strokeCap = StrokeCap.Round,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = colors.accentCyan,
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
                            accentTint = colors.accentCyan,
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
                            accentTint = colors.accentCyan,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "重试下载到相册",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                            )
                        }
                    }
                }
                is DownloadUiState.Idle -> {
                    LiquidGlassButton(
                        onClick = onSaveToGallery,
                        accentTint = colors.accentCyan,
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
                            text = if (media.type == MediaType.VIDEO) {
                                "下载无水印视频到相册"
                            } else {
                                "一键保存全部 ${media.imageUrls.size} 张原图到相册"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary,
                        )
                    }
                }
            }

            // --- Secondary Quick Glass Chips ---
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (media.type == MediaType.VIDEO) {
                    item {
                        LiquidGlassChip(onClick = onPreviewVideo) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = colors.accentCyan,
                                modifier = Modifier.size(15.dp),
                            )
                            Text("原画预览", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        }
                    }
                    item {
                        LiquidGlassChip(onClick = { onCopyDirectUrl(media.videoUrl) }) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text("复制无水印直链", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        }
                    }
                }
                if (media.coverUrl.isNotBlank()) {
                    item {
                        LiquidGlassChip(onClick = onSaveCoverImage) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = colors.accentViolet,
                                modifier = Modifier.size(14.dp),
                            )
                            Text("保存封面", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                        }
                    }
                }
                item {
                    val targetShare = if (media.type == MediaType.VIDEO) media.videoUrl else media.resolvedUrl
                    LiquidGlassChip(onClick = { onShareUrl(targetShare) }) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = null,
                            tint = colors.accentRose,
                            modifier = Modifier.size(14.dp),
                        )
                        Text("分享直链", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                    }
                }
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
                if (accent != null) accent.copy(alpha = 0.85f) else Color(0x88080D1B),
            )
            .border(0.8.dp, Color(0x66FFFFFF), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (accent != null) Color(0xFF04131E) else Color.White,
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
                text = "优雅解析 · 三步入库",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            GuideStepRow(
                step = "01",
                title = "复制抖音分享链接",
                desc = "在抖音点击「分享 → 复制链接」，或直接点「更多」分享至琉璃",
            )
            GuideStepRow(
                step = "02",
                title = "本地直连无水印提取",
                desc = "自动剥离水印并优先匹配高清原画视频流与无水印图文",
            )
            GuideStepRow(
                step = "03",
                title = "一键直存手机相册",
                desc = "通过 Android MediaStore 原生写入相册 Movies/Lucent 与 Pictures/Lucent",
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
                .background(colors.accentCyan.copy(alpha = 0.18f))
                .border(1.dp, colors.accentCyan.copy(alpha = 0.5f), CircleShape),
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
