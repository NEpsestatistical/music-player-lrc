package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioAmber,
    onPrimary = OnAmberInk,
    primaryContainer = DeepAmberContainer,
    onPrimaryContainer = GlowGold,
    secondary = CopperRose,
    onSecondary = InkWhite,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = InkSecondary,
    tertiary = MintSynced,
    onTertiary = OnAmberInk,
    tertiaryContainer = MintContainer,
    onTertiaryContainer = MintSynced,
    background = ObsidianBg,
    onBackground = InkWhite,
    surface = CharcoalSurface,
    onSurface = InkWhite,
    surfaceVariant = GraphiteElevated,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = GraphiteElevated,
    surfaceContainerHigh = SlateContainer,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder,
    error = CoralError,
    onError = OnAmberInk,
    errorContainer = ErrorContainerDark,
    onErrorContainer = CoralError,
)

@Composable
fun LyricSyncTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = Typography,
        content = content,
    )
}
