package org.iseroff.flowssh

import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import org.iseroff.flowssh.data.repository.SettingsRepositoryImpl
import org.iseroff.flowssh.domain.model.AppAccentColor
import org.iseroff.flowssh.domain.model.AppLogLevel
import org.iseroff.flowssh.domain.model.AppSettings
import org.iseroff.flowssh.domain.model.MotionStyle
import org.iseroff.flowssh.domain.model.TerminalTheme
import org.iseroff.flowssh.domain.model.ThemeMode
import org.iseroff.flowssh.ui.theme.AppMotionSpecs
import org.iseroff.flowssh.ui.theme.colorSchemeForAccent
import org.iseroff.flowssh.ui.theme.terminalPaletteFor
import org.iseroff.flowssh.ui.theme.withAmoledBlack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsAndThemeTest {

    @Test
    fun `settings repository persists updates, clamps font size, and resets defaults`() {
        val prefs = InMemorySharedPreferences()
        val repo = SettingsRepositoryImpl(prefs)

        assertEquals(AppSettings(), repo.settings.value)

        repo.setThemeMode(ThemeMode.DARK)
        repo.setAmoledBlack(true)
        repo.setAccentColor(AppAccentColor.INDIGO)
        repo.setMotionStyle(MotionStyle.STANDARD)
        repo.setHapticsEnabled(false)
        repo.setTerminalTheme(TerminalTheme.NORD)
        repo.setDefaultTerminalFontSizeSp(40) // should clamp to 22
        repo.setLoggingEnabled(true)
        repo.setLogLevel(AppLogLevel.DEBUG)

        val updated = repo.settings.value
        assertEquals(ThemeMode.DARK, updated.themeMode)
        assertTrue(updated.amoledBlack)
        assertEquals(AppAccentColor.INDIGO, updated.accentColor)
        assertEquals(MotionStyle.STANDARD, updated.motionStyle)
        assertFalse(updated.hapticsEnabled)
        assertEquals(TerminalTheme.NORD, updated.terminalTheme)
        assertEquals(AppSettings.MAX_FONT_SIZE_SP, updated.defaultTerminalFontSizeSp)
        assertTrue(updated.loggingEnabled)
        assertEquals(AppLogLevel.DEBUG, updated.logLevel)

        // New instance reads persisted state from SharedPreferences
        val reloaded = SettingsRepositoryImpl(prefs)
        assertEquals(updated, reloaded.settings.value)

        repo.setDefaultTerminalFontSizeSp(2) // should clamp to 8
        assertEquals(AppSettings.MIN_FONT_SIZE_SP, repo.settings.value.defaultTerminalFontSizeSp)

        repo.resetDefaults()
        assertEquals(AppSettings(), repo.settings.value)
    }

    @Test
    fun `accent color schemes and amoledBlack override work cleanly`() {
        val seenPrimaries = mutableSetOf<Color>()
        for (accent in AppAccentColor.entries) {
            val dark = colorSchemeForAccent(accent, darkTheme = true)
            val light = colorSchemeForAccent(accent, darkTheme = false)
            assertNotEquals(dark.background, light.background)
            if (accent != AppAccentColor.MONET) {
                seenPrimaries += dark.primary
            }
        }
        assertEquals(AppAccentColor.entries.size - 1, seenPrimaries.size)

        val amoled = colorSchemeForAccent(AppAccentColor.TEAL, darkTheme = true).withAmoledBlack()
        assertEquals(Color.Black, amoled.background)
        assertEquals(Color.Black, amoled.surface)
        assertEquals(Color.Black, amoled.surfaceContainerLowest)
    }

    @Test
    fun `motion specs and terminal palettes cover all enum values`() {
        val expressive = AppMotionSpecs.forStyle(MotionStyle.EXPRESSIVE)
        val standard = AppMotionSpecs.forStyle(MotionStyle.STANDARD)
        val reduced = AppMotionSpecs.forStyle(MotionStyle.REDUCED)

        assertTrue(expressive.pressScaleTarget < standard.pressScaleTarget)
        assertEquals(1f, reduced.pressScaleTarget, 0.0001f)

        for (theme in TerminalTheme.entries) {
            val palette = terminalPaletteFor(theme)
            assertNotEquals(palette.background, palette.foreground)
        }
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val map = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = map.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (map[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            defValues
        override fun getInt(key: String?, defValue: Int): Int =
            (map[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long =
            (map[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float =
            (map[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            (map[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(
            listener: SharedPreferences.OnSharedPreferenceChangeListener?
        ) = Unit

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = this
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = null
            }
            override fun clear(): SharedPreferences.Editor = apply {
                clearAll = true
            }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) map.clear()
                pending.forEach { (k, v) ->
                    if (v == null) map.remove(k) else map[k] = v
                }
            }
        }
    }
}
