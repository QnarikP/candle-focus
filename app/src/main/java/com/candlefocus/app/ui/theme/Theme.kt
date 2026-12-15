package com.candlefocus.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object Warm {
    val Bg = Color(0xFF0F0B08)
    val Card = Color(0xFF1C1510)
    val Card2 = Color(0xFF251C15)
    val Line = Color(0xFF3A2D22)
    val Text = Color(0xFFF6ECDF)
    val Muted = Color(0xFFB5A491)
    val Accent = Color(0xFFF2A541)
    val Accent2 = Color(0xFFFFCF7A)
    val OnAccent = Color(0xFF2A1600)
    val Cell = Color(0xFF241B14)
    val Up = Color(0xFF8FD19E)
    val Down = Color(0xFFF28B82)
}

@Composable
fun CandleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Warm.Accent,
            onPrimary = Warm.OnAccent,
            secondary = Warm.Accent2,
            onSecondary = Warm.OnAccent,
            background = Warm.Bg,
            onBackground = Warm.Text,
            surface = Warm.Bg,
            onSurface = Warm.Text,
            surfaceVariant = Warm.Card2,
            onSurfaceVariant = Warm.Muted,
            surfaceContainer = Warm.Card,
            surfaceContainerHigh = Warm.Card2,
            surfaceContainerHighest = Warm.Card2,
            surfaceContainerLow = Warm.Card,
            outline = Warm.Line,
            outlineVariant = Warm.Line,
        ),
        content = content,
    )
}
