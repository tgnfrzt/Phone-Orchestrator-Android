package com.example.orchestrator

import com.example.orchestrator.data.AppSettings
import com.example.orchestrator.data.AuthException
import com.example.orchestrator.data.ConnectionMode
import com.example.orchestrator.data.TransportEngine
import com.example.orchestrator.data.TransportKind
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket

class TransportEngineTest {

    private fun closedLocalUrl(): String {
        val port = ServerSocket(0).use { it.localPort }
        return "http://127.0.0.1:$port"
    }

    @Test
    fun fallsBackToPythonAnywhereWhenFunnelReturns502AndLanUnreachable() = runTest {
        val funnelServer = MockWebServer()
        val relayServer = MockWebServer()
        funnelServer.start()
        relayServer.start()
        try {
            funnelServer.enqueue(MockResponse().setResponseCode(502).setBody("Bad Gateway"))
            relayServer.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .setBody("""{"ok":true,"groups":[],"pc_last_seen":"2026-11-24T06:24:00+00:00"}"""),
            )

            val closedUrl = closedLocalUrl()
            val settings = AppSettings(
                lanUrl = closedUrl,
                tailscaleUrl = "",
                funnelUrl = funnelServer.url("/").toString().trimEnd('/'),
                relayUrl = relayServer.url("/").toString().trimEnd('/'),
                apiToken = "secret-token-123",
                connectionMode = ConnectionMode.AUTO,
            )

            val engine = TransportEngine()
            val res = engine.requestJson(settings, "GET", "groups")

            assertEquals(TransportKind.PYTHONANYWHERE, res.kind)
            assertEquals(200, res.httpCode)
            assertEquals("2026-11-24T06:24:00+00:00", res.pcLastSeen)

            val funnelReq = funnelServer.takeRequest()
            assertEquals("/api/groups", funnelReq.path)
            assertEquals("Bearer secret-token-123", funnelReq.getHeader("Authorization"))

            val relayReq = relayServer.takeRequest()
            assertEquals("/orch/groups", relayReq.path)
            assertEquals("Bearer secret-token-123", relayReq.getHeader("Authorization"))
        } finally {
            funnelServer.shutdown()
            relayServer.shutdown()
        }
    }

    @Test
    fun usesDirectFunnelWithoutHittingRelayWhenHealthyAndUsesStickyCache() = runTest {
        val funnelServer = MockWebServer()
        val relayServer = MockWebServer()
        funnelServer.start()
        relayServer.start()
        try {
            funnelServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true,"groups":[]}"""))
            funnelServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true,"items":[]}"""))

            val settings = AppSettings(
                lanUrl = "",
                tailscaleUrl = "",
                funnelUrl = funnelServer.url("/").toString().trimEnd('/'),
                relayUrl = relayServer.url("/").toString().trimEnd('/'),
                apiToken = "tok-direct",
                connectionMode = ConnectionMode.AUTO,
            )

            val engine = TransportEngine()
            val r1 = engine.requestJson(settings, "GET", "groups")
            val r2 = engine.requestJson(settings, "GET", "items")

            assertEquals(TransportKind.FUNNEL, r1.kind)
            assertEquals(TransportKind.FUNNEL, r2.kind)
            assertEquals(0, relayServer.requestCount)
        } finally {
            funnelServer.shutdown()
            relayServer.shutdown()
        }
    }

    @Test
    fun clearsStickyAndFailsOverToRelayWhenDirectSuddenlyReturns502() = runTest {
        val funnelServer = MockWebServer()
        val relayServer = MockWebServer()
        funnelServer.start()
        relayServer.start()
        try {
            funnelServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true,"groups":[]}"""))
            funnelServer.enqueue(MockResponse().setResponseCode(502).setBody("Bad Gateway"))
            relayServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true,"items":[]}"""))

            val settings = AppSettings(
                lanUrl = "",
                tailscaleUrl = "",
                funnelUrl = funnelServer.url("/").toString().trimEnd('/'),
                relayUrl = relayServer.url("/").toString().trimEnd('/'),
                apiToken = "tok",
                connectionMode = ConnectionMode.AUTO,
            )

            val engine = TransportEngine()
            val r1 = engine.requestJson(settings, "GET", "groups")
            assertEquals(TransportKind.FUNNEL, r1.kind)

            val r2 = engine.requestJson(settings, "GET", "items")
            assertEquals(TransportKind.PYTHONANYWHERE, r2.kind)
            assertEquals(1, relayServer.requestCount)
        } finally {
            funnelServer.shutdown()
            relayServer.shutdown()
        }
    }

    @Test
    fun throwsAuthExceptionOn401() = runTest {
        val relayServer = MockWebServer()
        relayServer.start()
        try {
            relayServer.enqueue(MockResponse().setResponseCode(401).setBody("""{"ok":false,"error":"unauthorized"}"""))
            val settings = AppSettings(
                lanUrl = "",
                tailscaleUrl = "",
                funnelUrl = "",
                relayUrl = relayServer.url("/").toString().trimEnd('/'),
                apiToken = "bad-token",
                connectionMode = ConnectionMode.RELAY_ONLY,
            )
            val engine = TransportEngine()
            var caught = false
            try {
                engine.requestJson(settings, "GET", "groups")
            } catch (_: AuthException) {
                caught = true
            }
            assertTrue("Expected AuthException on HTTP 401", caught)
        } finally {
            relayServer.shutdown()
        }
    }
}
