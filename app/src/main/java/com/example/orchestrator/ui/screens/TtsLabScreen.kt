package com.example.orchestrator.ui.screens

import android.media.MediaPlayer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.orchestrator.ui.OrchestratorUiState
import com.example.orchestrator.ui.theme.AccentCyan
import com.example.orchestrator.ui.theme.AccentIndigo
import com.example.orchestrator.ui.theme.BgObsidian
import com.example.orchestrator.ui.theme.BorderSubtle
import com.example.orchestrator.ui.theme.StatusRose
import com.example.orchestrator.ui.theme.SurfaceCard
import com.example.orchestrator.ui.theme.SurfaceElevated
import com.example.orchestrator.ui.theme.TextMuted
import com.example.orchestrator.ui.theme.TextPrimary
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun TtsLabScreen(
    state: OrchestratorUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDownloadAudio: suspend (String) -> Result<File>,
    onPlayingChanged: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val playerHolder = remember { arrayOfNulls<MediaPlayer>(1) }

    fun stopPlayback() {
        runCatching {
            playerHolder[0]?.stop()
            playerHolder[0]?.release()
        }
        playerHolder[0] = null
        onPlayingChanged(null)
    }

    DisposableEffect(Unit) {
        onDispose {
            stopPlayback()
        }
    }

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
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(
                    text = "Qwen3-TTS Lab Samples",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = AccentCyan)
            }
        }

        if (state.ttsLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AccentIndigo)
            }
        } else if (state.ttsError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${state.ttsError}\n\nNote: Large .wav benchmark audio files require Direct PC (Home LAN or Tailscale IP).",
                    color = TextMuted,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.ttsSamples, key = { it.filename }) { sample ->
                    val isPlaying = state.playingAudioFilename == sample.filename
                    val isDownloading = state.downloadingAudioFilename == sample.filename
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceCard)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconButton(
                            onClick = {
                                if (isPlaying) {
                                    stopPlayback()
                                } else {
                                    stopPlayback()
                                    scope.launch {
                                        val res = onDownloadAudio(sample.filename)
                                        res.getOrNull()?.let { file ->
                                            runCatching {
                                                val mp = MediaPlayer().apply {
                                                    setDataSource(file.absolutePath)
                                                    prepare()
                                                    setOnCompletionListener {
                                                        playerHolder[0]?.release()
                                                        playerHolder[0] = null
                                                        onPlayingChanged(null)
                                                    }
                                                    start()
                                                }
                                                playerHolder[0] = mp
                                                onPlayingChanged(sample.filename)
                                            }.onFailure {
                                                stopPlayback()
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (isPlaying) StatusRose.copy(alpha = 0.2f) else SurfaceElevated),
                        ) {
                            when {
                                isDownloading -> CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentCyan,
                                )

                                isPlaying -> Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = StatusRose)
                                else -> Icon(Icons.Filled.PlayArrow, contentDescription = "Play", tint = AccentCyan)
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sample.model.ifBlank { sample.filename },
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            val dur = sample.durationSec?.let { " • %.1fs".format(it) }.orEmpty()
                            Text(
                                text = "${sample.device} • ${sample.sizeKb} KB$dur",
                                color = TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
