package org.iseroff.flowssh.data.repository

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.iseroff.flowssh.domain.model.AppAccentColor
import org.iseroff.flowssh.domain.model.AppLogLevel
import org.iseroff.flowssh.domain.model.AppSettings
import org.iseroff.flowssh.domain.model.MotionStyle
import org.iseroff.flowssh.domain.model.TerminalTheme
import org.iseroff.flowssh.domain.model.ThemeMode
import org.iseroff.flowssh.domain.repository.SettingsRepository

class SettingsRepositoryImpl(
    private val prefs: SharedPreferences
) : SettingsRepository {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private val _settings = MutableStateFlow(readFromPrefs())
    override val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _settings.update { it.copy(themeMode = mode) }
    }

    override fun setAmoledBlack(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AMOLED_BLACK, enabled).apply()
        _settings.update { it.copy(amoledBlack = enabled) }
    }

    override fun setAccentColor(accent: AppAccentColor) {
        prefs.edit().putString(KEY_ACCENT_COLOR, accent.name).apply()
        _settings.update { it.copy(accentColor = accent) }
    }

    override fun setMotionStyle(style: MotionStyle) {
        prefs.edit().putString(KEY_MOTION_STYLE, style.name).apply()
        _settings.update { it.copy(motionStyle = style) }
    }

    override fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTICS_ENABLED, enabled).apply()
        _settings.update { it.copy(hapticsEnabled = enabled) }
    }

    override fun setTerminalTheme(theme: TerminalTheme) {
        prefs.edit().putString(KEY_TERMINAL_THEME, theme.name).apply()
        _settings.update { it.copy(terminalTheme = theme) }
    }

    override fun setDefaultTerminalFontSizeSp(sizeSp: Int) {
        val clamped = sizeSp.coerceIn(AppSettings.MIN_FONT_SIZE_SP, AppSettings.MAX_FONT_SIZE_SP)
        prefs.edit().putInt(KEY_TERMINAL_FONT_SIZE, clamped).apply()
        _settings.update { it.copy(defaultTerminalFontSizeSp = clamped) }
    }

    override fun setLoggingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOGGING_ENABLED, enabled).apply()
        _settings.update { it.copy(loggingEnabled = enabled) }
    }

    override fun setLogLevel(level: AppLogLevel) {
        prefs.edit().putString(KEY_LOG_LEVEL, level.name).apply()
        _settings.update { it.copy(logLevel = level) }
    }

    override fun resetDefaults() {
        prefs.edit().clear().apply()
        _settings.value = AppSettings()
    }

    private fun readFromPrefs(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = parseEnum(prefs.getString(KEY_THEME_MODE, null), defaults.themeMode),
            amoledBlack = prefs.getBoolean(KEY_AMOLED_BLACK, defaults.amoledBlack),
            accentColor = parseEnum(prefs.getString(KEY_ACCENT_COLOR, null), defaults.accentColor),
            motionStyle = parseEnum(prefs.getString(KEY_MOTION_STYLE, null), defaults.motionStyle),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS_ENABLED, defaults.hapticsEnabled),
            terminalTheme = parseEnum(prefs.getString(KEY_TERMINAL_THEME, null), defaults.terminalTheme),
            defaultTerminalFontSizeSp = prefs.getInt(
                KEY_TERMINAL_FONT_SIZE,
                defaults.defaultTerminalFontSizeSp
            ).coerceIn(AppSettings.MIN_FONT_SIZE_SP, AppSettings.MAX_FONT_SIZE_SP),
            loggingEnabled = prefs.getBoolean(KEY_LOGGING_ENABLED, defaults.loggingEnabled),
            logLevel = parseEnum(prefs.getString(KEY_LOG_LEVEL, null), defaults.logLevel)
        )
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    companion object {
        const val PREFS_NAME = "flowssh_app_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_AMOLED_BLACK = "amoled_black"
        private const val KEY_ACCENT_COLOR = "accent_color"
        private const val KEY_MOTION_STYLE = "motion_style"
        private const val KEY_HAPTICS_ENABLED = "haptics_enabled"
        private const val KEY_TERMINAL_THEME = "terminal_theme"
        private const val KEY_TERMINAL_FONT_SIZE = "terminal_font_size"
        private const val KEY_LOGGING_ENABLED = "logging_enabled"
        private const val KEY_LOG_LEVEL = "log_level"
    }
}
