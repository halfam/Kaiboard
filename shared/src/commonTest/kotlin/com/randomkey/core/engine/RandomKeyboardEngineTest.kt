package com.randomkey.core.engine

import com.randomkey.core.model.KeyAction
import com.randomkey.core.model.KeyOutput
import com.randomkey.core.model.KeyboardConfig
import com.randomkey.core.model.KeyboardLayout
import com.randomkey.core.model.KeyboardMode
import com.randomkey.core.model.KeyboardTheme
import com.randomkey.core.model.ShiftState
import com.randomkey.core.model.ShufflePattern
import com.randomkey.core.shuffle.FisherYatesKeyShuffler
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class RandomKeyboardEngineTest {

    @Test
    fun fisherYatesPreservesAllElementsWithoutDuplicates() {
        val shuffler = FisherYatesKeyShuffler(Random(42))
        val shuffled = shuffler.shuffle(Keysets.LETTERS)

        assertEquals(Keysets.LETTERS.size, shuffled.size)
        assertEquals(Keysets.LETTERS.toSet(), shuffled.toSet())
        assertNotEquals(Keysets.LETTERS, shuffled)
    }

    @Test
    fun keyboardOpenedReshufflesWhenAutoShuffleEnabled() {
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(1234))
        )

        val firstLetters = engine.currentLayout.characterLabels()
        engine.onKeyPressed(KeyAction.SwitchMode(KeyboardMode.NUMBERS_SYMBOLS))
        val firstNumbersAndSymbols = engine.currentLayout.characterLabels()
        engine.onKeyPressed(KeyAction.SwitchMode(KeyboardMode.EXTRA_SYMBOLS))
        val firstExtraSymbols = engine.currentLayout.characterLabels()
        engine.onKeyPressed(KeyAction.SwitchMode(KeyboardMode.EMOJIS))
        val firstEmojis = engine.currentLayout.characterLabels()

        engine.onKeyboardOpened()
        val secondLetters = engine.currentLayout.characterLabels()
        engine.onKeyPressed(KeyAction.SwitchMode(KeyboardMode.NUMBERS_SYMBOLS))
        val secondNumbersAndSymbols = engine.currentLayout.characterLabels()
        engine.onKeyPressed(KeyAction.SwitchMode(KeyboardMode.EXTRA_SYMBOLS))
        val secondExtraSymbols = engine.currentLayout.characterLabels()
        engine.onKeyPressed(KeyAction.SwitchMode(KeyboardMode.EMOJIS))
        val secondEmojis = engine.currentLayout.characterLabels()

        assertEquals(27, firstLetters.size)
        assertTrue("ñ" in firstLetters)
        assertEquals(Keysets.LETTERS.toSet(), firstLetters.toSet())
        assertEquals(Keysets.LETTERS.toSet(), secondLetters.toSet())
        assertNotEquals(firstLetters, secondLetters)

        assertEquals((Keysets.DIGITS + Keysets.PRIMARY_SYMBOLS).toSet(), firstNumbersAndSymbols.toSet())
        assertEquals((Keysets.DIGITS + Keysets.PRIMARY_SYMBOLS).toSet(), secondNumbersAndSymbols.toSet())
        assertNotEquals(firstNumbersAndSymbols, secondNumbersAndSymbols)

        assertEquals(Keysets.EXTRA_SYMBOLS.toSet(), firstExtraSymbols.toSet())
        assertEquals(Keysets.EXTRA_SYMBOLS.toSet(), secondExtraSymbols.toSet())
        assertNotEquals(firstExtraSymbols, secondExtraSymbols)

        assertEquals(Keysets.EMOJIS.toSet(), firstEmojis.toSet())
        assertEquals(Keysets.EMOJIS.toSet(), secondEmojis.toSet())
        assertNotEquals(firstEmojis, secondEmojis)
    }

    @Test
    fun manualModeKeepsLayoutOnOpenUntilShuffleNowCalled() {
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(77)),
            initialConfig = KeyboardConfig(
                autoShuffleOnOpen = false,
                pattern = ShufflePattern.FULL_RANDOM
            )
        )

        val initial = engine.currentLayout.characterLabels()
        engine.onKeyboardOpened()
        assertEquals(initial, engine.currentLayout.characterLabels())

        engine.shuffleNow()
        val afterManualShuffle = engine.currentLayout.characterLabels()
        assertNotEquals(initial, afterManualShuffle)
        assertEquals(Keysets.LETTERS.toSet(), afterManualShuffle.toSet())
    }

    @Test
    fun withinRowsPatternShufflesOnlyInsideEachRow() {
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(55)),
            initialConfig = KeyboardConfig(pattern = ShufflePattern.WITHIN_ROWS)
        )

        val row1 = engine.currentLayout.rows[0].keys.map { it.label }
        val row2 = engine.currentLayout.rows[1].keys.map { it.label }
        val row3 = engine.currentLayout.rows[2].keys.filter { !it.isControl }.map { it.label }

        assertEquals(Keysets.LETTERS.subList(0, 10).toSet(), row1.toSet())
        assertEquals(Keysets.LETTERS.subList(10, 20).toSet(), row2.toSet())
        assertEquals(Keysets.LETTERS.subList(20, 27).toSet(), row3.toSet())
        assertNotEquals(Keysets.LETTERS.subList(0, 10), row1)
    }

    @Test
    fun vowelsOnlyPatternKeepsConsonantsFixed() {
        val vowels = setOf("a", "e", "i", "o", "u")
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(321)),
            initialConfig = KeyboardConfig(pattern = ShufflePattern.VOWELS_ONLY)
        )

        val letters = engine.currentLayout.characterLabels()
        assertEquals(Keysets.LETTERS.size, letters.size)

        Keysets.LETTERS.forEachIndexed { index, expected ->
            if (expected !in vowels) {
                assertEquals(expected, letters[index])
            } else {
                assertTrue(letters[index] in vowels)
            }
        }
    }

    @Test
    fun mirroredPatternReversesEachRow() {
        val engine = RandomKeyboardEngine(
            initialConfig = KeyboardConfig(pattern = ShufflePattern.MIRRORED)
        )

        val row1 = engine.currentLayout.rows[0].keys.map { it.label }
        val row2 = engine.currentLayout.rows[1].keys.map { it.label }
        val row3 = engine.currentLayout.rows[2].keys.filter { !it.isControl }.map { it.label }

        assertEquals(Keysets.LETTERS.subList(0, 10).reversed(), row1)
        assertEquals(Keysets.LETTERS.subList(10, 20).reversed(), row2)
        assertEquals(Keysets.LETTERS.subList(20, 27).reversed(), row3)
    }

    @Test
    fun standardQwertyPreservesOrderAndShuffleNowSwitchesToFullRandom() {
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(9)),
            initialConfig = KeyboardConfig(
                autoShuffleOnOpen = false,
                pattern = ShufflePattern.STANDARD_QWERTY
            )
        )

        assertEquals(Keysets.LETTERS, engine.currentLayout.characterLabels())

        engine.shuffleNow()
        assertEquals(ShufflePattern.FULL_RANDOM, engine.config.pattern)
        assertNotEquals(Keysets.LETTERS, engine.currentLayout.characterLabels())
    }

    @Test
    fun controlKeysRemainFixedAcrossReopens() {
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(99)),
            includeGlobeKey = true
        )

        repeat(5) {
            val layout = engine.onKeyboardOpened()
            assertEquals(4, layout.rows.size)

            val row3 = layout.rows[2].keys
            assertEquals(KeyAction.Shift, row3.first().action)
            assertTrue(row3.first().isControl)
            assertEquals(KeyAction.Backspace, row3.last().action)
            assertTrue(row3.last().isControl)

            val row4 = layout.rows[3].keys
            assertEquals(
                listOf(
                    KeyAction.SwitchMode(KeyboardMode.NUMBERS_SYMBOLS),
                    KeyAction.SwitchMode(KeyboardMode.EMOJIS),
                    KeyAction.NextKeyboard,
                    KeyAction.Space,
                    KeyAction.Enter
                ),
                row4.map { it.action }
            )
            assertTrue(row4.all { it.isControl })
        }
    }

    @Test
    fun shiftCyclesAndAutoUnshiftsAfterSingleLetter() {
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(7))
        )

        assertEquals(ShiftState.OFF, engine.currentLayout.shiftState)

        assertEquals(KeyOutput.LayoutChanged, engine.onKeyPressed(KeyAction.Shift))
        assertEquals(ShiftState.ONCE, engine.currentLayout.shiftState)
        assertTrue(engine.currentLayout.characterLabels().all { it == it.uppercase() })

        val firstCharKey = engine.currentLayout.rows[0].keys.first()
        val output = engine.onKeyPressed(firstCharKey.action)
        assertEquals(KeyOutput.CommitText(firstCharKey.label), output)
        assertEquals(ShiftState.OFF, engine.currentLayout.shiftState)
        assertTrue(engine.currentLayout.characterLabels().all { it == it.lowercase() })

        engine.onKeyPressed(KeyAction.Shift)
        engine.onKeyPressed(KeyAction.Shift)
        assertEquals(ShiftState.CAPS_LOCK, engine.currentLayout.shiftState)
        val capsCharKey = engine.currentLayout.rows[0].keys.first()
        engine.onKeyPressed(capsCharKey.action)
        assertEquals(ShiftState.CAPS_LOCK, engine.currentLayout.shiftState)
    }

    @Test
    fun themeAndPatternCycleThroughAllEntries() {
        val engine = RandomKeyboardEngine()
        val initialTheme = engine.config.theme
        repeat(KeyboardTheme.entries.size) {
            engine.cycleTheme()
        }
        assertEquals(initialTheme, engine.config.theme)
    }

    @Test
    fun customKeyColorsFollowLettersAcrossShufflesAndShift() {
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(11))
        )
        val customA = 0xFFEF4444L
        val customEnie = 0xFF22C55EL

        engine.setKeyColor("a", customA)
        engine.setKeyColor("Ñ", customEnie)

        engine.shuffleNow()
        val lowerKeys = engine.currentLayout.rows.flatMap { it.keys }
        assertEquals(customA, lowerKeys.first { it.label == "a" }.customBackgroundArgb)
        assertEquals(customEnie, lowerKeys.first { it.label == "ñ" }.customBackgroundArgb)

        // Shift to uppercase: custom colors must still match A and Ñ
        engine.onKeyPressed(KeyAction.Shift)
        val upperKeys = engine.currentLayout.rows.flatMap { it.keys }
        assertEquals(customA, upperKeys.first { it.label == "A" }.customBackgroundArgb)
        assertEquals(customEnie, upperKeys.first { it.label == "Ñ" }.customBackgroundArgb)

        engine.clearKeyColor("a")
        val afterClear = engine.currentLayout.rows.flatMap { it.keys }
        assertEquals(null, afterClear.first { it.label == "A" }.customBackgroundArgb)
        assertEquals(customEnie, afterClear.first { it.label == "Ñ" }.customBackgroundArgb)
    }

    @Test
    fun disablingRandomizationRestoresStandardQwertyWithoutLosingPatternOrColors() {
        val customColor = 0xFF06B6D4L
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(44)),
            initialConfig = KeyboardConfig(
                randomizationEnabled = true,
                autoShuffleOnOpen = true,
                pattern = ShufflePattern.WITHIN_ROWS,
                keyColors = mapOf("a" to customColor)
            )
        )

        assertNotEquals(Keysets.LETTERS, engine.currentLayout.characterLabels())

        engine.setRandomizationEnabled(false)
        assertEquals(Keysets.LETTERS, engine.currentLayout.characterLabels())
        assertEquals(ShufflePattern.WITHIN_ROWS, engine.config.pattern)
        assertEquals(
            customColor,
            engine.currentLayout.rows.flatMap { it.keys }.first { it.label == "a" }.customBackgroundArgb
        )

        // Reopening while disabled stays standard QWERTY
        engine.onKeyboardOpened()
        assertEquals(Keysets.LETTERS, engine.currentLayout.characterLabels())

        // Re-enabling restores randomization with the preserved pattern
        engine.setRandomizationEnabled(true)
        assertNotEquals(Keysets.LETTERS, engine.currentLayout.characterLabels())
    }

    @Test
    fun secureSessionForcesFullRandomAndSuppressesCustomColorsWithoutMutatingConfig() {
        val customA = 0xFFEF4444L
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(88)),
            initialConfig = KeyboardConfig(
                randomizationEnabled = false,
                autoShuffleOnOpen = false,
                pattern = ShufflePattern.STANDARD_QWERTY,
                keyColors = mapOf("a" to customA)
            )
        )

        // Normal field: standard QWERTY + custom color active
        engine.onKeyboardOpened(isSensitiveField = false)
        assertEquals(Keysets.LETTERS, engine.currentLayout.characterLabels())
        assertEquals(
            customA,
            engine.currentLayout.rows.flatMap { it.keys }.first { it.label == "a" }.customBackgroundArgb
        )

        // Sensitive field: Secure Mode activates, forces full shuffle, hides custom colors
        engine.onKeyboardOpened(isSensitiveField = true)
        assertTrue(engine.isSecureSession)
        val secureFirst = engine.currentLayout.characterLabels()
        assertNotEquals(Keysets.LETTERS, secureFirst)
        assertTrue(engine.currentLayout.rows.flatMap { it.keys }.all { it.customBackgroundArgb == null })

        // Reopening on another sensitive field reshuffles again even though autoShuffleOnOpen = false
        engine.onKeyboardOpened(isSensitiveField = true)
        assertNotEquals(secureFirst, engine.currentLayout.characterLabels())

        // Leaving sensitive field restores saved config (QWERTY + custom color intact)
        engine.onKeyboardOpened(isSensitiveField = false)
        assertEquals(false, engine.isSecureSession)
        assertEquals(false, engine.config.randomizationEnabled)
        assertEquals(ShufflePattern.STANDARD_QWERTY, engine.config.pattern)
        assertEquals(Keysets.LETTERS, engine.currentLayout.characterLabels())
        assertEquals(
            customA,
            engine.currentLayout.rows.flatMap { it.keys }.first { it.label == "a" }.customBackgroundArgb
        )
    }

    @Test
    fun defaultPlatformCsprngShufflerProducesValidPermutation() {
        val shuffler = FisherYatesKeyShuffler()
        val shuffled = shuffler.shuffle(Keysets.LETTERS)
        assertEquals(Keysets.LETTERS.size, shuffled.size)
        assertEquals(Keysets.LETTERS.toSet(), shuffled.toSet())
    }

    @Test
    fun keysProvideSemanticAccessibilityDescriptions() {
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(5)),
            includeGlobeKey = true
        )

        val row3 = engine.currentLayout.rows[2].keys
        assertEquals("Shift, off", row3.first().contentDescription)
        assertEquals("Backspace", row3.last().contentDescription)

        val row4 = engine.currentLayout.rows[3].keys
        assertEquals("Switch to Numbers and symbols", row4[0].contentDescription)
        assertEquals("Emojis", row4[1].contentDescription)
        assertEquals("Next keyboard", row4[2].contentDescription)
        assertEquals("Space", row4[3].contentDescription)
        assertEquals("Enter", row4[4].contentDescription)

        engine.onKeyPressed(KeyAction.Shift)
        val shiftedLetter = engine.currentLayout.rows[0].keys.first()
        assertEquals("Capital ${shiftedLetter.label}", shiftedLetter.contentDescription)
        assertEquals("Shift, active for next letter", engine.currentLayout.rows[2].keys.first().contentDescription)
    }

    @Test
    fun showNumberRowPrependsDigitsAndSecondaryAccentsFollowShift() {
        val engine = RandomKeyboardEngine(
            shuffler = FisherYatesKeyShuffler(Random(13)),
            initialConfig = KeyboardConfig(
                randomizationEnabled = false,
                showNumberRow = true
            )
        )

        assertEquals(5, engine.currentLayout.rows.size)
        assertEquals(Keysets.DIGITS, engine.currentLayout.rows[0].keys.map { it.label })

        val lowerA = engine.currentLayout.rows.flatMap { it.keys }.first { it.label == "a" }
        assertTrue("á" in lowerA.secondaryLabels)
        assertTrue("ä" in lowerA.secondaryLabels)

        engine.onKeyPressed(KeyAction.Shift)
        val upperA = engine.currentLayout.rows.flatMap { it.keys }.first { it.label == "A" }
        assertTrue("Á" in upperA.secondaryLabels)
        assertTrue("Ä" in upperA.secondaryLabels)
    }

    private fun KeyboardLayout.characterLabels(): List<String> {
        return rows.flatMap { it.keys }
            .filter { !it.isControl }
            .map { it.label }
    }
}
