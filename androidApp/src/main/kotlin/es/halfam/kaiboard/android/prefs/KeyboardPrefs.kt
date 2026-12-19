package es.halfam.kaiboard.android.prefs

import android.content.Context
import com.randomkey.core.color.ColorCodec
import com.randomkey.core.model.KeyboardConfig
import com.randomkey.core.model.KeyboardTheme
import com.randomkey.core.model.ShufflePattern

class KeyboardPrefs(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): KeyboardConfig {
        val randomizationEnabled = prefs.getBoolean(KEY_RANDOMIZATION_ENABLED, true)
        val autoShuffle = prefs.getBoolean(KEY_AUTO_SHUFFLE, true)
        val patternName = prefs.getString(KEY_PATTERN, ShufflePattern.FULL_RANDOM.name)
        val themeName = prefs.getString(KEY_THEME, KeyboardTheme.MIDNIGHT.name)
        val rawKeyColors = prefs.getString(KEY_CUSTOM_COLORS, "")
        val highContrast = prefs.getBoolean(KEY_HIGH_CONTRAST, false)
        val largeText = prefs.getBoolean(KEY_LARGE_TEXT, false)
        val hapticFeedback = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true)
        val showNumberRow = prefs.getBoolean(KEY_SHOW_NUMBER_ROW, false)

        val pattern = ShufflePattern.entries.firstOrNull { it.name == patternName }
            ?: ShufflePattern.FULL_RANDOM
        val theme = KeyboardTheme.entries.firstOrNull { it.name == themeName }
            ?: KeyboardTheme.MIDNIGHT
        val keyColors = ColorCodec.deserializeKeyColors(rawKeyColors)

        return KeyboardConfig(
            randomizationEnabled = randomizationEnabled,
            autoShuffleOnOpen = autoShuffle,
            pattern = pattern,
            theme = theme,
            keyColors = keyColors,
            highContrast = highContrast,
            largeText = largeText,
            hapticFeedbackEnabled = hapticFeedback,
            showNumberRow = showNumberRow
        )
    }

    fun save(config: KeyboardConfig) {
        prefs.edit()
            .putBoolean(KEY_RANDOMIZATION_ENABLED, config.randomizationEnabled)
            .putBoolean(KEY_AUTO_SHUFFLE, config.autoShuffleOnOpen)
            .putString(KEY_PATTERN, config.pattern.name)
            .putString(KEY_THEME, config.theme.name)
            .putString(KEY_CUSTOM_COLORS, ColorCodec.serializeKeyColors(config.keyColors))
            .putBoolean(KEY_HIGH_CONTRAST, config.highContrast)
            .putBoolean(KEY_LARGE_TEXT, config.largeText)
            .putBoolean(KEY_HAPTIC_FEEDBACK, config.hapticFeedbackEnabled)
            .putBoolean(KEY_SHOW_NUMBER_ROW, config.showNumberRow)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "randomkey_prefs"
        private const val KEY_RANDOMIZATION_ENABLED = "randomization_enabled"
        private const val KEY_AUTO_SHUFFLE = "auto_shuffle_on_open"
        private const val KEY_PATTERN = "shuffle_pattern"
        private const val KEY_THEME = "keyboard_theme"
        private const val KEY_CUSTOM_COLORS = "custom_key_colors"
        private const val KEY_HIGH_CONTRAST = "high_contrast"
        private const val KEY_LARGE_TEXT = "large_text"
        private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
        private const val KEY_SHOW_NUMBER_ROW = "show_number_row"
    }
}
