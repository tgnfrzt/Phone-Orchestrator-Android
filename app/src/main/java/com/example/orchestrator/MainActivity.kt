package com.example.orchestrator

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.example.orchestrator.ui.OrchestratorViewModel
import com.example.orchestrator.ui.ScreenRoute
import com.example.orchestrator.ui.components.ShareCaptureSheet
import com.example.orchestrator.ui.screens.ChatScreen
import com.example.orchestrator.ui.screens.SettingsScreen
import com.example.orchestrator.ui.screens.TtsLabScreen
import com.example.orchestrator.ui.theme.BgObsidian
import com.example.orchestrator.ui.theme.OrchestratorTheme

class MainActivity : ComponentActivity() {
    private val viewModel: OrchestratorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeShareIntent(intent)

        setContent {
            OrchestratorTheme {
                val state by viewModel.ui.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(state.snackbarMessage) {
                    val msg = state.snackbarMessage
                    if (!msg.isNullOrBlank()) {
                        snackbarHostState.showSnackbar(msg)
                        viewModel.clearSnackbar()
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = BgObsidian,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.navigationBarsPadding().imePadding(),
                        )
                    },
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        when (state.route) {
                            ScreenRoute.CHAT -> ChatScreen(
                                state = state,
                                onSelectGroup = viewModel::selectGroup,
                                onToggleAgent = viewModel::toggleAgent,
                                onComposerChange = viewModel::updateComposerText,
                                onSend = viewModel::sendComposer,
                                onRefresh = { viewModel.refreshAll(silent = false) },
                                onCopyResponse = { txt -> viewModel.copyToClipboard("response", txt) },
                                onRerun = viewModel::rerunItem,
                                onDelete = viewModel::deleteItem,
                                onCreateGroup = viewModel::createGroup,
                                onNavigate = viewModel::navigate,
                            )

                            ScreenRoute.SETTINGS -> SettingsScreen(
                                state = state,
                                onBack = { viewModel.navigate(ScreenRoute.CHAT) },
                                onTestAll = viewModel::runDiagnostics,
                                onSave = viewModel::saveSettings,
                            )

                            ScreenRoute.TTS_LAB -> TtsLabScreen(
                                state = state,
                                onBack = { viewModel.navigate(ScreenRoute.CHAT) },
                                onRefresh = viewModel::loadTtsSamples,
                                onDownloadAudio = viewModel::downloadTtsAudio,
                                onPlayingChanged = viewModel::setPlayingAudio,
                            )
                        }

                        val shared = state.sharePayload
                        if (shared != null) {
                            ShareCaptureSheet(
                                payload = shared,
                                groups = state.groups,
                                onDismiss = viewModel::dismissShareSheet,
                                onSend = viewModel::submitSharedPayload,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeShareIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        viewModel.setForeground(true)
    }

    override fun onStop() {
        super.onStop()
        viewModel.setForeground(false)
    }

    private fun consumeShareIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
            if (sharedText.isNotBlank()) {
                viewModel.handleSharedText(sharedText, subject)
                intent.action = null
            }
        }
    }
}
