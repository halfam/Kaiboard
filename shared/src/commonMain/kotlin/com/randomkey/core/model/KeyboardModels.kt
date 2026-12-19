package com.randomkey.core.model

enum class KeyboardMode {
    LETTERS,
    NUMBERS_SYMBOLS,
    EXTRA_SYMBOLS,
    EMOJIS
}

enum class ShiftState {
    OFF,
    ONCE,
    CAPS_LOCK
}

enum class ShufflePattern(val displayName: String, val shortLabel: String) {
    FULL_RANDOM("Full Random", "Full"),
    WITHIN_ROWS("Within Rows", "Rows"),
    VOWELS_ONLY("Vowels Only", "Vowels"),
    MIRRORED("Mirrored", "Mirror"),
    STANDARD_QWERTY("Standard QWERTY", "QWERTY");

    fun next(): ShufflePattern {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

enum class KeyboardTheme(
    val displayName: String,
    val backgroundArgb: Long,
    val toolbarBackgroundArgb: Long,
    val keyBackgroundArgb: Long,
    val keyPressedArgb: Long,
    val controlBackgroundArgb: Long,
    val activeControlArgb: Long,
    val textArgb: Long,
    val controlTextArgb: Long
) {
    MIDNIGHT(
        displayName = "Midnight",
        backgroundArgb = 0xFF181A20,
        toolbarBackgroundArgb = 0xFF121419,
        keyBackgroundArgb = 0xFF2B2F3A,
        keyPressedArgb = 0xFF3F4556,
        controlBackgroundArgb = 0xFF20232C,
        activeControlArgb = 0xFF4F7CFF,
        textArgb = 0xFFF4F6FA,
        controlTextArgb = 0xFFD5DCE8
    ),
    LIGHT(
        displayName = "Light",
        backgroundArgb = 0xFFD8DCE4,
        toolbarBackgroundArgb = 0xFFCBD0DA,
        keyBackgroundArgb = 0xFFFFFFFF,
        keyPressedArgb = 0xFFE5E9F0,
        controlBackgroundArgb = 0xFFB8C0CE,
        activeControlArgb = 0xFF2563EB,
        textArgb = 0xFF181A20,
        controlTextArgb = 0xFF1E2430
    ),
    NEON_CYBER(
        displayName = "Neon",
        backgroundArgb = 0xFF0B0714,
        toolbarBackgroundArgb = 0xFF140B24,
        keyBackgroundArgb = 0xFF1D1135,
        keyPressedArgb = 0xFF341B61,
        controlBackgroundArgb = 0xFF2A1450,
        activeControlArgb = 0xFF00E5FF,
        textArgb = 0xFFF5E9FF,
        controlTextArgb = 0xFF7DF9FF
    ),
    FOREST(
        displayName = "Forest",
        backgroundArgb = 0xFF0F1C17,
        toolbarBackgroundArgb = 0xFF0A1410,
        keyBackgroundArgb = 0xFF1B3027,
        keyPressedArgb = 0xFF29493B,
        controlBackgroundArgb = 0xFF14241E,
        activeControlArgb = 0xFF22C55E,
        textArgb = 0xFFEAF7F0,
        controlTextArgb = 0xFFA7E3C0
    ),
    SUNSET(
        displayName = "Sunset",
        backgroundArgb = 0xFF1E1418,
        toolbarBackgroundArgb = 0xFF160E11,
        keyBackgroundArgb = 0xFF352129,
        keyPressedArgb = 0xFF4F313D,
        controlBackgroundArgb = 0xFF281920,
        activeControlArgb = 0xFFF97316,
        textArgb = 0xFFFFF1E6,
        controlTextArgb = 0xFFFDBA74
    );

    fun next(): KeyboardTheme {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }
}

data class KeyboardConfig(
    val randomizationEnabled: Boolean = true,
    val autoShuffleOnOpen: Boolean = true,
    val pattern: ShufflePattern = ShufflePattern.FULL_RANDOM,
    val theme: KeyboardTheme = KeyboardTheme.MIDNIGHT,
    val keyColors: Map<String, Long> = emptyMap(),
    val highContrast: Boolean = false,
    val largeText: Boolean = false,
    val hapticFeedbackEnabled: Boolean = true,
    val showNumberRow: Boolean = false
)

sealed interface KeyAction {
    data class Character(val value: String) : KeyAction
    data object Backspace : KeyAction
    data object Space : KeyAction
    data object Enter : KeyAction
    data object Shift : KeyAction
    data class SwitchMode(val target: KeyboardMode) : KeyAction
    data object NextKeyboard : KeyAction
}

sealed interface KeyOutput {
    data class CommitText(val text: String) : KeyOutput
    data object DeleteBackward : KeyOutput
    data object PerformEnter : KeyOutput
    data object SwitchSystemKeyboard : KeyOutput
    data object LayoutChanged : KeyOutput
}

data class KeyboardKey(
    val id: String,
    val label: String,
    val action: KeyAction,
    val weight: Float = 1f,
    val isControl: Boolean = false,
    val isActive: Boolean = false,
    val customBackgroundArgb: Long? = null,
    val contentDescription: String = label,
    val secondaryLabels: List<String> = emptyList()
)

data class KeyboardRow(
    val keys: List<KeyboardKey>
)

data class KeyboardLayout(
    val mode: KeyboardMode,
    val shiftState: ShiftState,
    val rows: List<KeyboardRow>
)
