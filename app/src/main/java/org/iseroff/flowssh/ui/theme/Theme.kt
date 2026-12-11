package org.iseroff.flowssh.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import org.iseroff.flowssh.domain.model.AppAccentColor
import org.iseroff.flowssh.domain.model.AppSettings
import org.iseroff.flowssh.domain.model.ThemeMode

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

@Composable
fun FlowSshTheme(
    settings: AppSettings = AppSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val context = LocalContext.current
    val baseScheme = when {
        settings.accentColor == AppAccentColor.MONET && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> colorSchemeForAccent(settings.accentColor, darkTheme)
    }

    val colorScheme = if (darkTheme && settings.amoledBlack) {
        baseScheme.withAmoledBlack()
    } else {
        baseScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val motionSpecs = AppMotionSpecs.forStyle(settings.motionStyle)

    CompositionLocalProvider(
        LocalAppMotion provides motionSpecs,
        LocalHapticsEnabled provides settings.hapticsEnabled,
        LocalAppSettings provides settings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FlowSshTypography,
            content = content
        )
    }
}
