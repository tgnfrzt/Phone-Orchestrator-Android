package com.example.orchestrator.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.orchestrator.data.GroupItem
import com.example.orchestrator.data.SharedPayload
import com.example.orchestrator.ui.theme.AccentCyan
import com.example.orchestrator.ui.theme.AccentIndigo
import com.example.orchestrator.ui.theme.BgObsidian
import com.example.orchestrator.ui.theme.BorderIndigo
import com.example.orchestrator.ui.theme.BorderSubtle
import com.example.orchestrator.ui.theme.StatusAmber
import com.example.orchestrator.ui.theme.SurfaceCard
import com.example.orchestrator.ui.theme.SurfaceElevated
import com.example.orchestrator.ui.theme.SurfaceUserBubble
import com.example.orchestrator.ui.theme.TextMuted
import com.example.orchestrator.ui.theme.TextPrimary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareCaptureSheet(
    payload: SharedPayload,
    groups: List<GroupItem>,
    onDismiss: () -> Unit,
    onSend: (groupId: String, agentId: String, note: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedGroupId by remember(payload) {
        val valid = groups.firstOrNull { it.id == payload.suggestedGroupId }?.id
        mutableStateOf(valid ?: groups.firstOrNull()?.id ?: "quick_decode")
    }
    val activeGroup = groups.firstOrNull { it.id == selectedGroupId }
    var selectedAgent by remember(payload, selectedGroupId) {
        mutableStateOf(activeGroup?.defaultAgent ?: "antigravity")
    }
    var note by remember(payload) { mutableStateOf(payload.initialNote) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceCard,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Send Shared Link to Orchestrator",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceElevated)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Link,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = payload.extractedUrl.ifBlank { payload.rawText },
                    color = AccentCyan,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Choose Group", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    groups.forEach { grp ->
                        val selected = grp.id == selectedGroupId
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedGroupId = grp.id
                                selectedAgent = grp.defaultAgent
                            },
                            label = {
                                Text(
                                    text = "${grp.emoji} ${grp.name}",
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SurfaceUserBubble,
                                selectedLabelColor = TextPrimary,
                                containerColor = SurfaceElevated,
                                labelColor = TextMuted,
                            ),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = "Agent", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AgentChoicePill(
                        label = "Antigravity",
                        icon = Icons.Filled.Bolt,
                        tint = AccentIndigo,
                        selected = selectedAgent == "antigravity",
                        onClick = { selectedAgent = "antigravity" },
                        modifier = Modifier.weight(1f),
                    )
                    AgentChoicePill(
                        label = "Hermes",
                        icon = Icons.Filled.SmartToy,
                        tint = StatusAmber,
                        selected = selectedAgent == "hermes",
                        onClick = { selectedAgent = "hermes" },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Optional instruction / note") },
                placeholder = { Text("e.g., Reverse-engineer the Veo prompts or check against Argon Quant...") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentIndigo,
                    unfocusedBorderColor = BorderSubtle,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
            )

            Button(
                onClick = { onSend(selectedGroupId, selectedAgent, note) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentIndigo,
                    contentColor = BgObsidian,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.size(8.dp))
                Text(text = "Send to ${activeGroup?.name ?: "Group"}", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AgentChoicePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) SurfaceUserBubble else SurfaceElevated)
            .border(1.dp, if (selected) BorderIndigo else BorderSubtle, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.size(6.dp))
        Text(text = label, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
