package org.iseroff.flowssh.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.iseroff.flowssh.domain.model.AppAccentColor
import org.iseroff.flowssh.domain.model.TerminalTheme

// Neutral Dark Surfaces (Obsidian)
val DarkBackground = Color(0xFF0D1117)
val DarkSurface = Color(0xFF0D1117)
val DarkSurfaceContainerLowest = Color(0xFF090C10)
val DarkSurfaceContainerLow = Color(0xFF141B24)
val DarkSurfaceContainer = Color(0xFF1C2532)
val DarkSurfaceContainerHigh = Color(0xFF253041)
val DarkSurfaceContainerHighest = Color(0xFF2E3B4E)

val DarkOnBackground = Color(0xFFE6EDF3)
val DarkOnSurface = Color(0xFFE6EDF3)
val DarkOnSurfaceVariant = Color(0xFF9BA8B8)
val DarkOutline = Color(0xFF3A475A)
val DarkOutlineVariant = Color(0xFF273242)

val DarkError = Color(0xFFFB7185)
val DarkOnError = Color(0xFF4C0519)
val DarkErrorContainer = Color(0xFF70142A)
val DarkOnErrorContainer = Color(0xFFFFD9DF)

// Neutral Light Surfaces
val LightBackground = Color(0xFFF6F9FC)
val LightSurface = Color(0xFFF6F9FC)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFEDF2F7)
val LightSurfaceContainer = Color(0xFFE4ECF4)
val LightSurfaceContainerHigh = Color(0xFFD9E3EE)
val LightSurfaceContainerHighest = Color(0xFFCEDAE7)

val LightOnBackground = Color(0xFF141B24)
val LightOnSurface = Color(0xFF141B24)
val LightOnSurfaceVariant = Color(0xFF4B5868)
val LightOutline = Color(0xFF738294)
val LightOutlineVariant = Color(0xFFC5D0DC)

val LightError = Color(0xFFBA1A1A)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)

// Semantic & Terminal Constants
val StatusOnline = Color(0xFF34D399)
val StatusWarning = Color(0xFFFBBF24)
val StatusOffline = Color(0xFFFB7185)
val TerminalBackground = Color(0xFF0A0E14)
val TerminalForeground = Color(0xFFE6EDF3)

data class TerminalColorPalette(
    val background: Color,
    val foreground: Color,
    val muted: Color
)

fun terminalPaletteFor(theme: TerminalTheme): TerminalColorPalette = when (theme) {
    TerminalTheme.FLOW_DARK -> TerminalColorPalette(
        background = Color(0xFF0A0E14),
        foreground = Color(0xFFE6EDF3),
        muted = Color(0xFF8B949E)
    )
    TerminalTheme.DRACULA -> TerminalColorPalette(
        background = Color(0xFF282A36),
        foreground = Color(0xFFF8F8F2),
        muted = Color(0xFF6272A4)
    )
    TerminalTheme.NORD -> TerminalColorPalette(
        background = Color(0xFF2E3440),
        foreground = Color(0xFFECEFF4),
        muted = Color(0xFF81A1C1)
    )
    TerminalTheme.SOLARIZED_DARK -> TerminalColorPalette(
        background = Color(0xFF002B36),
        foreground = Color(0xFFEEE8D5),
        muted = Color(0xFF839496)
    )
    TerminalTheme.LIGHT -> TerminalColorPalette(
        background = Color(0xFFF8FAFC),
        foreground = Color(0xFF1E293B),
        muted = Color(0xFF64748B)
    )
}

fun ColorScheme.withAmoledBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0E14),
    surfaceContainer = Color(0xFF121720),
    surfaceContainerHigh = Color(0xFF1A222E),
    surfaceContainerHighest = Color(0xFF222C3B)
)

fun colorSchemeForAccent(accent: AppAccentColor, darkTheme: Boolean): ColorScheme {
    val resolvedAccent = if (accent == AppAccentColor.MONET) AppAccentColor.TEAL else accent
    return if (darkTheme) darkSchemeFor(resolvedAccent) else lightSchemeFor(resolvedAccent)
}

private data class AccentTokens(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color
)

