# 📱 Phone Orchestrator (Android Client)

![Status: Experimental](https://img.shields.io/badge/Status-Experimental%20%2F%20Active%20Dev-f59e0b?style=flat)
![Platform: Android](https://img.shields.io/badge/Platform-Android-3ddc84?style=flat)
![Language: Kotlin](https://img.shields.io/badge/Language-Kotlin%20%2F%20Compose-7f52ff?style=flat)

> **⚠️ Experimental / Active Development:** Native Android Jetpack Compose client for [tgnfrzt/Phone-Orchestrator](https://github.com/tgnfrzt/Phone-Orchestrator), featuring automatic multi-transport fallback across LAN, Tailscale, Funnel, and Cloud Relay.

---

## 🚀 Setup & Build

1. Copy `orchestrator.local.properties.example` to `orchestrator.local.properties` (gitignored) and configure your local endpoints/token:
   ```properties
   ORCH_API_TOKEN=your_token
   ORCH_LAN_URL=http://192.168.1.100:8787
   ORCH_TAILSCALE_URL=
   ORCH_FUNNEL_URL=
   ORCH_RELAY_URL=
   ```
2. Open in Android Studio or build via Gradle:
   ```powershell
   .\gradlew assembleDebug
   ```
