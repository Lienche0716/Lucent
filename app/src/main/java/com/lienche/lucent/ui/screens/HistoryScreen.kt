package com.lienche.lucent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.lienche.lucent.data.HistoryRecord
import com.lienche.lucent.data.MediaPlatform
import com.lienche.lucent.data.MediaType
import com.lienche.lucent.ui.glass.LiquidGlassCard
import com.lienche.lucent.ui.theme.LocalLucentColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    records: List<HistoryRecord>,
    selectedFilter: HistoryFilter,
    onSelectFilter: (HistoryFilter) -> Unit,
    onSelectRecord: (HistoryRecord) -> Unit,
    onCopyCaption: (HistoryRecord) -> Unit,
    onQuickDownload: (HistoryRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLucentColors.current
    val haptic = LocalHapticFeedback.current

    val counts = remember(records) {
        mapOf(
            HistoryFilter.ALL to records.size,
            HistoryFilter.DOUYIN to records.count { it.media.platform == MediaPlatform.DOUYIN },
            HistoryFilter.XIAOHONGSHU to records.count { it.media.platform == MediaPlatform.XIAOHONGSHU },
            HistoryFilter.BILIBILI to records.count { it.media.platform == MediaPlatform.BILIBILI },
            HistoryFilter.WECHAT_CHANNELS to records.count { it.media.platform == MediaPlatform.WECHAT_CHANNELS },
            HistoryFilter.SAVED to records.count { it.savedToGallery },
        )
    }

    val filteredRecords = remember(records, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> records
            HistoryFilter.DOUYIN -> records.filter { it.media.platform == MediaPlatform.DOUYIN }
            HistoryFilter.XIAOHONGSHU -> records.filter { it.media.platform == MediaPlatform.XIAOHONGSHU }
            HistoryFilter.BILIBILI -> records.filter { it.media.platform == MediaPlatform.BILIBILI }
            HistoryFilter.WECHAT_CHANNELS -> records.filter { it.media.platform == MediaPlatform.WECHAT_CHANNELS }
            HistoryFilter.SAVED -> records.filter { it.savedToGallery }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 82.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // --- Platform & Status Category Filter Strip ---
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            blurRadius = 8.dp,
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(HistoryFilter.entries) { filter ->
                    val isSelected = selectedFilter == filter
                    val count = counts[filter] ?: 0
                    val accent = when (filter) {
                        HistoryFilter.XIAOHONGSHU -> colors.accentRose
                        HistoryFilter.BILIBILI -> Color(0xFFFB7299)
                        HistoryFilter.WECHAT_CHANNELS -> Color(0xFF2AD178)
                        HistoryFilter.SAVED -> colors.accentEmerald
                        else -> colors.accentCyan
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isSelected) {
                                    accent.copy(alpha = if (colors.isDark) 0.26f else 0.20f)
                                } else {
                                    Color.Transparent
                                },
                            )
                            .border(
                                width = if (isSelected) 1.1.dp else 0.8.dp,
                                color = if (isSelected) {
                                    accent.copy(alpha = 0.82f)
                                } else {
                                    colors.glassRimTop.copy(alpha = 0.16f)
                                },
                                shape = RoundedCornerShape(50),
                            )
                            .clickable {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectFilter(filter)
                                }
                            }
                            .padding(horizontal = 13.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            maxLines = 1,
                            softWrap = false,
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isSelected) accent.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.10f),
                                )
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSelected) colors.textPrimary else colors.textMuted,
                            )
                        }
                    }
                }
            }
        }

        if (filteredRecords.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 128.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(colors.accentCyan.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = colors.accentCyan,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        val emptyTitle = when (selectedFilter) {
                            HistoryFilter.ALL -> "暂无解析记录"
                            HistoryFilter.DOUYIN -> "暂无抖音解析记录"
                            HistoryFilter.XIAOHONGSHU -> "暂无小红书解析记录"
                            HistoryFilter.BILIBILI -> "暂无 B站 解析记录"
                            HistoryFilter.WECHAT_CHANNELS -> "暂无视频号解析记录"
                            HistoryFilter.SAVED -> "暂无已存入相册的作品"
                        }
                        Text(
                            text = emptyTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                        )
                        Text(
                            text = "在首页解析抖音、小红书、B站或视频号作品后将自动归档，点击任意卡片即可回看或重选清晰度下载",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 128.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filteredRecords, key = { it.media.awemeId }) { record ->
                    HistoryGlassRow(
                        record = record,
                        onClick = { onSelectRecord(record) },
                        onCopyCaption = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCopyCaption(record)
                        },
                        onDownload = { onQuickDownload(record) },
                        onDelete = { onDeleteRecord(record.media.awemeId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryGlassRow(
    record: HistoryRecord,
    onClick: () -> Unit,
    onCopyCaption: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalLucentColors.current
    val media = record.media
    val timeText = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(media.parsedAtMillis))
    val platformAccent = platformAccentColor(media.platform, colors)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = 24.dp,
        blurRadius = 10.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 98.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0A0E1B)),
            ) {
                AsyncImage(
                    model = media.coverUrl,
                    contentDescription = media.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(Color(0x99060913)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (media.type == MediaType.VIDEO) Icons.Rounded.PlayArrow else Icons.Rounded.Collections,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "@${media.authorName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "· $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(platformAccent.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = media.platform.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = platformAccent,
                        )
                    }
                    if (record.savedToGallery) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.accentEmerald.copy(alpha = 0.16f))
                                .border(0.8.dp, colors.accentEmerald.copy(alpha = 0.45f), RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.accentEmerald,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "已存相册",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accentEmerald,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.10f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = if (media.type == MediaType.VIDEO) "视频" else "${media.imageUrls.size}P 图文",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(platformAccent.copy(alpha = 0.18f))
                        .clickable(onClick = onDownload),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "存相册",
                        tint = platformAccent,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.accentCyan.copy(alpha = 0.14f))
                        .clickable(onClick = onCopyCaption),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "复制文案",
                        tint = colors.accentCyan,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "删除",
                        tint = colors.textMuted,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}
