package com.example.orchestrator.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class LocalCacheStore(context: Context) {
    private val cacheDir = File(context.filesDir, "orch_cache").apply { mkdirs() }
    private val groupsFile = File(cacheDir, "groups.json")
    private val itemsDir = File(cacheDir, "items_by_group").apply { mkdirs() }
    private val outboxFile = File(cacheDir, "outbox.json")

    @Synchronized
    fun readGroups(): List<GroupItem> {
        if (!groupsFile.isFile) return defaultGroups()
        return try {
            val arr = JSONArray(groupsFile.readText())
            GroupItem.listFromJsonArray(arr).ifEmpty { defaultGroups() }
        } catch (_: Exception) {
            defaultGroups()
        }
    }

    @Synchronized
    fun writeGroups(groups: List<GroupItem>) {
        val arr = JSONArray().apply { groups.forEach { put(it.toJson()) } }
        groupsFile.writeText(arr.toString())
    }

    @Synchronized
    fun readItems(groupId: String): List<OrchestratorItem> {
        val f = groupItemsFile(groupId)
        if (!f.isFile) return emptyList()
        return try {
            OrchestratorItem.listFromJsonArray(JSONArray(f.readText()))
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun writeItems(groupId: String, items: List<OrchestratorItem>) {
        val arr = JSONArray().apply { items.forEach { put(it.toJson()) } }
        groupItemsFile(groupId).writeText(arr.toString())
    }

    @Synchronized
    fun readOutbox(): List<PendingOutboxEntry> {
        if (!outboxFile.isFile) return emptyList()
        return try {
            val arr = JSONArray(outboxFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(PendingOutboxEntry.fromJson(it)) }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun enqueueOutbox(entry: PendingOutboxEntry) {
        val current = readOutbox().toMutableList()
        current.add(entry)
        writeOutbox(current)
    }

    @Synchronized
    fun writeOutbox(entries: List<PendingOutboxEntry>) {
        val arr = JSONArray().apply { entries.forEach { put(it.toJson()) } }
        outboxFile.writeText(arr.toString())
    }

    private fun groupItemsFile(groupId: String): File {
        val safe = groupId.replace(Regex("""[^a-zA-Z0-9_-]"""), "_")
        return File(itemsDir, "$safe.json")
    }

    companion object {
        fun defaultGroups(): List<GroupItem> = listOf(
            GroupItem(
                id = "video_lab",
                name = "Video Lab",
                emoji = "🎬",
                description = "Deconstruct AI/viral videos, extract hooks & Google Flow/Veo recipes, and draft new episode concepts.",
                workspace = """E:\ai-agent\director""",
                defaultAgent = "antigravity",
                sortOrder = 1,
            ),
            GroupItem(
                id = "tech_research",
                name = "Local AI & Tech",
                emoji = "🧠",
                description = "Research local AI models, GGUF quants, TTS, & tools tested for GTX 1650 (4GB VRAM) + 32GB RAM, saved to Obsidian.",
                workspace = """E:\ai-agent\notes""",
                defaultAgent = "antigravity",
                sortOrder = 2,
            ),
            GroupItem(
                id = "trading_bot",
                name = "Trading Bot",
                emoji = "📈",
                description = "Evaluate crypto/quant ideas directly against Argon Quant V5 code and propose safe patch diffs.",
                workspace = """E:\unity\ai_workspace\trading-bot""",
                defaultAgent = "antigravity",
                sortOrder = 3,
            ),
            GroupItem(
                id = "quick_decode",
                name = "Quick Decode",
                emoji = "⚡",
                description = "Fast, direct breakdowns of any video, post, repo, or question with zero IDE clutter.",
                workspace = """E:\ai-agent""",
                defaultAgent = "antigravity",
                sortOrder = 4,
            ),
            GroupItem(
                id = "hermes",
                name = "Hermes Lab",
                emoji = "🤖",
                description = "Route prompts/links to local Hermes Agent (Qwen3.6-35B-A3B) or swap back to Antigravity anytime.",
                workspace = """E:\ai-agent""",
                defaultAgent = "hermes",
                sortOrder = 5,
            ),
        )
    }
}
