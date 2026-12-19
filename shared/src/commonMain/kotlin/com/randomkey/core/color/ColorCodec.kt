package com.randomkey.core.color

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ColorFormat(val label: String) {
    HEX("HEX"),
    RGB("RGB"),
    ARGB("ARGB"),
    HSL("HSL")
}

data class RgbaColor(
    val a: Int,
    val r: Int,
    val g: Int,
    val b: Int
)

data class HslColor(
    val h: Float,
    val s: Float,
    val l: Float,
    val a: Int = 255
)

object ColorCodec {

    /**
     * Curated 36-color extended palette spanning the full hue spectrum plus neutrals.
     */
    val EXTENDED_PALETTE: List<Long> = listOf(
        // Reds & Corals
        0xFFEF4444, 0xFFDC2626, 0xFF991B1B, 0xFFF87171, 0xFFFB7185, 0xFFE11D48,
        // Oranges & Ambers
        0xFFF97316, 0xFFEA580C, 0xFFFB923C, 0xFFF59E0B, 0xFFD97706, 0xFFFACC15,
        // Limes & Greens
        0xFF84CC16, 0xFF65A30D, 0xFF22C55E, 0xFF16A34A, 0xFF10B981, 0xFF059669,
        // Teals & Cyans
        0xFF14B8A6, 0xFF0D9488, 0xFF06B6D4, 0xFF0891B2, 0xFF22D3EE, 0xFF38BDF8,
        // Blues & Indigos
        0xFF0EA5E9, 0xFF3B82F6, 0xFF2563EB, 0xFF1D4ED8, 0xFF6366F1, 0xFF4F46E5,
        // Violets, Purples, Pinks & Neutrals
        0xFF8B5CF6, 0xFFA855F7, 0xFFD946EF, 0xFFEC4899, 0xFF64748B, 0xFFF8FAFC
    )

    fun argbToRgba(argb: Long): RgbaColor {
        val a = ((argb shr 24) and 0xFF).toInt()
        val r = ((argb shr 16) and 0xFF).toInt()
        val g = ((argb shr 8) and 0xFF).toInt()
        val b = (argb and 0xFF).toInt()
        return RgbaColor(a = a, r = r, g = g, b = b)
    }

    fun rgbaToArgb(a: Int, r: Int, g: Int, b: Int): Long {
        val ca = a.coerceIn(0, 255).toLong()
        val cr = r.coerceIn(0, 255).toLong()
        val cg = g.coerceIn(0, 255).toLong()
        val cb = b.coerceIn(0, 255).toLong()
        return (ca shl 24) or (cr shl 16) or (cg shl 8) or cb
    }

    fun rgbaToArgb(rgba: RgbaColor): Long = rgbaToArgb(rgba.a, rgba.r, rgba.g, rgba.b)

    fun argbToHsl(argb: Long): HslColor {
        val rgba = argbToRgba(argb)
        val rf = rgba.r / 255f
        val gf = rgba.g / 255f
        val bf = rgba.b / 255f

        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        val delta = maxC - minC

        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) {
            0f
        } else {
            delta / (1f - abs(2f * l - 1f))
        }

        val h = when {
            delta == 0f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        return HslColor(
            h = h.coerceIn(0f, 360f),
            s = (s * 100f).coerceIn(0f, 100f),
            l = (l * 100f).coerceIn(0f, 100f),
            a = rgba.a
        )
    }

