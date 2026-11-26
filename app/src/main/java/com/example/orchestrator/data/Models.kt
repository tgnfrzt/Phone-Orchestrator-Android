package com.example.orchestrator.data

import org.json.JSONArray
import org.json.JSONObject

enum class ConnectionMode(val id: String, val label: String, val subtitle: String) {
    AUTO("auto", "Auto Failover", "Try fast Direct PC first, seamlessly fall back to PythonAnywhere 24/7"),
    DIRECT_ONLY("direct", "Direct PC Only", "Only use LAN / Tailscale IP / Tailscale Funnel"),
    RELAY_ONLY("relay", "PythonAnywhere 24/7", "Always route via cloud relay (best away from home or if Funnel fails)");

    companion object {
        fun fromId(raw: String?): ConnectionMode =
            entries.firstOrNull { it.id == raw } ?: AUTO
    }
}

enum class TransportKind(val label: String, val shortLabel: String, val isDirect: Boolean) {
    LAN("Direct LAN PC", "LAN PC", true),
    TAILSCALE("Tailscale PC", "Tailscale PC", true),
    FUNNEL("Tailscale Funnel", "Funnel PC", true),
    PYTHONANYWHERE("PythonAnywhere Relay", "PythonAnywhere", false),
    OFFLINE("Offline Cache", "Offline Cache", false),
}

data class TransportStatus(
    val activeKind: TransportKind = TransportKind.OFFLINE,
    val pcLastSeen: String? = null,
    val lastSyncedAtMs: Long = 0L,
    val lastError: String? = null,
)

data class EndpointDiagnostic(
    val kind: TransportKind,
    val url: String,
    val ok: Boolean,
    val httpCode: Int?,
    val latencyMs: Long,
    val detail: String,
)

data class AppSettings(
    val lanUrl: String,
    val tailscaleUrl: String,
    val funnelUrl: String,
    val relayUrl: String,
    val apiToken: String,
    val connectionMode: ConnectionMode = ConnectionMode.AUTO,
)

data class GroupItem(
    val id: String,
    val name: String,
    val emoji: String,
    val description: String,
    val workspace: String,
    val defaultAgent: String,
    val sortOrder: Int = 100,
    val itemCount: Int = 0,
    val activeCount: Int = 0,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("emoji", emoji)
        put("description", description)
        put("workspace", workspace)
        put("default_agent", defaultAgent)
        put("sort_order", sortOrder)
        put("item_count", itemCount)
        put("active_count", activeCount)
    }

    companion object {
        fun fromJson(obj: JSONObject): GroupItem = GroupItem(
            id = obj.optString("id", ""),
            name = obj.optString("name", obj.optString("id", "Group")),
            emoji = obj.optString("emoji", "💬").ifBlank { "💬" },
            description = obj.optString("description", ""),
            workspace = obj.optString("workspace", ""),
            defaultAgent = obj.optString("default_agent", "antigravity").ifBlank { "antigravity" },
            sortOrder = obj.optInt("sort_order", 100),
            itemCount = obj.optInt("item_count", 0),
            activeCount = obj.optInt("active_count", 0),
        )

        fun listFromJsonArray(arr: JSONArray): List<GroupItem> =
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(fromJson(it)) }
                }
            }
    }
}

data class OrchestratorItem(
    val id: String,
    val groupId: String,
    val source: String,
    val agentId: String,
    val url: String,
    val userNote: String,
    val status: String,
    val stageLabel: String,
    val title: String,
    val platform: String,
    val transcript: String,
    val responseMd: String,
    val errorText: String,
    val createdAt: String,
    val updatedAt: String,
    val isLocalPending: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("group_id", groupId)
        put("source", source)
        put("agent_id", agentId)
        put("url", url)
        put("user_note", userNote)
        put("status", status)
        put("stage_label", stageLabel)
        put("title", title)
        put("platform", platform)
        put("transcript", transcript)
        put("response_md", responseMd)
        put("error_text", errorText)
        put("created_at", createdAt)
        put("updated_at", updatedAt)
        put("is_local_pending", isLocalPending)
    }

    companion object {
        fun fromJson(obj: JSONObject): OrchestratorItem = OrchestratorItem(
            id = obj.optString("id", ""),
            groupId = obj.optString("group_id", "quick_decode"),
            source = obj.optString("source", "android"),
            agentId = obj.optString("agent_id", "antigravity"),
            url = obj.optString("url", ""),
            userNote = obj.optString("user_note", ""),
            status = obj.optString("status", "queued"),
            stageLabel = obj.optString("stage_label", ""),
            title = obj.optString("title", ""),
            platform = obj.optString("platform", ""),
            transcript = obj.optString("transcript", ""),
            responseMd = obj.optString("response_md", ""),
            errorText = obj.optString("error_text", ""),
            createdAt = obj.optString("created_at", ""),
            updatedAt = obj.optString("updated_at", ""),
            isLocalPending = obj.optBoolean("is_local_pending", false),
        )

        fun listFromJsonArray(arr: JSONArray): List<OrchestratorItem> =
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(fromJson(it)) }
                }
            }
    }
}

data class PendingOutboxEntry(
    val localId: String,
    val groupId: String,
    val agentId: String,
    val rawText: String,
    val url: String,
    val note: String,
    val createdAt: String,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("local_id", localId)
        put("group_id", groupId)
        put("agent_id", agentId)
        put("raw_text", rawText)
        put("url", url)
        put("note", note)
        put("created_at", createdAt)
    }

    fun toDisplayItem(): OrchestratorItem = OrchestratorItem(
        id = localId,
        groupId = groupId,
        source = "android_outbox",
        agentId = agentId,
        url = url,
        userNote = note.ifBlank { url.ifBlank { rawText } },
        status = "queued",
        stageLabel = "Saved in phone outbox (will auto-send online)",
        title = "",
        platform = ShareParser.extractDomain(url),
        transcript = "",
        responseMd = "",
        errorText = "",
        createdAt = createdAt,
        updatedAt = createdAt,
        isLocalPending = true,
    )

    companion object {
        fun fromJson(obj: JSONObject): PendingOutboxEntry = PendingOutboxEntry(
            localId = obj.optString("local_id", ""),
            groupId = obj.optString("group_id", "quick_decode"),
            agentId = obj.optString("agent_id", "antigravity"),
            rawText = obj.optString("raw_text", ""),
            url = obj.optString("url", ""),
            note = obj.optString("note", ""),
            createdAt = obj.optString("created_at", ""),
        )
    }
}

data class TtsSample(
    val filename: String,
    val model: String,
    val device: String,
    val voice: String,
    val sizeKb: Double,
    val durationSec: Double?,
) {
    companion object {
        fun fromJson(obj: JSONObject): TtsSample = TtsSample(
            filename = obj.optString("filename", ""),
            model = obj.optString("model", obj.optString("filename", "")),
            device = obj.optString("device", "unknown"),
            voice = obj.optString("voice", ""),
            sizeKb = obj.optDouble("size_kb", 0.0),
            durationSec = if (obj.has("duration_sec") && !obj.isNull("duration_sec")) obj.optDouble("duration_sec") else null,
        )
    }
}

data class SharedPayload(
    val rawText: String,
    val subject: String,
    val extractedUrl: String,
    val initialNote: String,
    val suggestedGroupId: String,
)
