package com.example.orchestrator.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.orchestrator.data.OrchestratorItem
import com.example.orchestrator.data.ShareParser
import com.example.orchestrator.ui.theme.AccentCyan
import com.example.orchestrator.ui.theme.AccentIndigo
import com.example.orchestrator.ui.theme.AccentIndigoBright
import com.example.orchestrator.ui.theme.BorderIndigo
import com.example.orchestrator.ui.theme.BorderSubtle
import com.example.orchestrator.ui.theme.StatusAmber
import com.example.orchestrator.ui.theme.StatusGreen
import com.example.orchestrator.ui.theme.StatusRose
import com.example.orchestrator.ui.theme.SurfaceCard
import com.example.orchestrator.ui.theme.SurfaceElevated
import com.example.orchestrator.ui.theme.SurfaceUserBubble
import com.example.orchestrator.ui.theme.TextMuted
import com.example.orchestrator.ui.theme.TextPrimary
import com.example.orchestrator.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BubbleCard(
    item: OrchestratorItem,
    onCopyResponse: (String) -> Unit,
    onRerun: (agentId: String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    var showTranscript by remember(item.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. User Bubble (Right aligned)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 315.dp)
                    .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                    .background(SurfaceUserBubble)
                    .border(1.dp, BorderIndigo.copy(alpha = 0.55f), RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val mainText = item.userNote.ifBlank { item.url }
                if (mainText.isNotBlank()) {
                    Text(
                        text = mainText,
                        color = TextPrimary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                }

                if (item.url.isNotBlank()) {
                    val domain = remember(item.url) {
                        ShareParser.extractDomain(item.url).ifBlank { "Open Link" }
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.28f))
                            .clickable {
                                runCatching { uriHandler.openUri(item.url) }
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = AccentCyan,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = item.title.ifBlank { domain },
                            color = AccentCyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = sourceBadgeText(item.source),
                        color = AccentIndigoBright.copy(alpha = 0.85f),
                        fontSize = 10.5.sp,
                    )
                    Text(
                        text = formatShortTime(item.createdAt),
                        color = TextMuted,
                        fontSize = 10.5.sp,
                    )
                }
            }
        }

        // 2. Agent Response Bubble (Left aligned)
        val statusColor = when (item.status) {
            "done" -> StatusGreen
            "error" -> StatusRose
            "running" -> AccentCyan
            else -> StatusAmber
        }

        Column(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .clip(RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                .background(SurfaceCard)
                .border(1.dp, BorderSubtle, RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp))
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // Header row: Agent badge + Status pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val isHermes = item.agentId == "hermes"
                    Icon(
                        imageVector = if (isHermes) Icons.Filled.SmartToy else Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = if (isHermes) StatusAmber else AccentIndigo,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (isHermes) "Hermes" else "Antigravity",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.platform.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(SurfaceElevated)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = item.platform,
                                color = TextMuted,
                                fontSize = 10.5.sp,
                            )
                        }
                    }
                }

                StatusPill(status = item.status, color = statusColor)
            }

            if (item.status == "queued" || item.status == "running") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = item.stageLabel.ifBlank {
                            if (item.status == "queued") "Queued for PC..." else "Processing..."
                        },
                        color = if (item.status == "running") AccentCyan else StatusAmber,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = statusColor,
                        trackColor = SurfaceElevated,
                    )
                }
            }

            if (item.status == "error" && item.errorText.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StatusRose.copy(alpha = 0.12f))
                        .border(1.dp, StatusRose.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = item.errorText,
                        color = Color(0xFFFDA4AF),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            if (item.responseMd.isNotBlank()) {
                MarkdownText(
                    markdown = item.responseMd,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (item.transcript.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceElevated)
                        .clickable { showTranscript = !showTranscript }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Video Transcript",
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Icon(
                        imageVector = if (showTranscript) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp),
                    )
                }
                AnimatedVisibility(visible = showTranscript) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceElevated.copy(alpha = 0.7f))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = item.transcript,
                            color = TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }

            if (!item.isLocalPending) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (item.responseMd.isNotBlank()) {
                        ActionChip(
                            icon = Icons.Filled.ContentCopy,
                            label = "Copy",
                            onClick = { onCopyResponse(item.responseMd) },
                        )
                    }
                    ActionChip(
                        icon = Icons.Filled.Replay,
                        label = "Re-run ⚡",
                        onClick = { onRerun("antigravity") },
                    )
                    ActionChip(
                        icon = Icons.Filled.SmartToy,
                        label = "Run Hermes",
                        onClick = { onRerun("hermes") },
                    )
                    ActionChip(
                        icon = Icons.Filled.DeleteOutline,
                        label = "Delete",
                        tint = StatusRose.copy(alpha = 0.85f),
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPill(status: String, color: Color) {
    val icon = when (status) {
        "done" -> Icons.Filled.CheckCircle
        "error" -> Icons.Filled.ErrorOutline
        else -> Icons.Filled.Schedule
    }
    val label = when (status) {
        "done" -> "Done"
        "error" -> "Error"
        "running" -> "Working"
        else -> "Queued"
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(text = label, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = TextMuted,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(text = label, color = tint, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

private fun sourceBadgeText(source: String): String = when {
    source.contains("share") -> "Share Sheet"
    source.contains("outbox") -> "Offline Outbox"
    source.contains("android") -> "Android App"
    source.contains("pwa") -> "Web PWA"
    else -> source.ifBlank { "App" }
}

private fun formatShortTime(iso: String): String {
    if (iso.length < 16) return ""
    val tIdx = iso.indexOf('T')
    return if (tIdx in 1..iso.length - 6) iso.substring(tIdx + 1, tIdx + 6) else ""
}
