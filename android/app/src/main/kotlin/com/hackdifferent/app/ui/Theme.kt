package com.hackdifferent.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.audiencekit.Branding

private val HackGreen = Color(0xFF32D74B)
/** Readable text on [HackGreen]: the SDK's near-black for light fills. */
private val HackOnGreen = Color(0xFF111411)
private val HackCyan = Color(0xFF5AC8FA)
private val HackDarkBg = Color(0xFF0E110E)
private val HackDarkSurface = Color(0xFF181C18)

// Neutral greens for every role darkColorScheme would otherwise fill with Material's baseline purple. Measured
// against the cards (surfaceContainerHighest, #252A25): text roles pass WCAG AA (4.5:1) and lines and borders pass
// 3:1 for non-text, which Material's outlineVariant (#49454F, 1.3:1 on its own cards) did not.
private val HackOnSurface = Color(0xFFE4E8E2) // 11.8:1 on cards
private val HackOnSurfaceVariant = Color(0xFFC2C8BE) // 8.6:1 on cards, 11.1:1 on the background
private val HackOutline = Color(0xFF8C9488) // 4.7:1 on cards
private val HackOutlineVariant = Color(0xFF737B70) // 3.3:1 on cards
private val HackSelected = Color(0xFF2F4A1F) // selected chips and the tab indicator
private val HackOnSelected = Color(0xFFD9F5B0) // 8.3:1 on HackSelected

/**
 * Hack Different is dark-mode only: the palette is designed for dark and the
 * app ignores the system light/dark setting.
 */
@Composable
fun HackDifferentTheme(
    branding: Branding? = null,
    content: @Composable () -> Unit,
) {
    val dynamicAccent = branding?.theme?.color("accent", dark = true)?.let { Color(it.toArgb()) }
    // Text on the accent: the theme's on-accent when it passes WCAG AA, else near-black or white, whichever
    // reads. Lime needs dark text (white on #c5f467 is 1.3:1).
    val onAccent = branding?.theme?.onAccent(dark = true)?.let { Color(it.toArgb()) } ?: HackOnGreen

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = dynamicAccent ?: HackGreen,
            onPrimary = onAccent,
            secondary = HackCyan,
            onSecondary = HackOnGreen,
            primaryContainer = HackSelected,
            onPrimaryContainer = HackOnSelected,
            secondaryContainer = HackSelected,
            onSecondaryContainer = HackOnSelected,
            tertiary = HackCyan,
            onTertiary = HackOnGreen,
            background = HackDarkBg,
            onBackground = HackOnSurface,
            surface = HackDarkSurface,
            onSurface = HackOnSurface,
            surfaceVariant = Color(0xFF252A25),
            onSurfaceVariant = HackOnSurfaceVariant,
            surfaceDim = HackDarkBg,
            surfaceBright = Color(0xFF343A34),
            surfaceContainerLowest = Color(0xFF0A0C0A),
            surfaceContainerLow = Color(0xFF141814),
            surfaceContainer = HackDarkSurface,
            surfaceContainerHigh = Color(0xFF1F241F),
            surfaceContainerHighest = Color(0xFF252A25),
            surfaceTint = Color.Transparent,
            inverseSurface = HackOnSurface,
            inverseOnSurface = HackDarkSurface,
            outline = HackOutline,
            outlineVariant = HackOutlineVariant,
        ),
        content = content,
    )
}