private fun darkSchemeFor(accent: AppAccentColor): ColorScheme {
    val t = when (accent) {
        AppAccentColor.MONET,
        AppAccentColor.TEAL -> AccentTokens(
            primary = Color(0xFF4FD1C5),
            onPrimary = Color(0xFF003733),
            primaryContainer = Color(0xFF0E4F49),
            onPrimaryContainer = Color(0xFFA7F3EB),
            secondary = Color(0xFFB794F4),
            onSecondary = Color(0xFF2B1356),
            secondaryContainer = Color(0xFF422774),
            onSecondaryContainer = Color(0xFFE9DDFF),
            tertiary = Color(0xFFF6AD55),
            onTertiary = Color(0xFF432500),
            tertiaryContainer = Color(0xFF603700),
            onTertiaryContainer = Color(0xFFFFDDB8)
        )
        AppAccentColor.INDIGO -> AccentTokens(
            primary = Color(0xFFA5B4FC),
            onPrimary = Color(0xFF1A237E),
            primaryContainer = Color(0xFF313D8F),
            onPrimaryContainer = Color(0xFFE0E7FF),
            secondary = Color(0xFFC4B5FD),
            onSecondary = Color(0xFF2E1065),
            secondaryContainer = Color(0xFF4C1D95),
            onSecondaryContainer = Color(0xFFEDE9FE),
            tertiary = Color(0xFF67E8F9),
            onTertiary = Color(0xFF00363D),
            tertiaryContainer = Color(0xFF0E4F5C),
            onTertiaryContainer = Color(0xFFCFFAFE)
        )
        AppAccentColor.COBALT -> AccentTokens(
            primary = Color(0xFF7CB3FF),
            onPrimary = Color(0xFF002F6C),
            primaryContainer = Color(0xFF0A4896),
            onPrimaryContainer = Color(0xFFD6E6FF),
            secondary = Color(0xFF93C5FD),
            onSecondary = Color(0xFF0C2D59),
            secondaryContainer = Color(0xFF1E4377),
            onSecondaryContainer = Color(0xFFDBEAFE),
            tertiary = Color(0xFF5EEAD4),
            onTertiary = Color(0xFF003730),
            tertiaryContainer = Color(0xFF0D5248),
            onTertiaryContainer = Color(0xFFCCFBF1)
        )
        AppAccentColor.SKY -> AccentTokens(
            primary = Color(0xFF56CCF2),
            onPrimary = Color(0xFF003547),
            primaryContainer = Color(0xFF084D66),
            onPrimaryContainer = Color(0xFFC7EEFF),
            secondary = Color(0xFFA5D8FF),
            onSecondary = Color(0xFF0B3554),
            secondaryContainer = Color(0xFF194B70),
            onSecondaryContainer = Color(0xFFE0F2FE),
            tertiary = Color(0xFFFDE047),
            onTertiary = Color(0xFF3B3000),
            tertiaryContainer = Color(0xFF574700),
            onTertiaryContainer = Color(0xFFFEF9C3)
        )
        AppAccentColor.EMERALD -> AccentTokens(
            primary = Color(0xFF52E0A6),
            onPrimary = Color(0xFF003823),
            primaryContainer = Color(0xFF095236),
            onPrimaryContainer = Color(0xFFBAF7DC),
            secondary = Color(0xFF86EFAC),
            onSecondary = Color(0xFF05381A),
            secondaryContainer = Color(0xFF14532D),
            onSecondaryContainer = Color(0xFFDCFCE7),
            tertiary = Color(0xFF67E8F9),
            onTertiary = Color(0xFF00363D),
            tertiaryContainer = Color(0xFF0E4F5C),
            onTertiaryContainer = Color(0xFFCFFAFE)
        )
        AppAccentColor.ROSE -> AccentTokens(
            primary = Color(0xFFFF8DA1),
            onPrimary = Color(0xFF540A1E),
            primaryContainer = Color(0xFF771630),
            onPrimaryContainer = Color(0xFFFFD9E0),
            secondary = Color(0xFFF9A8D4),
            onSecondary = Color(0xFF500724),
            secondaryContainer = Color(0xFF701A42),
            onSecondaryContainer = Color(0xFFFCE7F3),
            tertiary = Color(0xFFFDBA74),
            onTertiary = Color(0xFF4A2000),
            tertiaryContainer = Color(0xFF6B3204),
            onTertiaryContainer = Color(0xFFFFEDD5)
        )
        AppAccentColor.AMBER -> AccentTokens(
            primary = Color(0xFFFBBF24),
            onPrimary = Color(0xFF422C00),
            primaryContainer = Color(0xFF614200),
            onPrimaryContainer = Color(0xFFFFE59E),
            secondary = Color(0xFFFDBA74),
            onSecondary = Color(0xFF4A2000),
            secondaryContainer = Color(0xFF6B3204),
            onSecondaryContainer = Color(0xFFFFEDD5),
            tertiary = Color(0xFF5EEAD4),
            onTertiary = Color(0xFF003730),
            tertiaryContainer = Color(0xFF0D5248),
            onTertiaryContainer = Color(0xFFCCFBF1)
        )
    }

    return darkColorScheme(
        primary = t.primary,
        onPrimary = t.onPrimary,
        primaryContainer = t.primaryContainer,
        onPrimaryContainer = t.onPrimaryContainer,
        secondary = t.secondary,
        onSecondary = t.onSecondary,
        secondaryContainer = t.secondaryContainer,
        onSecondaryContainer = t.onSecondaryContainer,
        tertiary = t.tertiary,
        onTertiary = t.onTertiary,
        tertiaryContainer = t.tertiaryContainer,
        onTertiaryContainer = t.onTertiaryContainer,
        background = DarkBackground,
        onBackground = DarkOnBackground,
        surface = DarkSurface,
        onSurface = DarkOnSurface,
        surfaceVariant = DarkSurfaceContainer,
        onSurfaceVariant = DarkOnSurfaceVariant,
        surfaceContainerLowest = DarkSurfaceContainerLowest,
        surfaceContainerLow = DarkSurfaceContainerLow,
        surfaceContainer = DarkSurfaceContainer,
        surfaceContainerHigh = DarkSurfaceContainerHigh,
        surfaceContainerHighest = DarkSurfaceContainerHighest,
        outline = DarkOutline,
        outlineVariant = DarkOutlineVariant,
        error = DarkError,
        onError = DarkOnError,
        errorContainer = DarkErrorContainer,
        onErrorContainer = DarkOnErrorContainer
    )
}

