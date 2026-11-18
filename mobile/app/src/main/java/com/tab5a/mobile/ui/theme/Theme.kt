package com.tab5a.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val TabkhaColorScheme = lightColorScheme(
    primary = HarissaRed,
    onPrimary = TahiniIvory,
    primaryContainer = SteamCream,
    onPrimaryContainer = PotBrown,
    secondary = PotBrown,
    onSecondary = TahiniIvory,
    background = Tab5aBackground,
    onBackground = Tab5aTextPrimary,
    surface = Tab5aSurface,
    onSurface = Tab5aTextPrimary,
    surfaceVariant = Tab5aFieldBackground,
    onSurfaceVariant = Tab5aTextSecondary,
    outline = Tab5aBorder,
    errorContainer = Tab5aErrorContainer,
    onErrorContainer = Tab5aOnError
)

@Composable
fun Tab5aTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TabkhaColorScheme,
        content = content
    )
}
