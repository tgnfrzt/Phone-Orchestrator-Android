package com.example.orchestrator.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val OrchestratorDarkScheme = darkColorScheme(
    primary = AccentIndigo,
    onPrimary = BgObsidian,
    primaryContainer = SurfaceUserBubble,
    onPrimaryContainer = TextPrimary,
    secondary = AccentCyan,
    onSecondary = BgObsidian,
    secondaryContainer = SurfaceElevated,
    onSecondaryContainer = TextPrimary,
    background = BgObsidian,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = StatusRose,
    onError = BgObsidian,
)

@Composable
fun OrchestratorTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = OrchestratorDarkScheme,
        typography = Typography,
        content = content,
    )
}
