package com.example.orchestrator

import com.example.orchestrator.data.ShareParser
import org.junit.Assert.assertEquals
import org.junit.Test

class ShareParserTest {
    @Test
    fun extractsUrlAndRemainingNoteFromSharedSocialString() {
        val raw = "Check out this crazy AI workflow! https://www.instagram.com/reel/Df5HW3BhJAn/?hl=en) super clean"
        val (url, note) = ShareParser.extractUrlAndNote(raw)
        assertEquals("https://www.instagram.com/reel/Df5HW3BhJAn/?hl=en", url)
        assertEquals("Check out this crazy AI workflow! super clean", note)
    }

    @Test
    fun suggestsExpectedGroupIdsByDomainAndKeywords() {
        assertEquals("video_lab", ShareParser.suggestGroupId("https://vm.tiktok.com/ZN8mkSxfS/", ""))
        assertEquals("video_lab", ShareParser.suggestGroupId("https://www.instagram.com/p/xyz/", ""))
        assertEquals("tech_research", ShareParser.suggestGroupId("https://github.com/QwenLM/Qwen3-TTS", ""))
        assertEquals("trading_bot", ShareParser.suggestGroupId("https://www.tradingview.com/chart/abc/", ""))
        assertEquals("quick_decode", ShareParser.suggestGroupId("https://example.com/article", "interesting essay"))
    }
}