    fun hslToArgb(h: Float, s: Float, l: Float, a: Int = 255): Long {
        val normH = ((h % 360f) + 360f) % 360f
        val normS = (s.coerceIn(0f, 100f)) / 100f
        val normL = (l.coerceIn(0f, 100f)) / 100f

        val c = (1f - abs(2f * normL - 1f)) * normS
        val x = c * (1f - abs((normH / 60f) % 2f - 1f))
        val m = normL - c / 2f

        val (r1, g1, b1) = when {
            normH < 60f -> Triple(c, x, 0f)
            normH < 120f -> Triple(x, c, 0f)
            normH < 180f -> Triple(0f, c, x)
            normH < 240f -> Triple(0f, x, c)
            normH < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        val r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
        return rgbaToArgb(a, r, g, b)
    }

    fun hslToArgb(hsl: HslColor): Long = hslToArgb(hsl.h, hsl.s, hsl.l, hsl.a)

    fun argbToHex(argb: Long, includeAlpha: Boolean = false): String {
        val rgba = argbToRgba(argb)
        return if (includeAlpha) {
            "#${hexByte(rgba.a)}${hexByte(rgba.r)}${hexByte(rgba.g)}${hexByte(rgba.b)}"
        } else {
            "#${hexByte(rgba.r)}${hexByte(rgba.g)}${hexByte(rgba.b)}"
        }
    }

    fun format(argb: Long, format: ColorFormat): String {
        return when (format) {
            ColorFormat.HEX -> {
                val rgba = argbToRgba(argb)
                argbToHex(argb, includeAlpha = rgba.a < 255)
            }
            ColorFormat.RGB -> {
                val rgba = argbToRgba(argb)
                "rgb(${rgba.r}, ${rgba.g}, ${rgba.b})"
            }
            ColorFormat.ARGB -> {
                val rgba = argbToRgba(argb)
                "argb(${rgba.a}, ${rgba.r}, ${rgba.g}, ${rgba.b})"
            }
            ColorFormat.HSL -> {
                val hsl = argbToHsl(argb)
                "hsl(${hsl.h.roundToInt()}, ${hsl.s.roundToInt()}%, ${hsl.l.roundToInt()}%)"
            }
        }
    }

    /**
     * Parses colors from `#RGB`, `#RRGGBB`, `#AARRGGBB`, `rgb(r,g,b)`, `argb(a,r,g,b)`,
     * `rgba(r,g,b,a)`, or `hsl(h,s%,l%)`. Returns null if invalid.
     */
    fun parseColor(raw: String): Long? {
        val input = raw.trim()
        if (input.isEmpty()) return null

        if (input.startsWith("#")) {
            val hex = input.substring(1)
            return when (hex.length) {
                3 -> {
                    val r = hex.substring(0, 1).repeat(2).toIntOrNull(16) ?: return null
                    val g = hex.substring(1, 2).repeat(2).toIntOrNull(16) ?: return null
                    val b = hex.substring(2, 3).repeat(2).toIntOrNull(16) ?: return null
                    rgbaToArgb(255, r, g, b)
                }
                6 -> {
                    val rgb = hex.toLongOrNull(16) ?: return null
                    0xFF000000L or rgb
                }
                8 -> hex.toLongOrNull(16)
                else -> null
            }
        }

        val lower = input.lowercase()
        return when {
            lower.startsWith("rgb(") && lower.endsWith(")") -> {
                val parts = splitArgs(lower.removePrefix("rgb(").removeSuffix(")")) ?: return null
                if (parts.size != 3) return null
                val r = parts[0].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                val g = parts[1].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                val b = parts[2].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                rgbaToArgb(255, r, g, b)
            }
            lower.startsWith("argb(") && lower.endsWith(")") -> {
                val parts = splitArgs(lower.removePrefix("argb(").removeSuffix(")")) ?: return null
                if (parts.size != 4) return null
                val a = parts[0].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                val r = parts[1].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                val g = parts[2].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                val b = parts[3].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                rgbaToArgb(a, r, g, b)
            }
            lower.startsWith("rgba(") && lower.endsWith(")") -> {
                val parts = splitArgs(lower.removePrefix("rgba(").removeSuffix(")")) ?: return null
                if (parts.size != 4) return null
                val r = parts[0].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                val g = parts[1].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                val b = parts[2].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                val aRaw = parts[3].toFloatOrNull() ?: return null
                val a = if (aRaw <= 1f && parts[3].contains(".")) {
                    (aRaw * 255f).roundToInt().coerceIn(0, 255)
                } else {
                    aRaw.roundToInt().takeIf { it in 0..255 } ?: return null
                }
                rgbaToArgb(a, r, g, b)
            }
            lower.startsWith("hsl(") && lower.endsWith(")") -> {
                val parts = splitArgs(lower.removePrefix("hsl(").removeSuffix(")")) ?: return null
                if (parts.size !in 3..4) return null
                val h = parts[0].removeSuffix("deg").trim().toFloatOrNull() ?: return null
                val s = parts[1].removeSuffix("%").trim().toFloatOrNull()?.takeIf { it in 0f..100f } ?: return null
                val l = parts[2].removeSuffix("%").trim().toFloatOrNull()?.takeIf { it in 0f..100f } ?: return null
                val a = if (parts.size == 4) {
                    parts[3].toIntOrNull()?.takeIf { it in 0..255 } ?: return null
                } else {
                    255
                }
                hslToArgb(h, s, l, a)
            }
            else -> null
        }
    }

    /**
     * Returns high-contrast text color (white or near-black) for a given key background ARGB,
     * compositing translucent colors over [surfaceArgb] first.
     */
    fun contrastingTextArgb(backgroundArgb: Long, surfaceArgb: Long = 0xFF181A20): Long {
        val fg = argbToRgba(backgroundArgb)
        val bg = argbToRgba(surfaceArgb)
        val alpha = fg.a / 255f

        val r = fg.r * alpha + bg.r * (1f - alpha)
        val g = fg.g * alpha + bg.g * (1f - alpha)
        val b = fg.b * alpha + bg.b * (1f - alpha)

        // Perceived luminance (ITU-R BT.601 / W3C)
        val luminance = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        return if (luminance > 0.56f) 0xFF111318 else 0xFFFFFFFF
    }

    /**
     * Produces a pressed-state variant of a custom key color (slightly lighter on dark colors,
     * slightly darker on bright colors).
     */
    fun pressedVariant(argb: Long): Long {
        val hsl = argbToHsl(argb)
        val adjustedL = if (hsl.l > 55f) {
            (hsl.l - 12f).coerceAtLeast(0f)
        } else {
            (hsl.l + 12f).coerceAtMost(100f)
        }
        return hslToArgb(hsl.h, hsl.s, adjustedL, hsl.a)
    }

    fun serializeKeyColors(colors: Map<String, Long>): String {
        if (colors.isEmpty()) return ""
        return colors.entries
            .sortedBy { it.key }
            .joinToString(";") { (letter, argb) ->
                val cleanKey = letter.lowercase()
                "$cleanKey=${argbToHex(argb, includeAlpha = true).removePrefix("#")}"
            }
    }

    fun deserializeKeyColors(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, Long>()
        for (entry in raw.split(";")) {
            val idx = entry.indexOf('=')
            if (idx <= 0 || idx == entry.lastIndex) continue
            val letter = entry.substring(0, idx).trim().lowercase()
            val hex = entry.substring(idx + 1).trim()
            val parsed = parseColor("#$hex") ?: continue
            if (letter.isNotEmpty()) {
                result[letter] = parsed
            }
        }
        return result
    }

    private fun splitArgs(raw: String): List<String>? {
        val parts = raw.split(",").map { it.trim() }
        return if (parts.any { it.isEmpty() }) null else parts
    }

    private fun hexByte(value: Int): String {
        return value.coerceIn(0, 255).toString(16).uppercase().padStart(2, '0')
    }
}
