package com.example.orchestrator.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AuthException(message: String) : Exception(message)

class ApiException(val httpCode: Int, message: String) : Exception("HTTP $httpCode: $message")

class TransportUnavailableException(message: String) : Exception(message)

data class TransportResponse(
    val body: String,
    val kind: TransportKind,
    val httpCode: Int,
    val latencyMs: Long,
    val pcLastSeen: String? = null,
)

class TransportEngine(
    private val baseClient: OkHttpClient = OkHttpClient.Builder().build(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private data class Candidate(
        val kind: TransportKind,
        val baseUrl: String,
        val connectTimeoutMs: Long,
        val readTimeoutMs: Long,
    )

    private val stateLock = Any()
    private var stickyKind: TransportKind? = null
    private var stickyUntilMs: Long = 0L

    fun invalidateSticky() {
        synchronized(stateLock) {
            stickyKind = null
            stickyUntilMs = 0L
        }
    }

    suspend fun requestJson(
        settings: AppSettings,
        method: String,
        route: String,
        jsonBody: JSONObject? = null,
    ): TransportResponse {
        val ordered = orderedCandidates(settings)
        if (ordered.isEmpty()) {
            throw TransportUnavailableException("No endpoint URLs configured.")
        }

        val failures = mutableListOf<String>()
        for (candidate in ordered) {
            val url = buildUrl(candidate, route)
            val start = clockMs()
            try {
                val res = executeSingle(
                    client = clientFor(candidate),
                    method = method,
                    url = url,
                    token = settings.apiToken,
                    jsonBody = jsonBody?.toString(),
                )
                val code = res.first
                val body = res.second
                val latency = (clockMs() - start).coerceAtLeast(0L)

                if (code == 401 || code == 403) {
                    throw AuthException("Authentication rejected ($code) by ${candidate.kind.label}. Verify API Token.")
                }
                if (code in 200..299) {
                    synchronized(stateLock) {
                        stickyKind = candidate.kind
                        stickyUntilMs = clockMs() + STICKY_TTL_MS
                    }
                    val pcSeen = extractPcLastSeen(body)
                    return TransportResponse(
                        body = body,
                        kind = candidate.kind,
                        httpCode = code,
                        latencyMs = latency,
                        pcLastSeen = pcSeen,
                    )
                }
                if (code in 400..499) {
                    throw ApiException(code, extractErrorMessage(body))
                }
                // 5xx (including 502 Bad Gateway from Tailscale Funnel): clear sticky and fail over!
                clearStickyIfMatches(candidate.kind)
                failures += "${candidate.kind.shortLabel}: HTTP $code"
            } catch (auth: AuthException) {
                throw auth
            } catch (api: ApiException) {
                throw api
            } catch (io: IOException) {
                clearStickyIfMatches(candidate.kind)
                failures += "${candidate.kind.shortLabel}: ${io.message ?: io.javaClass.simpleName}"
            }
        }
        throw TransportUnavailableException(failures.joinToString(" | "))
    }

    suspend fun downloadDirectFile(
        settings: AppSettings,
        directRoute: String,
        destFile: File,
    ): TransportKind = withContext(Dispatchers.IO) {
        val directOnly = candidatesForMode(settings, ConnectionMode.DIRECT_ONLY)
        val failures = mutableListOf<String>()
        for (candidate in directOnly) {
            val url = buildUrl(candidate, directRoute)
            try {
                val reqBuilder = Request.Builder().url(url).get()
                if (settings.apiToken.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer ${settings.apiToken}")
                    reqBuilder.header("X-Orch-Token", settings.apiToken)
                }
                val response = clientFor(candidate).newCall(reqBuilder.build()).execute()
                response.use { resp ->
                    if (resp.code in 200..299) {
                        val bytes = resp.body?.bytes() ?: ByteArray(0)
                        destFile.parentFile?.mkdirs()
                        destFile.writeBytes(bytes)
                        return@withContext candidate.kind
                    }
                    if (resp.code == 401 || resp.code == 403) {
                        throw AuthException("Audio download unauthorized (${resp.code}).")
                    }
                    failures += "${candidate.kind.shortLabel}: HTTP ${resp.code}"
                }
            } catch (io: IOException) {
                failures += "${candidate.kind.shortLabel}: ${io.message ?: io.javaClass.simpleName}"
            }
        }
        throw TransportUnavailableException(
            "Direct PC connection required for audio playback (${failures.joinToString(", ")})",
        )
    }

    suspend fun probeAllEndpoints(settings: AppSettings): List<EndpointDiagnostic> = coroutineScope {
        val all = buildRawCandidates(settings)
        all.map { candidate ->
            async(Dispatchers.IO) {
                val healthUrl = buildUrl(candidate, "health")
                val start = clockMs()
                try {
                    val res = executeSingle(
                        client = clientFor(candidate),
                        method = "GET",
                        url = healthUrl,
                        token = settings.apiToken,
                        jsonBody = null,
                    )
                    val latency = (clockMs() - start).coerceAtLeast(0L)
                    val code = res.first
                    val body = res.second
                    if (code in 200..299) {
                        val pcSeen = extractPcLastSeen(body)
                        val detail = if (pcSeen != null) "Online • PC synced: $pcSeen" else "Online"
                        EndpointDiagnostic(candidate.kind, candidate.baseUrl, true, code, latency, detail)
                    } else {
                        EndpointDiagnostic(candidate.kind, candidate.baseUrl, false, code, latency, "HTTP $code")
                    }
                } catch (e: Exception) {
                    val latency = (clockMs() - start).coerceAtLeast(0L)
                    EndpointDiagnostic(
                        kind = candidate.kind,
                        url = candidate.baseUrl,
                        ok = false,
                        httpCode = null,
                        latencyMs = latency,
                        detail = e.message ?: e.javaClass.simpleName,
                    )
                }
            }
        }.awaitAll()
    }

    private fun orderedCandidates(settings: AppSettings): List<Candidate> {
        val baseList = candidatesForMode(settings, settings.connectionMode)
        val sticky = synchronized(stateLock) {
            if (stickyKind != null && clockMs() < stickyUntilMs) stickyKind else null
        }
        if (sticky == null) return baseList
        val prioritized = baseList.firstOrNull { it.kind == sticky } ?: return baseList
        return listOf(prioritized) + baseList.filter { it.kind != sticky }
    }

    private fun candidatesForMode(settings: AppSettings, mode: ConnectionMode): List<Candidate> {
        val all = buildRawCandidates(settings)
        return when (mode) {
            ConnectionMode.AUTO -> all
            ConnectionMode.DIRECT_ONLY -> all.filter { it.kind.isDirect }
            ConnectionMode.RELAY_ONLY -> all.filter { !it.kind.isDirect }
        }
    }

    private fun buildRawCandidates(settings: AppSettings): List<Candidate> = buildList {
        if (settings.lanUrl.isNotBlank()) {
            add(Candidate(TransportKind.LAN, settings.lanUrl.trim().trimEnd('/'), 1500L, 8000L))
        }
        if (settings.tailscaleUrl.isNotBlank()) {
            add(Candidate(TransportKind.TAILSCALE, settings.tailscaleUrl.trim().trimEnd('/'), 2000L, 8000L))
        }
        if (settings.funnelUrl.isNotBlank()) {
            add(Candidate(TransportKind.FUNNEL, settings.funnelUrl.trim().trimEnd('/'), 3000L, 10000L))
        }
        if (settings.relayUrl.isNotBlank()) {
            add(Candidate(TransportKind.PYTHONANYWHERE, settings.relayUrl.trim().trimEnd('/'), 8000L, 15000L))
        }
    }

    private fun buildUrl(candidate: Candidate, route: String): String {
        val prefix = if (candidate.kind.isDirect) "/api" else "/orch"
        return "${candidate.baseUrl}$prefix/${route.trimStart('/')}"
    }

    private fun clientFor(candidate: Candidate): OkHttpClient = baseClient.newBuilder()
        .connectTimeout(candidate.connectTimeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(candidate.readTimeoutMs, TimeUnit.MILLISECONDS)
        .writeTimeout(candidate.readTimeoutMs, TimeUnit.MILLISECONDS)
        .build()

    private suspend fun executeSingle(
        client: OkHttpClient,
        method: String,
        url: String,
        token: String,
        jsonBody: String?,
    ): Pair<Int, String> = suspendCancellableCoroutine { cont ->
        val reqBuilder = Request.Builder().url(url)
        if (token.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $token")
            reqBuilder.header("X-Orch-Token", token)
        }
        val mediaType = "application/json; charset=utf-8".toMediaType()
        when (method.uppercase()) {
            "GET" -> reqBuilder.get()
            "DELETE" -> reqBuilder.delete(jsonBody?.toRequestBody(mediaType))
            "POST" -> reqBuilder.post((jsonBody ?: "{}").toRequestBody(mediaType))
            else -> reqBuilder.method(method, jsonBody?.toRequestBody(mediaType))
        }
        val call = client.newCall(reqBuilder.build())
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    val text = try {
                        resp.body?.string().orEmpty()
                    } catch (e: IOException) {
                        if (!cont.isCancelled) cont.resumeWithException(e)
                        return
                    }
                    if (!cont.isCancelled) {
                        cont.resume(resp.code to text)
                    }
                }
            }
        })
    }

    private fun clearStickyIfMatches(kind: TransportKind) {
        synchronized(stateLock) {
            if (stickyKind == kind) {
                stickyKind = null
                stickyUntilMs = 0L
            }
        }
    }

    private fun extractPcLastSeen(body: String): String? = try {
        val obj = JSONObject(body)
        if (obj.has("pc_last_seen") && !obj.isNull("pc_last_seen")) {
            obj.optString("pc_last_seen").ifBlank { null }
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

    private fun extractErrorMessage(body: String): String = try {
        val obj = JSONObject(body)
        obj.optString("detail").ifBlank { obj.optString("error", body.take(160)) }
    } catch (_: Exception) {
        body.take(160).ifBlank { "Request error" }
    }

    companion object {
        private const val STICKY_TTL_MS = 45_000L
    }
}
