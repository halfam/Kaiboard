package com.randomkey.core.engine

import com.randomkey.core.model.KeyAction
import com.randomkey.core.model.KeyOutput
import com.randomkey.core.model.KeyboardConfig
import com.randomkey.core.model.KeyboardKey
import com.randomkey.core.model.KeyboardLayout
import com.randomkey.core.model.KeyboardMode
import com.randomkey.core.model.KeyboardRow
import com.randomkey.core.model.KeyboardTheme
import com.randomkey.core.model.ShiftState
import com.randomkey.core.model.ShufflePattern
import com.randomkey.core.shuffle.FisherYatesKeyShuffler
import com.randomkey.core.shuffle.KeyShuffler

class RandomKeyboardEngine(
    private val shuffler: KeyShuffler = FisherYatesKeyShuffler(),
    private val includeGlobeKey: Boolean = false,
    initialConfig: KeyboardConfig = KeyboardConfig()
) {
    constructor(includeGlobeKey: Boolean) : this(
        shuffler = FisherYatesKeyShuffler(),
        includeGlobeKey = includeGlobeKey,
        initialConfig = KeyboardConfig()
    )

    var config: KeyboardConfig = initialConfig
        private set

    /**
     * Active when typing in a sensitive input field (password, PIN, incognito/no-personalized-learning)
     * or when explicitly toggled by the user. Forces CSPRNG full randomization on every open and
     * suppresses per-letter color identifiers without overwriting the user's saved preferences.
     */
    var isSecureSession: Boolean = false
        private set

    private var activeLetters: List<String> = Keysets.LETTERS
    private var activeDigits: List<String> = Keysets.DIGITS
    private var activePrimarySymbols: List<String> = Keysets.PRIMARY_SYMBOLS
    private var activeExtraSymbols: List<String> = Keysets.EXTRA_SYMBOLS
    private var activeEmojis: List<String> = Keysets.EMOJIS

    private var mode: KeyboardMode = KeyboardMode.LETTERS
    private var shiftState: ShiftState = ShiftState.OFF

    var currentLayout: KeyboardLayout = buildLayout()
        private set

    init {
        applyPatternTransform()
        currentLayout = buildLayout()
    }

    /**
     * Updates engine configuration (auto-shuffle behavior, pattern, theme).
     * If the pattern changes, the layout is immediately regenerated using the new pattern.
     */
    fun updateConfig(newConfig: KeyboardConfig): KeyboardLayout {
        val patternChanged = newConfig.pattern != config.pattern
        val enabledChanged = newConfig.randomizationEnabled != config.randomizationEnabled
        val colorsChanged = newConfig.keyColors != config.keyColors
        config = newConfig
        if (patternChanged || enabledChanged) {
            applyPatternTransform()
        }
        if (patternChanged || enabledChanged || colorsChanged) {
            currentLayout = buildLayout()
        }
        return currentLayout
    }

    fun setRandomizationEnabled(enabled: Boolean): KeyboardLayout {
        return updateConfig(config.copy(randomizationEnabled = enabled))
    }

    fun setShowNumberRow(enabled: Boolean): KeyboardLayout {
        config = config.copy(showNumberRow = enabled)
        currentLayout = buildLayout()
        return currentLayout
    }

    fun setKeyColor(character: String, argb: Long): KeyboardLayout {
        val normalized = character.lowercase()
        val updated = config.keyColors.toMutableMap().apply {
            put(normalized, argb)
        }
        return updateConfig(config.copy(keyColors = updated))
    }

    fun clearKeyColor(character: String): KeyboardLayout {
        val normalized = character.lowercase()
        val updated = config.keyColors.toMutableMap().apply {
            remove(normalized)
        }
        return updateConfig(config.copy(keyColors = updated))
    }

    fun clearAllKeyColors(): KeyboardLayout {
        return updateConfig(config.copy(keyColors = emptyMap()))
    }

    fun setAutoShuffleOnOpen(enabled: Boolean): KeyboardConfig {
        config = config.copy(autoShuffleOnOpen = enabled)
        return config
    }

    fun setPattern(pattern: ShufflePattern): KeyboardLayout {
        return updateConfig(config.copy(pattern = pattern))
    }

    fun cyclePattern(): KeyboardLayout {
        return setPattern(config.pattern.next())
    }

    fun setTheme(theme: KeyboardTheme): KeyboardConfig {
        config = config.copy(theme = theme)
        return config
    }

    fun cycleTheme(): KeyboardConfig {
        return setTheme(config.theme.next())
    }

    /**
     * Called whenever the system keyboard opens.
     * In a sensitive field ([isSensitiveField] = true), activates [isSecureSession], forces a fresh
     * full-random CSPRNG shuffle, and suppresses per-letter color identifiers.
     * In normal fields, respects [KeyboardConfig.randomizationEnabled] and [KeyboardConfig.autoShuffleOnOpen].
     */
    fun onKeyboardOpened(isSensitiveField: Boolean): KeyboardLayout {
        val wasSecure = isSecureSession
        isSecureSession = isSensitiveField

        if (isSecureSession) {
            applyFullRandomTransform()
        } else if (wasSecure || (config.randomizationEnabled && config.autoShuffleOnOpen)) {
            applyPatternTransform()
        }

        mode = KeyboardMode.LETTERS
        shiftState = ShiftState.OFF
        currentLayout = buildLayout()
        return currentLayout
    }

    fun onKeyboardOpened(): KeyboardLayout = onKeyboardOpened(isSensitiveField = false)

    fun setManualSecureSession(enabled: Boolean): KeyboardLayout {
        isSecureSession = enabled
        if (isSecureSession) {
            applyFullRandomTransform()
        } else {
            applyPatternTransform()
        }
        currentLayout = buildLayout()
        return currentLayout
    }

    /**
     * Explicitly shuffles/re-applies the active pattern on user demand regardless of
     * [KeyboardConfig.autoShuffleOnOpen]. In [isSecureSession], always performs a full CSPRNG shuffle.
     */
    fun shuffleNow(): KeyboardLayout {
        if (isSecureSession) {
            applyFullRandomTransform()
            currentLayout = buildLayout()
            return currentLayout
        }
        val nextPattern = if (config.pattern == ShufflePattern.STANDARD_QWERTY) {
            ShufflePattern.FULL_RANDOM
        } else {
            config.pattern
        }
        config = config.copy(
            randomizationEnabled = true,
            pattern = nextPattern
        )
        applyPatternTransform()
        currentLayout = buildLayout()
        return currentLayout
    }

    fun onKeyPressed(action: KeyAction): KeyOutput {
        return when (action) {
            is KeyAction.Character -> {
                val output = KeyOutput.CommitText(action.value)
                if (mode == KeyboardMode.LETTERS && shiftState == ShiftState.ONCE) {
                    shiftState = ShiftState.OFF
                    currentLayout = buildLayout()
                }
                output
            }

            KeyAction.Backspace -> KeyOutput.DeleteBackward
            KeyAction.Space -> KeyOutput.CommitText(" ")
            KeyAction.Enter -> KeyOutput.PerformEnter
            KeyAction.NextKeyboard -> KeyOutput.SwitchSystemKeyboard

            KeyAction.Shift -> {
                shiftState = when (shiftState) {
                    ShiftState.OFF -> ShiftState.ONCE
                    ShiftState.ONCE -> ShiftState.CAPS_LOCK
                    ShiftState.CAPS_LOCK -> ShiftState.OFF
                }
                currentLayout = buildLayout()
                KeyOutput.LayoutChanged
            }

            is KeyAction.SwitchMode -> {
                mode = action.target
                shiftState = ShiftState.OFF
                currentLayout = buildLayout()
                KeyOutput.LayoutChanged
            }
        }
    }

    private fun applyFullRandomTransform() {
        activeLetters = shuffler.shuffle(Keysets.LETTERS)
        activeDigits = shuffler.shuffle(Keysets.DIGITS)
        activePrimarySymbols = shuffler.shuffle(Keysets.PRIMARY_SYMBOLS)
        activeExtraSymbols = shuffler.shuffle(Keysets.EXTRA_SYMBOLS)
        activeEmojis = shuffler.shuffle(Keysets.EMOJIS)
    }

    private fun applyPatternTransform() {
        if (isSecureSession) {
            applyFullRandomTransform()
            return
        }
        if (!config.randomizationEnabled) {
            activeLetters = Keysets.LETTERS
            activeDigits = Keysets.DIGITS
            activePrimarySymbols = Keysets.PRIMARY_SYMBOLS
            activeExtraSymbols = Keysets.EXTRA_SYMBOLS
            activeEmojis = Keysets.EMOJIS
            return
        }

        when (config.pattern) {
            ShufflePattern.STANDARD_QWERTY -> {
                activeLetters = Keysets.LETTERS
                activeDigits = Keysets.DIGITS
                activePrimarySymbols = Keysets.PRIMARY_SYMBOLS
                activeExtraSymbols = Keysets.EXTRA_SYMBOLS
                activeEmojis = Keysets.EMOJIS
            }

            ShufflePattern.FULL_RANDOM -> applyFullRandomTransform()

            ShufflePattern.WITHIN_ROWS -> {
                activeLetters = shuffleChunks(Keysets.LETTERS, listOf(10, 10, 7))
                activeDigits = shuffler.shuffle(Keysets.DIGITS)
                activePrimarySymbols = shuffleChunks(Keysets.PRIMARY_SYMBOLS, listOf(10, 7))
                activeExtraSymbols = shuffleChunks(Keysets.EXTRA_SYMBOLS, listOf(10, 10, 7))
                activeEmojis = shuffleChunks(Keysets.EMOJIS, listOf(8, 8, 6))
            }

            ShufflePattern.VOWELS_ONLY -> {
                activeLetters = shuffleVowelsOnly(Keysets.LETTERS)
                activeDigits = shuffler.shuffle(Keysets.DIGITS)
                activePrimarySymbols = shuffler.shuffle(Keysets.PRIMARY_SYMBOLS)
                activeExtraSymbols = shuffler.shuffle(Keysets.EXTRA_SYMBOLS)
                activeEmojis = shuffler.shuffle(Keysets.EMOJIS)
            }

            ShufflePattern.MIRRORED -> {
                activeLetters = mirrorChunks(Keysets.LETTERS, listOf(10, 10, 7))
                activeDigits = Keysets.DIGITS.reversed()
                activePrimarySymbols = mirrorChunks(Keysets.PRIMARY_SYMBOLS, listOf(10, 7))
                activeExtraSymbols = mirrorChunks(Keysets.EXTRA_SYMBOLS, listOf(10, 10, 7))
                activeEmojis = mirrorChunks(Keysets.EMOJIS, listOf(8, 8, 6))
            }
        }
    }

    private fun shuffleChunks(items: List<String>, rowSizes: List<Int>): List<String> {
        val result = ArrayList<String>(items.size)
        var offset = 0
        for (size in rowSizes) {
            result.addAll(shuffler.shuffle(items.subList(offset, offset + size)))
            offset += size
        }
        return result
    }

    private fun mirrorChunks(items: List<String>, rowSizes: List<Int>): List<String> {
        val result = ArrayList<String>(items.size)
        var offset = 0
        for (size in rowSizes) {
            result.addAll(items.subList(offset, offset + size).reversed())
            offset += size
        }
        return result
    }

    private fun shuffleVowelsOnly(letters: List<String>): List<String> {
        val vowelIndices = letters.indices.filter { letters[it] in VOWELS }
        val shuffledVowels = shuffler.shuffle(vowelIndices.map { letters[it] })
        val result = letters.toMutableList()
        vowelIndices.forEachIndexed { idx, letterPosition ->
            result[letterPosition] = shuffledVowels[idx]
        }
        return result
    }

    private fun buildLayout(): KeyboardLayout {
        val rows = when (mode) {
            KeyboardMode.LETTERS -> buildLettersRows()
            KeyboardMode.NUMBERS_SYMBOLS -> buildNumbersSymbolsRows()
            KeyboardMode.EXTRA_SYMBOLS -> buildExtraSymbolsRows()
            KeyboardMode.EMOJIS -> buildEmojiRows()
        }
        return KeyboardLayout(
            mode = mode,
            shiftState = shiftState,
            rows = rows
        )
    }

    private fun buildLettersRows(): List<KeyboardRow> {
        val isUpper = shiftState != ShiftState.OFF
        val displayed = activeLetters.map { if (isUpper) it.uppercase() else it }

        val row1 = displayed.subList(0, 10).mapIndexed { index, ch ->
            charKey(id = "letter_r1_$index", value = ch)
        }
        val row2 = displayed.subList(10, 20).mapIndexed { index, ch ->
            charKey(id = "letter_r2_$index", value = ch)
        }
        val row3Letters = displayed.subList(20, 27).mapIndexed { index, ch ->
            charKey(id = "letter_r3_$index", value = ch)
        }

        val shiftLabel = when (shiftState) {
            ShiftState.OFF -> "⇧"
            ShiftState.ONCE -> "⇧"
            ShiftState.CAPS_LOCK -> "⇪"
        }
        val shiftDescription = when (shiftState) {
            ShiftState.OFF -> "Shift, off"
            ShiftState.ONCE -> "Shift, active for next letter"
            ShiftState.CAPS_LOCK -> "Caps lock, active"
        }
        val shiftKey = KeyboardKey(
            id = "ctrl_shift",
            label = shiftLabel,
            action = KeyAction.Shift,
            weight = 1.5f,
            isControl = true,
            isActive = shiftState != ShiftState.OFF,
            contentDescription = shiftDescription
        )

        return buildList {
            if (config.showNumberRow) {
                val numberRow = activeDigits.mapIndexed { index, digit ->
                    charKey(id = "letter_num_$index", value = digit)
                }
                add(KeyboardRow(numberRow))
            }
            add(KeyboardRow(row1))
            add(KeyboardRow(row2))
            add(KeyboardRow(listOf(shiftKey) + row3Letters + listOf(backspaceKey())))
            add(
                buildBottomControlRow(
                    modeLabel = "123",
                    modeTarget = KeyboardMode.NUMBERS_SYMBOLS
                )
            )
        }
    }

    private fun buildNumbersSymbolsRows(): List<KeyboardRow> {
        val row1 = activeDigits.mapIndexed { index, digit ->
            charKey(id = "digit_r1_$index", value = digit)
        }
        val row2 = activePrimarySymbols.subList(0, 10).mapIndexed { index, sym ->
            charKey(id = "sym_r2_$index", value = sym)
        }
        val row3Symbols = activePrimarySymbols.subList(10, 17).mapIndexed { index, sym ->
            charKey(id = "sym_r3_$index", value = sym)
        }

        val extraToggle = KeyboardKey(
            id = "ctrl_extra_symbols",
            label = "#+=",
            action = KeyAction.SwitchMode(KeyboardMode.EXTRA_SYMBOLS),
            weight = 1.5f,
            isControl = true,
            contentDescription = "More symbols"
        )

        return listOf(
            KeyboardRow(row1),
            KeyboardRow(row2),
            KeyboardRow(listOf(extraToggle) + row3Symbols + listOf(backspaceKey())),
            buildBottomControlRow(
                modeLabel = "ABC",
                modeTarget = KeyboardMode.LETTERS
            )
        )
    }

    private fun buildExtraSymbolsRows(): List<KeyboardRow> {
        val row1 = activeExtraSymbols.subList(0, 10).mapIndexed { index, sym ->
            charKey(id = "xsym_r1_$index", value = sym)
        }
        val row2 = activeExtraSymbols.subList(10, 20).mapIndexed { index, sym ->
            charKey(id = "xsym_r2_$index", value = sym)
        }
        val row3Symbols = activeExtraSymbols.subList(20, 27).mapIndexed { index, sym ->
            charKey(id = "xsym_r3_$index", value = sym)
        }

        val numbersToggle = KeyboardKey(
            id = "ctrl_numbers_symbols",
            label = "123",
            action = KeyAction.SwitchMode(KeyboardMode.NUMBERS_SYMBOLS),
            weight = 1.5f,
            isControl = true,
            contentDescription = "Numbers and symbols"
        )

        return listOf(
            KeyboardRow(row1),
            KeyboardRow(row2),
            KeyboardRow(listOf(numbersToggle) + row3Symbols + listOf(backspaceKey())),
            buildBottomControlRow(
                modeLabel = "ABC",
                modeTarget = KeyboardMode.LETTERS
            )
        )
    }

    private fun buildEmojiRows(): List<KeyboardRow> {
        val row1 = activeEmojis.subList(0, 8).mapIndexed { index, emoji ->
            charKey(id = "emoji_r1_$index", value = emoji)
        }
        val row2 = activeEmojis.subList(8, 16).mapIndexed { index, emoji ->
            charKey(id = "emoji_r2_$index", value = emoji)
        }
        val row3Emojis = activeEmojis.subList(16, 22).mapIndexed { index, emoji ->
            charKey(id = "emoji_r3_$index", value = emoji)
        }

        val numbersToggle = KeyboardKey(
            id = "ctrl_numbers_from_emoji",
            label = "123",
            action = KeyAction.SwitchMode(KeyboardMode.NUMBERS_SYMBOLS),
            weight = 1.4f,
            isControl = true,
            contentDescription = "Numbers and symbols"
        )

        return listOf(
            KeyboardRow(row1),
            KeyboardRow(row2),
            KeyboardRow(listOf(numbersToggle) + row3Emojis + listOf(backspaceKey())),
            buildBottomControlRow(
                modeLabel = "ABC",
                modeTarget = KeyboardMode.LETTERS
            )
        )
    }

    private fun buildBottomControlRow(
        modeLabel: String,
        modeTarget: KeyboardMode
    ): KeyboardRow {
        val isEmojiMode = mode == KeyboardMode.EMOJIS
        val emojiTarget = if (isEmojiMode) KeyboardMode.LETTERS else KeyboardMode.EMOJIS
        val modeDescription = when (modeTarget) {
            KeyboardMode.LETTERS -> "Letters"
            KeyboardMode.NUMBERS_SYMBOLS -> "Numbers and symbols"
            KeyboardMode.EXTRA_SYMBOLS -> "More symbols"
            KeyboardMode.EMOJIS -> "Emojis"
        }
        val keys = buildList {
            add(
                KeyboardKey(
                    id = "ctrl_mode",
                    label = modeLabel,
                    action = KeyAction.SwitchMode(modeTarget),
                    weight = 1.5f,
                    isControl = true,
                    contentDescription = "Switch to $modeDescription"
                )
            )
            add(
                KeyboardKey(
                    id = "ctrl_emoji",
                    label = "😀",
                    action = KeyAction.SwitchMode(emojiTarget),
                    weight = 1.2f,
                    isControl = true,
                    isActive = isEmojiMode,
                    contentDescription = if (isEmojiMode) "Return to letters" else "Emojis"
                )
            )
            if (includeGlobeKey) {
                add(
                    KeyboardKey(
                        id = "ctrl_globe",
                        label = "🌐",
                        action = KeyAction.NextKeyboard,
                        weight = 1.1f,
                        isControl = true,
                        contentDescription = "Next keyboard"
                    )
                )
            }
            add(
                KeyboardKey(
                    id = "ctrl_space",
                    label = "space",
                    action = KeyAction.Space,
                    weight = if (includeGlobeKey) 3.8f else 4.8f,
                    isControl = true,
                    contentDescription = "Space"
                )
            )
            add(
                KeyboardKey(
                    id = "ctrl_enter",
                    label = "↵",
                    action = KeyAction.Enter,
                    weight = 1.8f,
                    isControl = true,
                    contentDescription = "Enter"
                )
            )
        }
        return KeyboardRow(keys)
    }

    private fun charKey(id: String, value: String): KeyboardKey {
        val customColor = if (isSecureSession) null else config.keyColors[value.lowercase()]
        val isUpper = mode == KeyboardMode.LETTERS && shiftState != ShiftState.OFF
        val description = if (isUpper) {
            "Capital $value"
        } else {
            value
        }
        val secondary = Keysets.SECONDARY_CHARS[value.lowercase()]
            ?.map { if (isUpper) it.uppercase() else it }
            .orEmpty()
        return KeyboardKey(
            id = id,
            label = value,
            action = KeyAction.Character(value),
            weight = 1f,
            isControl = false,
            customBackgroundArgb = customColor,
            contentDescription = description,
            secondaryLabels = secondary
        )
    }

    private fun backspaceKey(): KeyboardKey {
        return KeyboardKey(
            id = "ctrl_backspace",
            label = "⌫",
            action = KeyAction.Backspace,
            weight = 1.5f,
            isControl = true,
            contentDescription = "Backspace"
        )
    }

    companion object {
        private val VOWELS = setOf("a", "e", "i", "o", "u")
    }
}
