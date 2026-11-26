package com.example.orchestrator.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.UUID

sealed class RepoResult<out T> {
    data class Success<T>(val data: T, val status: TransportStatus) : RepoResult<T>()
    data class CachedFallback<T>(val data: T, val status: TransportStatus, val error: Throwable) : RepoResult<T>()
}

class OrchestratorRepository(
    context: Context,
    private val settingsStore: SettingsStore = SettingsStore(context),
    private val cacheStore: LocalCacheStore = LocalCacheStore(context),
    private val transport: TransportEngine = TransportEngine(),
) {
    fun loadSettings(): AppSettings = settingsStore.load()

    fun saveSettings(settings: AppSettings) {
        settingsStore.save(settings)
        transport.invalidateSticky()
    }

    fun getCachedGroups(): List<GroupItem> = cacheStore.readGroups()

    fun getCachedItems(groupId: String): List<OrchestratorItem> {
        val cached = cacheStore.readItems(groupId)
        val pending = cacheStore.readOutbox()
            .filter { it.groupId == groupId }
            .map { it.toDisplayItem() }
        return cached + pending
    }

    fun pendingOutboxCount(): Int = cacheStore.readOutbox().size

    suspend fun fetchGroups(): RepoResult<List<GroupItem>> {
        val settings = settingsStore.load()
        return try {
            flushOutboxInternal(settings)
            val res = transport.requestJson(settings, "GET", "groups")
            val obj = JSONObject(res.body)
            val groups = GroupItem.listFromJsonArray(obj.optJSONArray("groups") ?: JSONArray())
            if (groups.isNotEmpty()) {
                cacheStore.writeGroups(groups)
            }
            val finalList = groups.ifEmpty { cacheStore.readGroups() }
            RepoResult.Success(
                data = finalList,
                status = TransportStatus(
                    activeKind = res.kind,
                    pcLastSeen = res.pcLastSeen,
                    lastSyncedAtMs = System.currentTimeMillis(),
                ),
            )
        } catch (t: Throwable) {
            RepoResult.CachedFallback(
                data = cacheStore.readGroups(),
                status = TransportStatus(
                    activeKind = TransportKind.OFFLINE,
                    lastError = t.message ?: "Offline",
                ),
                error = t,
            )
        }
    }

    suspend fun createGroup(
        name: String,
        emoji: String,
        description: String,
        defaultAgent: String,
    ): Pair<GroupItem, TransportStatus> {
        val settings = settingsStore.load()
        val body = JSONObject().apply {
            put("name", name.trim())
            put("emoji", emoji.trim().ifBlank { "💬" })
            put("description", description.trim())
            put("default_agent", defaultAgent)
        }
        val res = transport.requestJson(settings, "POST", "groups", body)
        val grp = GroupItem.fromJson(JSONObject(res.body).getJSONObject("group"))
        val updated = (cacheStore.readGroups().filter { it.id != grp.id } + grp).sortedBy { it.sortOrder }
        cacheStore.writeGroups(updated)
        return grp to TransportStatus(res.kind, res.pcLastSeen, System.currentTimeMillis())
    }

    suspend fun fetchItems(groupId: String): RepoResult<List<OrchestratorItem>> {
        val settings = settingsStore.load()
        return try {
            flushOutboxInternal(settings)
            val res = transport.requestJson(settings, "GET", "items?group_id=$groupId&limit=100")
            val obj = JSONObject(res.body)
            val serverItems = OrchestratorItem.listFromJsonArray(obj.optJSONArray("items") ?: JSONArray())
            cacheStore.writeItems(groupId, serverItems)
            val pending = cacheStore.readOutbox()
                .filter { it.groupId == groupId }
                .map { it.toDisplayItem() }
            RepoResult.Success(
                data = serverItems + pending,
                status = TransportStatus(
                    activeKind = res.kind,
                    pcLastSeen = res.pcLastSeen,
                    lastSyncedAtMs = System.currentTimeMillis(),
                ),
            )
        } catch (t: Throwable) {
            RepoResult.CachedFallback(
                data = getCachedItems(groupId),
                status = TransportStatus(
                    activeKind = TransportKind.OFFLINE,
                    lastError = t.message ?: "Offline",
                ),
                error = t,
            )
        }
    }

    suspend fun submitItem(
        groupId: String,
        rawText: String,
        note: String,
        agentId: String?,
        source: String = "android",
    ): Pair<OrchestratorItem, TransportStatus> {
        val settings = settingsStore.load()
        val (extractedUrl, extractedNote) = ShareParser.extractUrlAndNote(rawText, note)
        val body = JSONObject().apply {
            put("group_id", groupId)
            put("url", extractedUrl)
            put("text", rawText.trim())
            put("note", extractedNote)
            if (!agentId.isNullOrBlank()) put("agent_id", agentId)
            put("source", source)
        }

        return try {
            val res = transport.requestJson(settings, "POST", "items", body)
            val item = OrchestratorItem.fromJson(JSONObject(res.body).getJSONObject("item"))
            val updated = cacheStore.readItems(groupId).filter { it.id != item.id } + item
            cacheStore.writeItems(groupId, updated)
            item to TransportStatus(res.kind, res.pcLastSeen, System.currentTimeMillis())
        } catch (e: AuthException) {
            throw e
        } catch (e: ApiException) {
            throw e
        } catch (e: Throwable) {
            // Queue locally in persistent outbox so user never loses a shared link!
            val outboxEntry = PendingOutboxEntry(
                localId = "local_${UUID.randomUUID().toString().take(8)}",
                groupId = groupId,
                agentId = agentId ?: "antigravity",
                rawText = rawText.trim(),
                url = extractedUrl,
                note = extractedNote,
                createdAt = Instant.now().toString(),
            )
            cacheStore.enqueueOutbox(outboxEntry)
            val item = outboxEntry.toDisplayItem()
            item to TransportStatus(
                activeKind = TransportKind.OFFLINE,
                lastError = "Queued locally: ${e.message}",
            )
        }
    }

    suspend fun rerunItem(
        itemId: String,
        agentId: String? = null,
        groupId: String? = null,
    ): Pair<OrchestratorItem, TransportStatus> {
        val settings = settingsStore.load()
        val body = JSONObject().apply {
            if (!agentId.isNullOrBlank()) put("agent_id", agentId)
            if (!groupId.isNullOrBlank()) put("group_id", groupId)
        }
        val res = transport.requestJson(settings, "POST", "items/$itemId/rerun", body)
        val item = OrchestratorItem.fromJson(JSONObject(res.body).getJSONObject("item"))
        val updated = cacheStore.readItems(item.groupId).map { if (it.id == item.id) item else it }
        cacheStore.writeItems(item.groupId, updated)
        return item to TransportStatus(res.kind, res.pcLastSeen, System.currentTimeMillis())
    }

    suspend fun deleteItem(groupId: String, itemId: String): TransportStatus {
        if (itemId.startsWith("local_")) {
            val remaining = cacheStore.readOutbox().filter { it.localId != itemId }
            cacheStore.writeOutbox(remaining)
            return TransportStatus(TransportKind.OFFLINE)
        }
        val settings = settingsStore.load()
        val res = transport.requestJson(settings, "DELETE", "items/$itemId")
        val updated = cacheStore.readItems(groupId).filter { it.id != itemId }
        cacheStore.writeItems(groupId, updated)
        return TransportStatus(res.kind, res.pcLastSeen, System.currentTimeMillis())
    }

    suspend fun fetchTtsSamples(): Pair<List<TtsSample>, TransportStatus> {
        val settings = settingsStore.load()
        // Direct-only route (/api/tts-lab)
        val directSettings = settings.copy(connectionMode = ConnectionMode.DIRECT_ONLY)
        val res = transport.requestJson(directSettings, "GET", "tts-lab")
        val arr = JSONObject(res.body).optJSONArray("samples") ?: JSONArray()
        val list = buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { add(TtsSample.fromJson(it)) }
            }
        }
        return list to TransportStatus(res.kind, res.pcLastSeen, System.currentTimeMillis())
    }

    suspend fun downloadTtsSample(filename: String, destFile: File): TransportKind {
        val settings = settingsStore.load()
        return transport.downloadDirectFile(settings, "tts-lab/audio/$filename", destFile)
    }

    suspend fun runDiagnostics(): List<EndpointDiagnostic> =
        transport.probeAllEndpoints(settingsStore.load())

    private suspend fun flushOutboxInternal(settings: AppSettings) {
        val entries = cacheStore.readOutbox()
        if (entries.isEmpty()) return
        val remaining = mutableListOf<PendingOutboxEntry>()
        var hitNetworkError = false
        for (entry in entries) {
            if (hitNetworkError) {
                remaining += entry
                continue
            }
            try {
                val body = JSONObject().apply {
                    put("group_id", entry.groupId)
                    put("url", entry.url)
                    put("text", entry.rawText)
                    put("note", entry.note)
                    put("agent_id", entry.agentId)
                    put("source", "android_outbox")
                }
                transport.requestJson(settings, "POST", "items", body)
            } catch (_: AuthException) {
                remaining += entry
                hitNetworkError = true
            } catch (_: TransportUnavailableException) {
                remaining += entry
                hitNetworkError = true
            } catch (_: Exception) {
                // Drop invalid payload rather than permanently wedging outbox
            }
        }
        cacheStore.writeOutbox(remaining)
    }
}
