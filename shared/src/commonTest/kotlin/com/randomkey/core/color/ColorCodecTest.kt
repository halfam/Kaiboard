package com.randomkey.core.color

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ColorCodecTest {

    @Test
    fun rgbaRoundTripWorksAccurately() {
        val color = 0xCC3B82F6L
        val rgba = ColorCodec.argbToRgba(color)
        assertEquals(RgbaColor(a = 0xCC, r = 0x3B, g = 0x82, b = 0xF6), rgba)
        assertEquals(color, ColorCodec.rgbaToArgb(rgba))
    }

    @Test
    fun hslRoundTripPreservesPrimaryAndCustomColors() {
        val samples = listOf(
            0xFFFF0000L,
            0xFF00FF00L,
            0xFF0000FFL,
            0xFF3B82F6L,
            0xFFF97316L,
            0x8010B981L
        )
        for (expected in samples) {
            val hsl = ColorCodec.argbToHsl(expected)
            val actual = ColorCodec.hslToArgb(hsl)
            val eRgba = ColorCodec.argbToRgba(expected)
            val aRgba = ColorCodec.argbToRgba(actual)
            assertEquals(eRgba.a, aRgba.a)
            assertTrue(kotlin.math.abs(eRgba.r - aRgba.r) <= 1)
            assertTrue(kotlin.math.abs(eRgba.g - aRgba.g) <= 1)
            assertTrue(kotlin.math.abs(eRgba.b - aRgba.b) <= 1)
        }
    }

    @Test
    fun parseColorSupportsHexRgbArgbRgbaAndHsl() {
        assertEquals(0xFFFF0000L, ColorCodec.parseColor("#F00"))
        assertEquals(0xFF3B82F6L, ColorCodec.parseColor("#3B82F6"))
        assertEquals(0x803B82F6L, ColorCodec.parseColor("#803B82F6"))
        assertEquals(0xFF3B82F6L, ColorCodec.parseColor("rgb(59, 130, 246)"))
        assertEquals(0x803B82F6L, ColorCodec.parseColor("argb(128, 59, 130, 246)"))
        assertEquals(0x803B82F6L, ColorCodec.parseColor("rgba(59, 130, 246, 128)"))
        assertEquals(0xFFFF0000L, ColorCodec.parseColor("hsl(0, 100%, 50%)"))
        assertNull(ColorCodec.parseColor("not-a-color"))
        assertNull(ColorCodec.parseColor("rgb(300, 0, 0)"))
    }

    @Test
    fun contrastingTextChoosesDarkOnBrightAndLightOnDark() {
        assertEquals(0xFF111318L, ColorCodec.contrastingTextArgb(0xFFFACC15L)) // Bright yellow -> dark text
        assertEquals(0xFFFFFFFFL, ColorCodec.contrastingTextArgb(0xFF1D4ED8L)) // Deep blue -> white text
    }

    @Test
    fun serializeAndDeserializeKeyColorsRoundTrip() {
        val original = mapOf(
            "a" to 0xFFEF4444L,
            "ñ" to 0xCC06B6D4L,
            "z" to 0xFF22C55EL
        )
        val encoded = ColorCodec.serializeKeyColors(original)
        val decoded = ColorCodec.deserializeKeyColors(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun extendedPaletteHasAtLeast36DistinctColors() {
        assertEquals(36, ColorCodec.EXTENDED_PALETTE.size)
        assertEquals(36, ColorCodec.EXTENDED_PALETTE.toSet().size)
    }
}
