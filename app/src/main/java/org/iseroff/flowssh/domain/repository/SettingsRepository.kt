package org.iseroff.flowssh.domain.repository

import kotlinx.coroutines.flow.StateFlow
import org.iseroff.flowssh.domain.model.AppAccentColor
import org.iseroff.flowssh.domain.model.AppLogLevel
import org.iseroff.flowssh.domain.model.AppSettings
import org.iseroff.flowssh.domain.model.MotionStyle
import org.iseroff.flowssh.domain.model.TerminalTheme
import org.iseroff.flowssh.domain.model.ThemeMode

interface SettingsRepository {
    val settings: StateFlow<AppSettings>

    fun setThemeMode(mode: ThemeMode)
    fun setAmoledBlack(enabled: Boolean)
    fun setAccentColor(accent: AppAccentColor)
    fun setMotionStyle(style: MotionStyle)
    fun setHapticsEnabled(enabled: Boolean)
    fun setTerminalTheme(theme: TerminalTheme)
    fun setDefaultTerminalFontSizeSp(sizeSp: Int)
    fun setLoggingEnabled(enabled: Boolean)
    fun setLogLevel(level: AppLogLevel)
    fun resetDefaults()
}
