package com.example.orchestrator.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.orchestrator.data.GroupItem
import com.example.orchestrator.data.TransportKind
import com.example.orchestrator.ui.OrchestratorUiState
import com.example.orchestrator.ui.ScreenRoute
import com.example.orchestrator.ui.components.BubbleCard
import com.example.orchestrator.ui.theme.AccentCyan
import com.example.orchestrator.ui.theme.AccentIndigo
import com.example.orchestrator.ui.theme.BgObsidian
import com.example.orchestrator.ui.theme.BorderIndigo
import com.example.orchestrator.ui.theme.BorderSubtle
import com.example.orchestrator.ui.theme.StatusAmber
import com.example.orchestrator.ui.theme.StatusGreen
import com.example.orchestrator.ui.theme.SurfaceCard
import com.example.orchestrator.ui.theme.SurfaceElevated
import com.example.orchestrator.ui.theme.SurfaceUserBubble
import com.example.orchestrator.ui.theme.TextMuted
import com.example.orchestrator.ui.theme.TextPrimary
import com.example.orchestrator.ui.theme.TextSecondary

@Composable
fun ChatScreen(
    state: OrchestratorUiState,
    onSelectGroup: (String) -> Unit,
    onToggleAgent: () -> Unit,
    onComposerChange: (String) -> Unit,
    onSend: () -> Unit,
    onRefresh: () -> Unit,
    onCopyResponse: (String) -> Unit,
    onRerun: (itemId: String, agentId: String) -> Unit,
    onDelete: (itemId: String) -> Unit,
    onCreateGroup: (name: String, emoji: String, desc: String, defaultAgent: String) -> Unit,
    onNavigate: (ScreenRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showCreateGroup by remember { mutableStateOf(false) }

    val activeGroup: GroupItem? = remember(state.groups, state.activeGroupId) {
        state.groups.firstOrNull { it.id == state.activeGroupId }
    }

    LaunchedEffect(state.activeGroupId, state.items.size) {
        if (state.items.isNotEmpty()) {
            listState.animateScrollToItem(state.items.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgObsidian)
            .statusBarsPadding(),
    ) {
        // 1. Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeGroup?.let { "${it.emoji} ${it.name}" } ?: "Orchestrator",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TransportBadgePill(
                        kind = state.transportStatus.activeKind,
                        onClick = { onNavigate(ScreenRoute.SETTINGS) },
                    )
                    if (state.pendingOutboxCount > 0) {
                        Text(
                            text = "${state.pendingOutboxCount} queued offline",
                            color = StatusAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefresh) {
                    if (state.isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentCyan)
                    } else {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = TextSecondary)
                    }
                }
                IconButton(onClick = { onNavigate(ScreenRoute.TTS_LAB) }) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = "TTS Lab", tint = TextSecondary)
                }
                IconButton(onClick = { onNavigate(ScreenRoute.SETTINGS) }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = TextSecondary)
                }
            }
        }

        // 2. Group Selector Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            state.groups.forEach { grp ->
                val selected = grp.id == state.activeGroupId
                val badge = if (grp.activeCount > 0) " (${grp.activeCount})" else ""
                FilterChip(
                    selected = selected,
                    onClick = { onSelectGroup(grp.id) },
                    label = {
                        Text(
                            text = "${grp.emoji} ${grp.name}$badge",
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SurfaceUserBubble,
                        selectedLabelColor = TextPrimary,
                        containerColor = SurfaceCard,
                        labelColor = TextMuted,
                    ),
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
                    .clickable { showCreateGroup = true }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "New Group", tint = AccentCyan, modifier = Modifier.size(14.dp))
                    Text(text = "New", color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (!activeGroup?.description.isNullOrBlank()) {
            Text(
                text = activeGroup!!.description,
                color = TextMuted,
                fontSize = 11.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }

        HorizontalDivider(color = BorderSubtle, thickness = 1.dp)

        // 3. Conversation Bubbles List
        if (state.items.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = activeGroup?.emoji ?: "⚡",
                        fontSize = 36.sp,
                    )
                    Text(
                        text = "No links in ${activeGroup?.name ?: "this group"} yet",
                        color = TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Share any TikTok, Instagram Reel, YouTube video, or article directly from another app to Orchestrator — or paste a link below.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            ) {
                items(items = state.items, key = { it.id }) { item ->
                    BubbleCard(
                        item = item,
                        onCopyResponse = onCopyResponse,
                        onRerun = { agent -> onRerun(item.id, agent) },
                        onDelete = { onDelete(item.id) },
                    )
                }
            }
        }

        // 4. Bottom Composer Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceCard)
                .border(1.dp, BorderSubtle, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val isHermes = state.selectedAgent == "hermes"
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SurfaceElevated)
                        .border(1.dp, if (isHermes) StatusAmber.copy(alpha = 0.5f) else BorderIndigo.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                        .clickable(onClick = onToggleAgent)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (isHermes) Icons.Filled.SmartToy else Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = if (isHermes) StatusAmber else AccentIndigo,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = if (isHermes) "Hermes (tap to switch)" else "Antigravity (tap to switch)",
                        color = TextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                if (state.transportStatus.activeKind == TransportKind.PYTHONANYWHERE) {
                    Text(
                        text = "Cloud Relay active",
                        color = AccentCyan,
                        fontSize = 11.sp,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextField(
                    value = state.composerText,
                    onValueChange = onComposerChange,
                    placeholder = {
                        Text(
                            text = "Paste video URL or ask ${if (state.selectedAgent == "hermes") "Hermes" else "Antigravity"}...",
                            color = TextMuted,
                            fontSize = 13.5.sp,
                        )
                    },
                    maxLines = 4,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp)),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = SurfaceElevated,
                        unfocusedContainerColor = SurfaceElevated,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )

                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty().trim()
                        if (clipText.isNotBlank()) {
                            onComposerChange(
                                if (state.composerText.isBlank()) clipText else "${state.composerText}\n$clipText",
                            )
                        }
                    },
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated),
                ) {
                    Icon(Icons.Filled.ContentPaste, contentDescription = "Paste", tint = TextSecondary, modifier = Modifier.size(19.dp))
                }

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (state.composerText.isNotBlank() && !state.isSending) AccentIndigo else SurfaceElevated)
                        .clickable(enabled = state.composerText.isNotBlank() && !state.isSending, onClick = onSend),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TextPrimary)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (state.composerText.isNotBlank()) BgObsidian else TextMuted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCreateGroup) {
        CreateGroupDialog(
            onDismiss = { showCreateGroup = false },
            onCreate = { n, e, d, a ->
                showCreateGroup = false
                onCreateGroup(n, e, d, a)
            },
        )
    }
}

