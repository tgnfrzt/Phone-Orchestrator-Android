package com.example.orchestrator.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.orchestrator.data.AppSettings
import com.example.orchestrator.data.ConnectionMode
import com.example.orchestrator.data.EndpointDiagnostic
import com.example.orchestrator.data.GroupItem
import com.example.orchestrator.data.OrchestratorItem
import com.example.orchestrator.data.OrchestratorRepository
import com.example.orchestrator.data.RepoResult
import com.example.orchestrator.data.ShareParser
import com.example.orchestrator.data.SharedPayload
import com.example.orchestrator.data.TransportKind
import com.example.orchestrator.data.TransportStatus
import com.example.orchestrator.data.TtsSample
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

enum class ScreenRoute {
    CHAT,
    SETTINGS,
    TTS_LAB,
}

data class OrchestratorUiState(
    val route: ScreenRoute = ScreenRoute.CHAT,
    val groups: List<GroupItem> = emptyList(),
    val activeGroupId: String = "video_lab",
    val items: List<OrchestratorItem> = emptyList(),
    val selectedAgent: String = "antigravity",
    val composerText: String = "",
    val transportStatus: TransportStatus = TransportStatus(),
    val pendingOutboxCount: Int = 0,
    val isRefreshing: Boolean = false,
    val isSending: Boolean = false,
    val sharePayload: SharedPayload? = null,
    val settings: AppSettings? = null,
    val diagnostics: List<EndpointDiagnostic> = emptyList(),
    val isProbing: Boolean = false,
    val ttsSamples: List<TtsSample> = emptyList(),
    val ttsLoading: Boolean = false,
    val ttsError: String? = null,
    val playingAudioFilename: String? = null,
    val downloadingAudioFilename: String? = null,
    val snackbarMessage: String? = null,
)

class OrchestratorViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = OrchestratorRepository(application.applicationContext)

    private val _ui = MutableStateFlow(
        OrchestratorUiState(
            groups = repo.getCachedGroups(),
            activeGroupId = repo.getCachedGroups().firstOrNull()?.id ?: "video_lab",
            items = repo.getCachedItems(repo.getCachedGroups().firstOrNull()?.id ?: "video_lab"),
            selectedAgent = repo.getCachedGroups().firstOrNull()?.defaultAgent ?: "antigravity",
            pendingOutboxCount = repo.pendingOutboxCount(),
            settings = repo.loadSettings(),
        ),
    )
    val ui: StateFlow<OrchestratorUiState> = _ui.asStateFlow()

    private var pollJob: Job? = null
    private var inForeground = false

    init {
        refreshAll(silent = true)
    }

    fun setForeground(active: Boolean) {
        inForeground = active
        if (active) {
            startPolling()
            refreshAll(silent = true)
        } else {
            pollJob?.cancel()
            pollJob = null
        }
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = viewModelScope.launch {
            while (isActive && inForeground) {
                val hasActive = _ui.value.items.any { it.status == "queued" || it.status == "running" }
                delay(if (hasActive) 2500L else 5500L)
                if (_ui.value.route == ScreenRoute.CHAT) {
                    refreshItemsOnly(silent = true)
                }
            }
        }
    }

    fun navigate(route: ScreenRoute) {
        _ui.update { it.copy(route = route) }
        if (route == ScreenRoute.SETTINGS) {
            _ui.update { it.copy(settings = repo.loadSettings()) }
            runDiagnostics()
        } else if (route == ScreenRoute.TTS_LAB) {
            loadTtsSamples()
        } else {
            refreshAll(silent = true)
        }
    }

    fun selectGroup(groupId: String) {
        val grp = _ui.value.groups.firstOrNull { it.id == groupId }
        _ui.update {
            it.copy(
                activeGroupId = groupId,
                selectedAgent = grp?.defaultAgent ?: it.selectedAgent,
                items = repo.getCachedItems(groupId),
            )
        }
        refreshItemsOnly(silent = false)
    }

    fun toggleAgent() {
        val next = if (_ui.value.selectedAgent == "hermes") "antigravity" else "hermes"
        _ui.update { it.copy(selectedAgent = next) }
    }

    fun updateComposerText(text: String) {
        _ui.update { it.copy(composerText = text) }
    }

    fun clearSnackbar() {
        _ui.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _ui.update { it.copy(snackbarMessage = msg) }
    }

    fun refreshAll(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _ui.update { it.copy(isRefreshing = true) }
            when (val gRes = repo.fetchGroups()) {
                is RepoResult.Success -> {
                    val activeId = if (gRes.data.any { it.id == _ui.value.activeGroupId }) {
                        _ui.value.activeGroupId
                    } else {
                        gRes.data.firstOrNull()?.id ?: "video_lab"
                    }
                    _ui.update {
                        it.copy(
                            groups = gRes.data,
                            activeGroupId = activeId,
                            transportStatus = gRes.status,
                            pendingOutboxCount = repo.pendingOutboxCount(),
                        )
                    }
                }

                is RepoResult.CachedFallback -> {
                    _ui.update {
                        it.copy(
                            groups = gRes.data,
                            transportStatus = gRes.status,
                            pendingOutboxCount = repo.pendingOutboxCount(),
                        )
                    }
                    if (!silent) {
                        _ui.update { it.copy(snackbarMessage = gRes.status.lastError ?: "Using offline cache") }
                    }
                }
            }
            refreshItemsInternal()
            if (!silent) _ui.update { it.copy(isRefreshing = false) }
        }
    }

    private fun refreshItemsOnly(silent: Boolean) {
        viewModelScope.launch {
            if (!silent) _ui.update { it.copy(isRefreshing = true) }
            refreshItemsInternal()
            if (!silent) _ui.update { it.copy(isRefreshing = false) }
        }
    }

    private suspend fun refreshItemsInternal() {
        val groupId = _ui.value.activeGroupId
        when (val iRes = repo.fetchItems(groupId)) {
            is RepoResult.Success -> {
                if (_ui.value.activeGroupId == groupId) {
                    _ui.update {
                        it.copy(
                            items = iRes.data,
                            transportStatus = iRes.status,
                            pendingOutboxCount = repo.pendingOutboxCount(),
                        )
                    }
                }
            }

            is RepoResult.CachedFallback -> {
                if (_ui.value.activeGroupId == groupId) {
                    _ui.update {
                        it.copy(
                            items = iRes.data,
                            transportStatus = iRes.status,
                            pendingOutboxCount = repo.pendingOutboxCount(),
                        )
                    }
                }
            }
        }
    }

    fun sendComposer() {
        val raw = _ui.value.composerText.trim()
        if (raw.isBlank() || _ui.value.isSending) return
        val groupId = _ui.value.activeGroupId
        val agentId = _ui.value.selectedAgent

        viewModelScope.launch {
            _ui.update { it.copy(isSending = true) }
            try {
                val (item, status) = repo.submitItem(
                    groupId = groupId,
                    rawText = raw,
                    note = "",
                    agentId = agentId,
                    source = "android",
                )
                val viaNote = when (status.activeKind) {
                    TransportKind.PYTHONANYWHERE -> "Sent via PythonAnywhere 24/7 Relay"
                    TransportKind.OFFLINE -> "Saved to offline outbox (auto-sends when online)"
                    else -> "Sent to ${status.activeKind.shortLabel}"
                }
                _ui.update { state ->
                    val merged = if (state.activeGroupId == groupId) {
                        state.items.filter { it.id != item.id } + item
                    } else {
                        state.items
                    }
                    state.copy(
                        composerText = "",
                        items = merged,
                        transportStatus = status,
                        pendingOutboxCount = repo.pendingOutboxCount(),
                        isSending = false,
                        snackbarMessage = viaNote,
                    )
                }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        isSending = false,
                        snackbarMessage = e.message ?: "Failed to send",
                    )
                }
            }
        }
    }

    fun handleSharedText(sharedText: String, subject: String?) {
        val clean = sharedText.trim()
        if (clean.isBlank()) return
        val payload = ShareParser.buildSharedPayload(clean, subject)
        _ui.update { it.copy(route = ScreenRoute.CHAT, sharePayload = payload) }
    }

    fun dismissShareSheet() {
        _ui.update { it.copy(sharePayload = null) }
    }

    fun submitSharedPayload(groupId: String, agentId: String, note: String) {
        val payload = _ui.value.sharePayload ?: return
        val rawInput = payload.extractedUrl.ifBlank { payload.rawText }
        viewModelScope.launch {
            _ui.update { it.copy(isSending = true, sharePayload = null, activeGroupId = groupId, selectedAgent = agentId) }
            try {
                val (item, status) = repo.submitItem(
                    groupId = groupId,
                    rawText = rawInput,
                    note = note,
                    agentId = agentId,
                    source = "android_share",
                )
                val viaLabel = when (status.activeKind) {
                    TransportKind.PYTHONANYWHERE -> "Shared via PythonAnywhere Relay"
                    TransportKind.OFFLINE -> "Saved offline — auto-sends once online"
                    else -> "Shared directly to ${status.activeKind.shortLabel}"
                }
                _ui.update { state ->
                    state.copy(
                        items = repo.getCachedItems(groupId).let { cached ->
                            if (cached.any { it.id == item.id }) cached else cached + item
                        },
                        transportStatus = status,
                        pendingOutboxCount = repo.pendingOutboxCount(),
                        isSending = false,
                        snackbarMessage = viaLabel,
                    )
                }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        isSending = false,
                        snackbarMessage = e.message ?: "Share failed",
                    )
                }
            }
        }
    }

    fun rerunItem(itemId: String, agentId: String) {
        viewModelScope.launch {
            try {
                val (updated, status) = repo.rerunItem(itemId, agentId = agentId)
                _ui.update { state ->
                    state.copy(
                        items = state.items.map { if (it.id == updated.id) updated else it },
                        transportStatus = status,
                        snackbarMessage = "Re-queued with $agentId",
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(snackbarMessage = e.message ?: "Re-run failed") }
            }
        }
    }

    fun deleteItem(itemId: String) {
        val groupId = _ui.value.activeGroupId
        viewModelScope.launch {
            try {
                repo.deleteItem(groupId, itemId)
                _ui.update { state ->
                    state.copy(
                        items = state.items.filter { it.id != itemId },
                        pendingOutboxCount = repo.pendingOutboxCount(),
                        snackbarMessage = "Removed",
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(snackbarMessage = e.message ?: "Delete failed") }
            }
        }
    }

    fun createGroup(name: String, emoji: String, description: String, defaultAgent: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try {
                val (grp, status) = repo.createGroup(name, emoji, description, defaultAgent)
                _ui.update { state ->
                    state.copy(
                        groups = (state.groups.filter { it.id != grp.id } + grp).sortedBy { it.sortOrder },
                        activeGroupId = grp.id,
                        selectedAgent = grp.defaultAgent,
                        items = emptyList(),
                        transportStatus = status,
                        snackbarMessage = "Created group ${grp.emoji} ${grp.name}",
                    )
                }
            } catch (e: Exception) {
                _ui.update { it.copy(snackbarMessage = e.message ?: "Failed to create group") }
            }
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val cm = getApplication<Application>().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        _ui.update { it.copy(snackbarMessage = "Copied to clipboard") }
    }

    fun saveSettings(
        lanUrl: String,
        tailscaleUrl: String,
        funnelUrl: String,
        relayUrl: String,
        apiToken: String,
        mode: ConnectionMode,
    ) {
        val updated = AppSettings(
            lanUrl = lanUrl.trim().trimEnd('/'),
            tailscaleUrl = tailscaleUrl.trim().trimEnd('/'),
            funnelUrl = funnelUrl.trim().trimEnd('/'),
            relayUrl = relayUrl.trim().trimEnd('/'),
            apiToken = apiToken.trim(),
            connectionMode = mode,
        )
        repo.saveSettings(updated)
        _ui.update { it.copy(settings = updated, snackbarMessage = "Settings saved — testing links...") }
        runDiagnostics()
        refreshAll(silent = true)
    }

    fun runDiagnostics() {
        viewModelScope.launch {
            _ui.update { it.copy(isProbing = true) }
            val results = repo.runDiagnostics()
            _ui.update { it.copy(diagnostics = results, isProbing = false) }
        }
    }

    fun loadTtsSamples() {
        viewModelScope.launch {
            _ui.update { it.copy(ttsLoading = true, ttsError = null) }
            try {
                val (samples, _) = repo.fetchTtsSamples()
                _ui.update { it.copy(ttsSamples = samples, ttsLoading = false) }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        ttsLoading = false,
                        ttsError = e.message ?: "TTS samples require direct PC connection",
                    )
                }
            }
        }
    }

    suspend fun downloadTtsAudio(filename: String): Result<File> = try {
        _ui.update { it.copy(downloadingAudioFilename = filename) }
        val dest = File(getApplication<Application>().cacheDir, "tts/$filename")
        repo.downloadTtsSample(filename, dest)
        _ui.update { it.copy(downloadingAudioFilename = null) }
        Result.success(dest)
    } catch (e: Exception) {
        _ui.update { it.copy(downloadingAudioFilename = null, snackbarMessage = e.message ?: "Audio download failed") }
        Result.failure(e)
    }

    fun setPlayingAudio(filename: String?) {
        _ui.update { it.copy(playingAudioFilename = filename) }
    }
}
