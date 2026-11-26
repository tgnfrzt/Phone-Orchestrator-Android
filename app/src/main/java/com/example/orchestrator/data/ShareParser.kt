package com.example.orchestrator.data

import java.net.URI

object ShareParser {
    private val URL_REGEX = Regex("""https?://[^\s<>\]"']+""", RegexOption.IGNORE_CASE)

    private val VIDEO_DOMAINS = listOf(
        "tiktok.com",
        "instagram.com",
        "instagr.am",
        "youtube.com",
        "youtu.be",
        "vimeo.com",
        "twitch.tv",
        "capcut.com",
    )

    private val TECH_DOMAINS = listOf(
        "github.com",
        "huggingface.co",
        "arxiv.org",
        "ollama.com",
        "reddit.com",
        "news.ycombinator.com",
    )

    private val TRADING_DOMAINS = listOf(
        "tradingview.com",
        "binance.com",
        "coingecko.com",
        "coinmarketcap.com",
        "dexscreener.com",
        "hyperliquid.xyz",
    )

    fun extractUrlAndNote(rawText: String, subject: String? = null): Pair<String, String> {
        val text = rawText.trim()
        val extra = subject?.trim().orEmpty()
        val match = URL_REGEX.find(text)
        if (match == null) {
            val combined = listOf(extra, text)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString("\n")
            return "" to combined
        }

        val url = match.value.trimEnd('.', ',', ')', ';', '!')
        val remainder = (text.substring(0, match.range.first) + " " + text.substring(match.range.last + 1))
            .replace(Regex("""\s+"""), " ")
            .trim()
        val combinedNote = listOf(extra, remainder)
            .filter { it.isNotBlank() && it != url }
            .distinct()
            .joinToString(" — ")
        return url to combinedNote
    }

    fun extractDomain(url: String): String {
        if (url.isBlank()) return ""
        return try {
            val host = URI(url.trim()).host.orEmpty().lowercase()
            host.removePrefix("www.").removePrefix("m.")
        } catch (_: Exception) {
            ""
        }
    }

    fun suggestGroupId(url: String, text: String): String {
        val hay = "${url.lowercase()} ${text.lowercase()}"
        if (VIDEO_DOMAINS.any { hay.contains(it) }) return "video_lab"
        if (TRADING_DOMAINS.any { hay.contains(it) } ||
            Regex("""\b(crypto|trading|scalp|backtest|orderbook|rsi|vwap|btc|eth|sol)\b""").containsMatchIn(hay)
        ) {
            return "trading_bot"
        }
        if (TECH_DOMAINS.any { hay.contains(it) } ||
            Regex("""\b(gguf|llama\.cpp|quant|qwen|vram|tts|whisper|lora|comfyui|mcp)\b""").containsMatchIn(hay)
        ) {
            return "tech_research"
        }
        return "quick_decode"
    }

    fun buildSharedPayload(sharedText: String, subject: String? = null): SharedPayload {
        val (url, note) = extractUrlAndNote(sharedText, subject)
        return SharedPayload(
            rawText = sharedText.trim(),
            subject = subject.orEmpty().trim(),
            extractedUrl = url,
            initialNote = note,
            suggestedGroupId = suggestGroupId(url, "$sharedText ${subject.orEmpty()}"),
        )
    }
}