@Composable
private fun TransportBadgePill(
    kind: TransportKind,
    onClick: () -> Unit,
) {
    val (color, icon, label) = when (kind) {
        TransportKind.LAN, TransportKind.TAILSCALE, TransportKind.FUNNEL ->
            Triple(StatusGreen, Icons.Filled.Lan, kind.shortLabel)

        TransportKind.PYTHONANYWHERE ->
            Triple(AccentCyan, Icons.Filled.Cloud, "PythonAnywhere Relay")

        TransportKind.OFFLINE ->
            Triple(StatusAmber, Icons.Filled.CloudOff, "Offline Cache")
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(text = label, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CreateGroupDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, emoji: String, desc: String, defaultAgent: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("💬") }
    var desc by remember { mutableStateOf("") }
    var defaultAgent by remember { mutableStateOf("antigravity") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceCard,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = { Text("Create Group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { if (it.length <= 4) emoji = it },
                        label = { Text("Icon") },
                        modifier = Modifier.width(74.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentIndigo,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Group name") },
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentIndigo,
                            unfocusedBorderColor = BorderSubtle,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                        ),
                    )
                }
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Instructions / prompt role") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentIndigo,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = defaultAgent == "antigravity",
                        onClick = { defaultAgent = "antigravity" },
                        label = { Text("⚡ Antigravity") },
                    )
                    FilterChip(
                        selected = defaultAgent == "hermes",
                        onClick = { defaultAgent = "hermes" },
                        label = { Text("🤖 Hermes") },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onCreate(name, emoji, desc, defaultAgent) },
            ) {
                Text("Create", color = AccentCyan, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        },
    )
}