private fun lightSchemeFor(accent: AppAccentColor): ColorScheme {
    val t = when (accent) {
        AppAccentColor.MONET,
        AppAccentColor.TEAL -> AccentTokens(
            primary = Color(0xFF006A63),
            onPrimary = Color.White,
            primaryContainer = Color(0xFF9AF2E8),
            onPrimaryContainer = Color(0xFF00201D),
            secondary = Color(0xFF5D3FA3),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE8DDFF),
            onSecondaryContainer = Color(0xFF21005E),
            tertiary = Color(0xFF8C4F00),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFDDB7),
            onTertiaryContainer = Color(0xFF2D1600)
        )
        AppAccentColor.INDIGO -> AccentTokens(
            primary = Color(0xFF3F51B5),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFE0E7FF),
            onPrimaryContainer = Color(0xFF141B52),
            secondary = Color(0xFF6D28D9),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFEDE9FE),
            onSecondaryContainer = Color(0xFF230854),
            tertiary = Color(0xFF0E7490),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFCFFAFE),
            onTertiaryContainer = Color(0xFF002630)
        )
        AppAccentColor.COBALT -> AccentTokens(
            primary = Color(0xFF1565C0),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFD6E6FF),
            onPrimaryContainer = Color(0xFF001D45),
            secondary = Color(0xFF2563EB),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFDBEAFE),
            onSecondaryContainer = Color(0xFF0A245B),
            tertiary = Color(0xFF0F766E),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFCCFBF1),
            onTertiaryContainer = Color(0xFF002622)
        )
        AppAccentColor.SKY -> AccentTokens(
            primary = Color(0xFF0284C7),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFC7EEFF),
            onPrimaryContainer = Color(0xFF002638),
            secondary = Color(0xFF0369A1),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0F2FE),
            onSecondaryContainer = Color(0xFF06253A),
            tertiary = Color(0xFF9A6700),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFEF3C7),
            onTertiaryContainer = Color(0xFF311E00)
        )
        AppAccentColor.EMERALD -> AccentTokens(
            primary = Color(0xFF059669),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFBDF7DF),
            onPrimaryContainer = Color(0xFF002617),
            secondary = Color(0xFF16A34A),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFDCFCE7),
            onSecondaryContainer = Color(0xFF042D12),
            tertiary = Color(0xFF0E7490),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFCFFAFE),
            onTertiaryContainer = Color(0xFF002630)
        )
        AppAccentColor.ROSE -> AccentTokens(
            primary = Color(0xFFBE185D),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFD9E4),
            onPrimaryContainer = Color(0xFF3F0018),
            secondary = Color(0xFFDB2777),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFCE7F3),
            onSecondaryContainer = Color(0xFF440420),
            tertiary = Color(0xFFC2410C),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFFFEDD5),
            onTertiaryContainer = Color(0xFF3B1200)
        )
        AppAccentColor.AMBER -> AccentTokens(
            primary = Color(0xFFB45309),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFE59E),
            onPrimaryContainer = Color(0xFF311B00),
            secondary = Color(0xFFD97706),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFEDD5),
            onSecondaryContainer = Color(0xFF3B1900),
            tertiary = Color(0xFF0F766E),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFCCFBF1),
            onTertiaryContainer = Color(0xFF002622)
        )
    }

    return lightColorScheme(
        primary = t.primary,
        onPrimary = t.onPrimary,
        primaryContainer = t.primaryContainer,
        onPrimaryContainer = t.onPrimaryContainer,
        secondary = t.secondary,
        onSecondary = t.onSecondary,
        secondaryContainer = t.secondaryContainer,
        onSecondaryContainer = t.onSecondaryContainer,
        tertiary = t.tertiary,
        onTertiary = t.onTertiary,
        tertiaryContainer = t.tertiaryContainer,
        onTertiaryContainer = t.onTertiaryContainer,
        background = LightBackground,
        onBackground = LightOnBackground,
        surface = LightSurface,
        onSurface = LightOnSurface,
        surfaceVariant = LightSurfaceContainer,
        onSurfaceVariant = LightOnSurfaceVariant,
        surfaceContainerLowest = LightSurfaceContainerLowest,
        surfaceContainerLow = LightSurfaceContainerLow,
        surfaceContainer = LightSurfaceContainer,
        surfaceContainerHigh = LightSurfaceContainerHigh,
        surfaceContainerHighest = LightSurfaceContainerHighest,
        outline = LightOutline,
        outlineVariant = LightOutlineVariant,
        error = LightError,
        onError = LightOnError,
        errorContainer = LightErrorContainer,
        onErrorContainer = LightOnErrorContainer
    )
}
