package com.example.orchestrator.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.orchestrator.data.ConnectionMode
import com.example.orchestrator.ui.OrchestratorUiState
import com.example.orchestrator.ui.theme.AccentCyan
import com.example.orchestrator.ui.theme.AccentIndigo
import com.example.orchestrator.ui.theme.BgObsidian
import com.example.orchestrator.ui.theme.BorderIndigo
import com.example.orchestrator.ui.theme.BorderSubtle
import com.example.orchestrator.ui.theme.StatusGreen
import com.example.orchestrator.ui.theme.StatusRose
import com.example.orchestrator.ui.theme.SurfaceCard
import com.example.orchestrator.ui.theme.SurfaceElevated
import com.example.orchestrator.ui.theme.SurfaceUserBubble
import com.example.orchestrator.ui.theme.TextMuted
import com.example.orchestrator.ui.theme.TextPrimary
import com.example.orchestrator.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    state: OrchestratorUiState,
    onBack: () -> Unit,
    onTestAll: () -> Unit,
    onSave: (
        lanUrl: String,
        tailscaleUrl: String,
        funnelUrl: String,
        relayUrl: String,
        apiToken: String,
        mode: ConnectionMode,
    ) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cfg = state.settings
    var lanUrl by remember(cfg) { mutableStateOf(cfg?.lanUrl.orEmpty()) }
    var tailscaleUrl by remember(cfg) { mutableStateOf(cfg?.tailscaleUrl.orEmpty()) }
    var funnelUrl by remember(cfg) { mutableStateOf(cfg?.funnelUrl.orEmpty()) }
    var relayUrl by remember(cfg) { mutableStateOf(cfg?.relayUrl.orEmpty()) }
    var apiToken by remember(cfg) { mutableStateOf(cfg?.apiToken.orEmpty()) }
    var mode by remember(cfg) { mutableStateOf(cfg?.connectionMode ?: ConnectionMode.AUTO) }
    var showToken by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BgObsidian)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text(
                text = "Transports & Relay Settings",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Live Diagnostics Panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Endpoint Health",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    OutlinedButton(
                        onClick = onTestAll,
                        enabled = !state.isProbing,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        if (state.isProbing) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = AccentCyan)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.size(6.dp))
                        Text(text = if (state.isProbing) "Testing..." else "Test All", color = AccentCyan, fontSize = 12.5.sp)
                    }
                }

                if (state.diagnostics.isEmpty()) {
                    Text(
                        text = "Tap Test All to check LAN PC, Tailscale IP, Funnel, and PythonAnywhere 24/7 Relay.",
                        color = TextMuted,
                        fontSize = 12.5.sp,
                    )
                } else {
                    state.diagnostics.forEach { d ->
                        val statusColor = if (d.ok) StatusGreen else StatusRose
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated)
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (d.ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${d.kind.label} (${d.latencyMs}ms)",
                                    color = TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${d.url} — ${d.detail}",
                                    color = if (d.ok) TextSecondary else TextMuted,
                                    fontSize = 11.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Routing Mode
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Routing Strategy",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                ConnectionMode.entries.forEach { option ->
                    val selected = option == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) SurfaceUserBubble.copy(alpha = 0.65f) else SurfaceElevated)
                            .border(1.dp, if (selected) BorderIndigo else BorderSubtle, RoundedCornerShape(10.dp))
                            .clickable { mode = option }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { mode = option },
                            colors = RadioButtonDefaults.colors(selectedColor = AccentIndigo, unselectedColor = TextMuted),
                        )
                        Column {
                            Text(text = option.label, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(text = option.subtitle, color = TextMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
                        }
                    }
                }
            }

            // 3. URLs & Auth Token
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Endpoints & Auth",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )

                SettingsTextField("1. LAN Direct URL", lanUrl) { lanUrl = it }
                SettingsTextField("2. Tailscale Direct URL", tailscaleUrl) { tailscaleUrl = it }
                SettingsTextField("3. Tailscale Funnel URL", funnelUrl) { funnelUrl = it }
                SettingsTextField("4. PythonAnywhere 24/7 Relay", relayUrl) { relayUrl = it }

                OutlinedTextField(
                    value = apiToken,
                    onValueChange = { apiToken = it },
                    label = { Text("Bearer API Token") },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                imageVector = if (showToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle token",
                                tint = TextMuted,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentIndigo,
                        unfocusedBorderColor = BorderSubtle,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                )

                Button(
                    onClick = { onSave(lanUrl, tailscaleUrl, funnelUrl, relayUrl, apiToken, mode) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentIndigo, contentColor = BgObsidian),
                ) {
                    Text(text = "Save & Reconnect", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsTextField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AccentIndigo,
            unfocusedBorderColor = BorderSubtle,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
        ),
    )
}
