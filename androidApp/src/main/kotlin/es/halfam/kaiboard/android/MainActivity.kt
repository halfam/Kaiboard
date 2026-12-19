package es.halfam.kaiboard.android

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.getSystemService
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.switchmaterial.SwitchMaterial
import es.halfam.kaiboard.android.prefs.KeyboardPrefs
import es.halfam.kaiboard.android.ui.LetterColorStudioView
import es.halfam.kaiboard.android.ui.localizedDisplayName
import com.randomkey.core.model.KeyboardConfig
import com.randomkey.core.model.KeyboardTheme
import com.randomkey.core.model.ShufflePattern

class MainActivity : AppCompatActivity() {

    private enum class SettingsTab(val labelRes: Int) {
        SETUP(R.string.tab_setup),
        SHUFFLE(R.string.tab_shuffle),
        COLORS(R.string.tab_colors),
        ACCESSIBILITY(R.string.tab_access)
    }

    private lateinit var prefs: KeyboardPrefs
    private lateinit var currentConfig: KeyboardConfig
    private var activeTab: SettingsTab = SettingsTab.SETUP

    private lateinit var tabsRow: LinearLayout
    private lateinit var panelContainers: Map<SettingsTab, LinearLayout>

    private lateinit var randomizationSwitch: SwitchMaterial
    private lateinit var autoShuffleSwitch: SwitchMaterial
    private lateinit var numberRowSwitch: SwitchMaterial
    private lateinit var highContrastSwitch: SwitchMaterial
    private lateinit var largeTextSwitch: SwitchMaterial
    private lateinit var hapticSwitch: SwitchMaterial
    private lateinit var patternContainer: LinearLayout
    private lateinit var themeContainer: LinearLayout
    private lateinit var languageRow: LinearLayout
    private lateinit var letterColorStudio: LetterColorStudioView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = KeyboardPrefs(this)
        currentConfig = prefs.load()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(20), dp(18), dp(24))
        }

        val title = TextView(this).apply {
            text = getString(R.string.setup_title)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setPadding(0, 0, 0, dp(4))
        }

        val subtitle = TextView(this).apply {
            text = getString(R.string.setup_subtitle)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(0xFF94A3B8.toInt())
        }

        val testInput = EditText(this).apply {
            hint = getString(R.string.test_input_hint)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(0x22888888)
                setStroke(dp(1), 0x44888888)
            }
        }

        tabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(0x22888888)
            }
        }

        val setupPanel = buildSetupPanel()
        val shufflePanel = buildShufflePanel()
        val colorsPanel = buildColorsPanel()
        val accessibilityPanel = buildAccessibilityPanel()

        panelContainers = mapOf(
            SettingsTab.SETUP to setupPanel,
            SettingsTab.SHUFFLE to shufflePanel,
            SettingsTab.COLORS to colorsPanel,
            SettingsTab.ACCESSIBILITY to accessibilityPanel
        )

        root.addView(title)
        root.addView(subtitle, matchParentParams(dp(14)))
        root.addView(testInput, matchParentParams(dp(14)))
        root.addView(tabsRow, matchParentParams(dp(16)))
        root.addView(setupPanel, matchParentParams(0))
        root.addView(shufflePanel, matchParentParams(0))
        root.addView(colorsPanel, matchParentParams(0))
        root.addView(accessibilityPanel, matchParentParams(0))

        renderTabs()
        renderActivePanel()
        renderLanguageButtons()
        renderPatternButtons()
        renderThemeSwatches()

        val scrollView = ScrollView(this).apply {
            clipToPadding = false
            addView(root)
        }
        ViewCompat.setOnApplyWindowInsetsListener(scrollView) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(
                systemBars.left,
                systemBars.top,
                systemBars.right,
                maxOf(systemBars.bottom, ime.bottom)
            )
            insets
        }
        testInput.setOnFocusChangeListener { view, hasFocus ->
            if (hasFocus) {
                scrollView.post {
                    scrollView.smoothScrollTo(0, (view.top - dp(12)).coerceAtLeast(0))
                }
            }
        }
        setContentView(scrollView)
    }

    override fun onResume() {
        super.onResume()
        currentConfig = prefs.load()
        randomizationSwitch.isChecked = currentConfig.randomizationEnabled
        autoShuffleSwitch.isChecked = currentConfig.autoShuffleOnOpen
        autoShuffleSwitch.isEnabled = currentConfig.randomizationEnabled
        numberRowSwitch.isChecked = currentConfig.showNumberRow
        highContrastSwitch.isChecked = currentConfig.highContrast
        largeTextSwitch.isChecked = currentConfig.largeText
        hapticSwitch.isChecked = currentConfig.hapticFeedbackEnabled
        renderTabs()
        renderActivePanel()
        renderLanguageButtons()
        renderPatternButtons()
        renderThemeSwatches()
        letterColorStudio.syncState(currentConfig.theme, currentConfig.keyColors)
    }

    private fun buildSetupPanel(): LinearLayout {
        val card = cardContainer()

        val header = sectionHeader(getString(R.string.section_keyboard_setup))
        val description = TextView(this).apply {
            text = getString(R.string.setup_description)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(0xFF94A3B8.toInt())
        }

        val enableButton = Button(this).apply {
            text = getString(R.string.btn_enable_keyboard)
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }
        }

        val selectButton = Button(this).apply {
            text = getString(R.string.btn_select_keyboard)
            setOnClickListener {
                getSystemService<InputMethodManager>()?.showInputMethodPicker()
            }
        }

        val languageHeader = sectionHeader(getString(R.string.section_language))
        languageRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(0x22888888)
            }
        }

        val tipsHeader = sectionHeader(getString(R.string.section_quick_tips))
        val tipsText = TextView(this).apply {
            text = getString(R.string.quick_tips_body)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(0xFF94A3B8.toInt())
            setLineSpacing(dp(4).toFloat(), 1f)
        }

        card.addView(header)
        card.addView(description, matchParentParams(dp(14)))
        card.addView(enableButton, matchParentParams(dp(10)))
        card.addView(selectButton, matchParentParams(dp(18)))
        card.addView(languageHeader)
        card.addView(languageRow, matchParentParams(dp(18)))
        card.addView(tipsHeader)
        card.addView(tipsText)
        return card
    }

    private fun renderLanguageButtons() {
        languageRow.removeAllViews()
        val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        val activeTag = when {
            currentTags.startsWith("es") -> "es"
            currentTags.startsWith("en") -> "en"
            else -> ""
        }
        val options = listOf(
            "" to getString(R.string.language_system),
            "en" to getString(R.string.language_english),
            "es" to getString(R.string.language_spanish)
        )
        for ((tag, label) in options) {
            val isSelected = tag == activeTag
            val button = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                maxLines = 1
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTextColor(if (isSelected) 0xFFFFFFFF.toInt() else 0xFF94A3B8.toInt())
                background = GradientDrawable().apply {
                    cornerRadius = dp(9).toFloat()
                    setColor(
                        if (isSelected) currentConfig.theme.activeControlArgb.toInt()
                        else 0x00000000
                    )
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
                setOnClickListener {
                    val locales = if (tag.isEmpty()) {
                        LocaleListCompat.getEmptyLocaleList()
                    } else {
                        LocaleListCompat.forLanguageTags(tag)
                    }
                    AppCompatDelegate.setApplicationLocales(locales)
                }
            }
            languageRow.addView(button)
        }
    }

    private fun buildShufflePanel(): LinearLayout {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val behaviorCard = cardContainer()
        behaviorCard.addView(sectionHeader(getString(R.string.section_randomization_behavior)))

        randomizationSwitch = SwitchMaterial(this).apply {
            text = getString(R.string.switch_randomize_keyboard)
            isChecked = currentConfig.randomizationEnabled
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setOnCheckedChangeListener { _, isChecked ->
                currentConfig = currentConfig.copy(randomizationEnabled = isChecked)
                autoShuffleSwitch.isEnabled = isChecked
                prefs.save(currentConfig)
            }
        }

        autoShuffleSwitch = SwitchMaterial(this).apply {
            text = getString(R.string.switch_auto_shuffle)
            isChecked = currentConfig.autoShuffleOnOpen
            isEnabled = currentConfig.randomizationEnabled
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setOnCheckedChangeListener { _, isChecked ->
                currentConfig = currentConfig.copy(autoShuffleOnOpen = isChecked)
                prefs.save(currentConfig)
            }
        }

        numberRowSwitch = SwitchMaterial(this).apply {
            text = getString(R.string.switch_show_number_row)
            isChecked = currentConfig.showNumberRow
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setOnCheckedChangeListener { _, isChecked ->
                currentConfig = currentConfig.copy(showNumberRow = isChecked)
                prefs.save(currentConfig)
            }
        }

        behaviorCard.addView(randomizationSwitch, matchParentParams(dp(6)))
        behaviorCard.addView(autoShuffleSwitch, matchParentParams(dp(6)))
        behaviorCard.addView(numberRowSwitch)

        val patternCard = cardContainer()
        patternCard.addView(sectionHeader(getString(R.string.section_shuffle_pattern)))
        patternContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        patternCard.addView(patternContainer)

        wrapper.addView(behaviorCard, matchParentParams(dp(14)))
        wrapper.addView(patternCard, matchParentParams(0))
        return wrapper
    }

    private fun buildColorsPanel(): LinearLayout {
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val themeCard = cardContainer()
        themeCard.addView(sectionHeader(getString(R.string.section_key_color_theme)))
        themeContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        themeCard.addView(themeContainer)

        val letterColorsCard = cardContainer()
        letterColorsCard.addView(sectionHeader(getString(R.string.section_per_letter_colors)))
        letterColorStudio = LetterColorStudioView(
            context = this,
            initialTheme = currentConfig.theme,
            initialKeyColors = currentConfig.keyColors
        ) { updatedColors ->
            currentConfig = currentConfig.copy(keyColors = updatedColors)
            prefs.save(currentConfig)
        }
        letterColorsCard.addView(letterColorStudio)

        wrapper.addView(themeCard, matchParentParams(dp(14)))
        wrapper.addView(letterColorsCard, matchParentParams(0))
        return wrapper
    }

    private fun buildAccessibilityPanel(): LinearLayout {
        val card = cardContainer()
        card.addView(sectionHeader(getString(R.string.section_accessibility)))

        val description = TextView(this).apply {
            text = getString(R.string.accessibility_description)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(0xFF94A3B8.toInt())
        }

        highContrastSwitch = SwitchMaterial(this).apply {
            text = getString(R.string.switch_high_contrast)
            isChecked = currentConfig.highContrast
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setOnCheckedChangeListener { _, isChecked ->
                currentConfig = currentConfig.copy(highContrast = isChecked)
                prefs.save(currentConfig)
            }
        }

        largeTextSwitch = SwitchMaterial(this).apply {
            text = getString(R.string.switch_large_text)
            isChecked = currentConfig.largeText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setOnCheckedChangeListener { _, isChecked ->
                currentConfig = currentConfig.copy(largeText = isChecked)
                prefs.save(currentConfig)
            }
        }

        hapticSwitch = SwitchMaterial(this).apply {
            text = getString(R.string.switch_haptic_feedback)
            isChecked = currentConfig.hapticFeedbackEnabled
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setOnCheckedChangeListener { _, isChecked ->
                currentConfig = currentConfig.copy(hapticFeedbackEnabled = isChecked)
                prefs.save(currentConfig)
            }
        }

        card.addView(description, matchParentParams(dp(12)))
        card.addView(highContrastSwitch, matchParentParams(dp(8)))
        card.addView(largeTextSwitch, matchParentParams(dp(8)))
        card.addView(hapticSwitch)
        return card
    }

    private fun renderTabs() {
        tabsRow.removeAllViews()
        for (tab in SettingsTab.entries) {
            val isSelected = tab == activeTab
            val tabLabel = getString(tab.labelRes)
            val button = TextView(this).apply {
                text = tabLabel
                contentDescription = getString(
                    if (isSelected) R.string.cd_tab_panel_selected else R.string.cd_tab_panel,
                    tabLabel
                )
                gravity = Gravity.CENTER
                maxLines = 1
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                setTextColor(if (isSelected) 0xFFFFFFFF.toInt() else 0xFF94A3B8.toInt())
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(
                        if (isSelected) currentConfig.theme.activeControlArgb.toInt()
                        else 0x00000000
                    )
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f)
                setOnClickListener {
                    activeTab = tab
                    renderTabs()
                    renderActivePanel()
                }
            }
            tabsRow.addView(button)
        }
    }

    private fun renderActivePanel() {
        for ((tab, container) in panelContainers) {
            container.visibility = if (tab == activeTab) View.VISIBLE else View.GONE
        }
    }

    private fun renderPatternButtons() {
        patternContainer.removeAllViews()
        for (pattern in ShufflePattern.entries) {
            val isSelected = pattern == currentConfig.pattern
            val item = TextView(this).apply {
                val patternLabel = pattern.localizedDisplayName(this@MainActivity)
                text = if (isSelected) "●  $patternLabel" else "○  $patternLabel"
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                setTextColor(if (isSelected) 0xFFFFFFFF.toInt() else 0xFFE2E8F0.toInt())
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(
                        if (isSelected) currentConfig.theme.activeControlArgb.toInt()
                        else 0xFF2B2F3A.toInt()
                    )
                }
                setOnClickListener {
                    currentConfig = currentConfig.copy(pattern = pattern)
                    prefs.save(currentConfig)
                    renderPatternButtons()
                }
            }
            patternContainer.addView(item, matchParentParams(dp(8)))
        }
    }

    private fun renderThemeSwatches() {
        themeContainer.removeAllViews()
        for (theme in KeyboardTheme.entries) {
            val isSelected = theme == currentConfig.theme
            val swatch = TextView(this).apply {
                text = theme.displayName
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(theme.textArgb.toInt())
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(theme.keyBackgroundArgb.toInt())
                    setStroke(
                        dp(if (isSelected) 3 else 1),
                        if (isSelected) theme.activeControlArgb.toInt() else 0x55888888
                    )
                }
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    leftMargin = dp(3)
                    rightMargin = dp(3)
                }
                setOnClickListener {
                    currentConfig = currentConfig.copy(theme = theme)
                    prefs.save(currentConfig)
                    renderTabs()
                    renderLanguageButtons()
                    renderThemeSwatches()
                    renderPatternButtons()
                    letterColorStudio.syncState(currentConfig.theme, currentConfig.keyColors)
                }
            }
            themeContainer.addView(swatch)
        }
    }

    private fun cardContainer(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0x18888888)
                setStroke(dp(1), 0x33888888)
            }
        }
    }

    private fun sectionHeader(label: String): TextView {
        return TextView(this).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f)
            setPadding(0, 0, 0, dp(10))
        }
    }

    private fun matchParentParams(bottomMarginPx: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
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
