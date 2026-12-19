package es.halfam.kaiboard.android.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import es.halfam.kaiboard.android.R
import com.randomkey.core.color.ColorCodec
import com.randomkey.core.color.ColorFormat
import com.randomkey.core.engine.Keysets
import com.randomkey.core.model.KeyboardTheme
import kotlin.math.roundToInt

class LetterColorStudioView(
    context: Context,
    initialTheme: KeyboardTheme,
    initialKeyColors: Map<String, Long>,
    private val onKeyColorsChanged: (Map<String, Long>) -> Unit
) : LinearLayout(context) {

    private var theme: KeyboardTheme = initialTheme
    private var keyColors: MutableMap<String, Long> = initialKeyColors.toMutableMap()
    private var selectedLetter: String = "a"
    private var selectedFormat: ColorFormat = ColorFormat.HEX

    private val letterGridContainer = LinearLayout(context).apply { orientation = VERTICAL }
    private val previewKeyBadge = TextView(context)
    private val previewCodesText = TextView(context)
    private val formatTabsContainer = LinearLayout(context).apply { orientation = HORIZONTAL }
    private val editorContainer = LinearLayout(context).apply { orientation = VERTICAL }
    private val paletteContainer = LinearLayout(context).apply { orientation = VERTICAL }

    init {
        orientation = VERTICAL
        setPadding(dp(12), dp(12), dp(12), dp(12))
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(0xFF1E222B.toInt())
        }

        val hintText = TextView(context).apply {
            text = context.getString(R.string.color_studio_hint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(0xFFA0AEC0.toInt())
            setPadding(0, 0, 0, dp(10))
        }
        addView(hintText)

        addView(letterGridContainer, matchParentParams(dp(12)))
        addView(buildPreviewRow(), matchParentParams(dp(10)))
        addView(formatTabsContainer, matchParentParams(dp(10)))
        addView(editorContainer, matchParentParams(dp(12)))

        val paletteTitle = TextView(context).apply {
            text = context.getString(R.string.color_studio_palette_title)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(0xFFCBD5E1.toInt())
            setPadding(0, 0, 0, dp(6))
        }
        addView(paletteTitle)
        addView(paletteContainer, matchParentParams(dp(12)))
        addView(buildActionButtonsRow(), matchParentParams(0))

        refreshAll()
    }

    fun syncState(newTheme: KeyboardTheme, newKeyColors: Map<String, Long>) {
        theme = newTheme
        keyColors = newKeyColors.toMutableMap()
        refreshAll()
    }

    private fun currentSelectedColor(): Long {
        return keyColors[selectedLetter] ?: theme.keyBackgroundArgb
    }

    private fun applyColorToSelectedLetter(argb: Long) {
        keyColors[selectedLetter] = argb
        onKeyColorsChanged(keyColors.toMap())
        renderLetterGrid()
        renderPreview()
        renderPalette()
    }

    private fun refreshAll() {
        renderLetterGrid()
        renderPreview()
        renderFormatTabs()
        renderEditorForCurrentFormat()
        renderPalette()
    }

    private fun buildPreviewRow(): View {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        previewKeyBadge.apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            layoutParams = LayoutParams(dp(56), dp(56)).apply {
                rightMargin = dp(12)
            }
        }

        previewCodesText.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(0xFFE2E8F0.toInt())
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }

        row.addView(previewKeyBadge)
        row.addView(previewCodesText)
        return row
    }

    private fun renderPreview() {
        val argb = currentSelectedColor()
        val hasCustom = keyColors.containsKey(selectedLetter)
        val textColor = ColorCodec.contrastingTextArgb(argb, theme.backgroundArgb).toInt()

        previewKeyBadge.text = selectedLetter.uppercase()
        previewKeyBadge.setTextColor(textColor)
        previewKeyBadge.background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(argb.toInt())
            setStroke(dp(2), theme.activeControlArgb.toInt())
        }

        val status = context.getString(
            if (hasCustom) R.string.color_status_custom else R.string.color_status_theme_default
        )
        previewCodesText.text = buildString {
            append(
                context.getString(
                    R.string.color_studio_preview_header,
                    selectedLetter.uppercase(),
                    status
                )
            )
            append('\n')
            append("${ColorCodec.format(argb, ColorFormat.HEX)}  •  ${ColorCodec.format(argb, ColorFormat.RGB)}\n")
            append("${ColorCodec.format(argb, ColorFormat.ARGB)}  •  ${ColorCodec.format(argb, ColorFormat.HSL)}")
        }
    }

    private fun renderLetterGrid() {
        letterGridContainer.removeAllViews()
        val rows = listOf(
            Keysets.LETTERS.subList(0, 10),
            Keysets.LETTERS.subList(10, 20),
            Keysets.LETTERS.subList(20, 27)
        )

        for (lettersRow in rows) {
            val rowView = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = matchParentParams(dp(4))
            }

            for (letter in lettersRow) {
                val isSelected = letter == selectedLetter
                val bgArgb = keyColors[letter] ?: theme.keyBackgroundArgb
                val fgArgb = ColorCodec.contrastingTextArgb(bgArgb, theme.backgroundArgb)

                val chip = TextView(context).apply {
                    text = letter.uppercase()
                    contentDescription = context.getString(
                        if (isSelected) R.string.cd_letter_chip_selected else R.string.cd_letter_chip_unselected,
                        letter.uppercase()
                    )
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setTextColor(fgArgb.toInt())
                    background = GradientDrawable().apply {
                        cornerRadius = dp(6).toFloat()
                        setColor(bgArgb.toInt())
                        if (isSelected) {
                            setStroke(dp(2), 0xFFFFFFFF.toInt())
                        }
                    }
                    layoutParams = LayoutParams(0, dp(36), 1f).apply {
                        leftMargin = dp(2)
                        rightMargin = dp(2)
                    }
                    setOnClickListener {
                        selectedLetter = letter
                        refreshAll()
                    }
                }
                rowView.addView(chip)
            }
            letterGridContainer.addView(rowView)
        }
    }

    private fun renderFormatTabs() {
        formatTabsContainer.removeAllViews()
        for (format in ColorFormat.entries) {
            val isSelected = format == selectedFormat
            val tab = TextView(context).apply {
                text = format.label
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(if (isSelected) 0xFFFFFFFF.toInt() else 0xFF94A3B8.toInt())
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(
                        if (isSelected) theme.activeControlArgb.toInt()
                        else 0xFF2B2F3A.toInt()
                    )
                }
                layoutParams = LayoutParams(0, dp(36), 1f).apply {
                    leftMargin = dp(2)
                    rightMargin = dp(2)
                }
                setOnClickListener {
                    selectedFormat = format
                    renderFormatTabs()
                    renderEditorForCurrentFormat()
                }
            }
            formatTabsContainer.addView(tab)
        }
    }

    private fun renderEditorForCurrentFormat() {
        editorContainer.removeAllViews()
        when (selectedFormat) {
            ColorFormat.HEX -> buildHexInputEditor()
            ColorFormat.RGB -> buildRgbSliders(includeAlpha = false)
            ColorFormat.ARGB -> buildRgbSliders(includeAlpha = true)
            ColorFormat.HSL -> buildHslSliders()
        }
    }

    private fun buildHexInputEditor() {
        val inputRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val input = EditText(context).apply {
            setText(ColorCodec.format(currentSelectedColor(), ColorFormat.HEX))
            hint = context.getString(R.string.color_input_hint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF94A3B8.toInt())
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8)
            }
        }

        val errorLabel = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(0xFFF87171.toInt())
            visibility = GONE
        }

        val applyBtn = Button(context).apply {
            text = context.getString(R.string.btn_apply)
            setOnClickListener {
                val parsed = ColorCodec.parseColor(input.text.toString())
                if (parsed != null) {
                    errorLabel.visibility = GONE
                    applyColorToSelectedLetter(parsed)
                } else {
                    errorLabel.text = context.getString(R.string.color_invalid_format)
                    errorLabel.visibility = VISIBLE
                }
            }
        }

        inputRow.addView(input)
        inputRow.addView(applyBtn)
        editorContainer.addView(inputRow)
        editorContainer.addView(errorLabel)
    }

    private fun buildRgbSliders(includeAlpha: Boolean) {
        val initial = ColorCodec.argbToRgba(currentSelectedColor())
        var a = initial.a
        var r = initial.r
        var g = initial.g
        var b = initial.b

        fun emit() {
            applyColorToSelectedLetter(ColorCodec.rgbaToArgb(if (includeAlpha) a else 255, r, g, b))
        }

        if (includeAlpha) {
            editorContainer.addView(sliderRow("A", a, 255) { value -> a = value; emit() })
        }
        editorContainer.addView(sliderRow("R", r, 255) { value -> r = value; emit() })
        editorContainer.addView(sliderRow("G", g, 255) { value -> g = value; emit() })
        editorContainer.addView(sliderRow("B", b, 255) { value -> b = value; emit() })
    }

    private fun buildHslSliders() {
        val initial = ColorCodec.argbToHsl(currentSelectedColor())
        var h = initial.h.roundToInt()
        var s = initial.s.roundToInt()
        var l = initial.l.roundToInt()
        val a = initial.a

        fun emit() {
            applyColorToSelectedLetter(ColorCodec.hslToArgb(h.toFloat(), s.toFloat(), l.toFloat(), a))
        }

        editorContainer.addView(sliderRow("H°", h, 360) { value -> h = value; emit() })
        editorContainer.addView(sliderRow("S%", s, 100) { value -> s = value; emit() })
        editorContainer.addView(sliderRow("L%", l, 100) { value -> l = value; emit() })
    }

    private fun sliderRow(
        label: String,
        initialValue: Int,
        maxValue: Int,
        onChange: (Int) -> Unit
    ): View {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = matchParentParams(dp(4))
        }

        val nameView = TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(0xFFE2E8F0.toInt())
            layoutParams = LayoutParams(dp(30), LayoutParams.WRAP_CONTENT)
        }

        val valueView = TextView(context).apply {
            text = initialValue.toString()
            gravity = Gravity.END
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(0xFFCBD5E1.toInt())
            layoutParams = LayoutParams(dp(36), LayoutParams.WRAP_CONTENT)
        }

        val seekBar = SeekBar(context).apply {
            max = maxValue
            progress = initialValue.coerceIn(0, maxValue)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
                    valueView.text = progress.toString()
                    if (fromUser) {
                        onChange(progress)
                    }
                }
                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        }

        row.addView(nameView)
        row.addView(seekBar)
        row.addView(valueView)
        return row
    }

    private fun renderPalette() {
        paletteContainer.removeAllViews()
        val selectedColor = currentSelectedColor()
        val columns = 6
        val rows = ColorCodec.EXTENDED_PALETTE.chunked(columns)

        for (colorRow in rows) {
            val rowView = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = matchParentParams(dp(6))
            }

            for (swatchArgb in colorRow) {
                val isSelected = swatchArgb == selectedColor
                val swatch = View(context).apply {
                    val swatchHex = ColorCodec.argbToHex(swatchArgb)
                    contentDescription = context.getString(
                        if (isSelected) R.string.cd_color_swatch_selected else R.string.cd_color_swatch,
                        swatchHex
                    )
                    background = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(swatchArgb.toInt())
                        setStroke(
                            dp(if (isSelected) 3 else 1),
                            if (isSelected) 0xFFFFFFFF.toInt() else 0x44FFFFFF
                        )
                    }
                    layoutParams = LayoutParams(0, dp(34), 1f).apply {
                        leftMargin = dp(3)
                        rightMargin = dp(3)
                    }
                    setOnClickListener {
                        applyColorToSelectedLetter(swatchArgb)
                        renderEditorForCurrentFormat()
                    }
                }
                rowView.addView(swatch)
            }
            paletteContainer.addView(rowView)
        }
    }

    private fun buildActionButtonsRow(): View {
        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
        }

        val resetLetterBtn = Button(context).apply {
            text = context.getString(R.string.btn_reset_letter)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(6)
            }
            setOnClickListener {
                keyColors.remove(selectedLetter)
                onKeyColorsChanged(keyColors.toMap())
                refreshAll()
            }
        }

        val resetAllBtn = Button(context).apply {
            text = context.getString(R.string.btn_reset_all)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(6)
            }
            setOnClickListener {
                keyColors.clear()
                onKeyColorsChanged(emptyMap())
                refreshAll()
            }
        }

        row.addView(resetLetterBtn)
        row.addView(resetAllBtn)
        return row
    }

    private fun matchParentParams(bottomMarginPx: Int): LayoutParams {
        return LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = bottomMarginPx
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }
}
