package com.example.orchestrator.data

import android.content.Context
import android.content.SharedPreferences
import com.example.orchestrator.BuildConfig

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("orchestrator_settings", Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        lanUrl = prefs.getString(KEY_LAN_URL, BuildConfig.DEFAULT_LAN_URL).orEmpty()
            .ifBlank { BuildConfig.DEFAULT_LAN_URL },
        tailscaleUrl = prefs.getString(KEY_TAILSCALE_URL, BuildConfig.DEFAULT_TAILSCALE_URL).orEmpty()
            .ifBlank { BuildConfig.DEFAULT_TAILSCALE_URL },
        funnelUrl = prefs.getString(KEY_FUNNEL_URL, BuildConfig.DEFAULT_FUNNEL_URL).orEmpty()
            .ifBlank { BuildConfig.DEFAULT_FUNNEL_URL },
        relayUrl = prefs.getString(KEY_RELAY_URL, BuildConfig.DEFAULT_RELAY_URL).orEmpty()
            .ifBlank { BuildConfig.DEFAULT_RELAY_URL },
        apiToken = prefs.getString(KEY_API_TOKEN, BuildConfig.DEFAULT_API_TOKEN).orEmpty(),
        connectionMode = ConnectionMode.fromId(prefs.getString(KEY_MODE, ConnectionMode.AUTO.id)),
    )

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_LAN_URL, settings.lanUrl.trim().trimEnd('/'))
            .putString(KEY_TAILSCALE_URL, settings.tailscaleUrl.trim().trimEnd('/'))
            .putString(KEY_FUNNEL_URL, settings.funnelUrl.trim().trimEnd('/'))
            .putString(KEY_RELAY_URL, settings.relayUrl.trim().trimEnd('/'))
            .putString(KEY_API_TOKEN, settings.apiToken.trim())
            .putString(KEY_MODE, settings.connectionMode.id)
            .apply()
    }

    companion object {
        private const val KEY_LAN_URL = "lan_url"
        private const val KEY_TAILSCALE_URL = "tailscale_url"
        private const val KEY_FUNNEL_URL = "funnel_url"
        private const val KEY_RELAY_URL = "relay_url"
        private const val KEY_API_TOKEN = "api_token"
        private const val KEY_MODE = "connection_mode"
    }
}
