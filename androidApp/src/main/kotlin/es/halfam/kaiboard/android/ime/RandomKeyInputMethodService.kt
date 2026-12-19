package es.halfam.kaiboard.android.ime

import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import es.halfam.kaiboard.android.R
import es.halfam.kaiboard.android.prefs.KeyboardPrefs
import es.halfam.kaiboard.android.ui.localizedDisplayName
import es.halfam.kaiboard.android.ui.localizedShortLabel
import com.randomkey.core.color.ColorCodec
import com.randomkey.core.engine.RandomKeyboardEngine
import com.randomkey.core.model.KeyAction
import com.randomkey.core.model.KeyOutput
import com.randomkey.core.model.KeyboardKey
import com.randomkey.core.model.KeyboardMode
import com.randomkey.core.model.KeyboardTheme
import com.randomkey.core.model.ShiftState
import kotlin.math.abs

class RandomKeyInputMethodService : InputMethodService() {

    private lateinit var prefs: KeyboardPrefs
    private lateinit var engine: RandomKeyboardEngine
    private lateinit var clipboardHelper: ClipboardHelper
    private var rootContainer: LinearLayout? = null
    private var currentEditorInfo: EditorInfo? = null
    private var isAutoSensitiveField: Boolean = false
    private var isClipboardPanelOpen: Boolean = false

    private var previewPopup: PopupWindow? = null
    private var secondaryPopup: PopupWindow? = null
    private var secondaryPopupViews: List<TextView> = emptyList()
    private var secondaryPopupOptions: List<String> = emptyList()
    private var secondarySelectedIndex: Int = 0
    private var secondaryPopupTheme: KeyboardTheme = KeyboardTheme.MIDNIGHT
    private var secondaryPopupHighContrast: Boolean = false
    private var longPressRunnable: Runnable? = null

    private val repeatHandler = Handler(Looper.getMainLooper())
    private val backspaceRepeatRunnable = object : Runnable {
        override fun run() {
            performDeleteBackward()
            repeatHandler.postDelayed(this, BACKSPACE_REPEAT_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPrefs(this)
        clipboardHelper = ClipboardHelper(this).apply {
            startListening()
        }
        engine = RandomKeyboardEngine(
            includeGlobeKey = false,
            initialConfig = prefs.load()
        )
    }

    override fun onCreateInputView(): View {
        val horizontalPad = dp(3)
        val topPad = dp(6)
        val baseBottomPad = dp(14)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            filterTouchesWhenObscured = true
            setPadding(horizontalPad, topPad, horizontalPad, baseBottomPad)
        }
        ViewCompat.setOnApplyWindowInsetsListener(container) { view, insets ->
            val navBottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            view.setPadding(horizontalPad, topPad, horizontalPad, baseBottomPad + navBottom)
            insets
        }
        rootContainer = container
        renderKeyboard()
        return container
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        stopBackspaceRepeat()
        dismissAllPopups()
        currentEditorInfo = attribute
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        stopBackspaceRepeat()
        dismissAllPopups()
        currentEditorInfo = info
        isAutoSensitiveField = SensitiveFieldDetector.isSensitive(info)
        isClipboardPanelOpen = false
        engine.updateConfig(prefs.load())
        engine.onKeyboardOpened(isSensitiveField = isAutoSensitiveField)
        renderKeyboard()
    }

    override fun onFinishInput() {
        super.onFinishInput()
        stopBackspaceRepeat()
        dismissAllPopups()
        isClipboardPanelOpen = false
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        stopBackspaceRepeat()
        dismissAllPopups()
        isClipboardPanelOpen = false
    }

    override fun onDestroy() {
        stopBackspaceRepeat()
        dismissAllPopups()
        clipboardHelper.stopListening()
        super.onDestroy()
    }

    private fun isTouchObscured(event: MotionEvent): Boolean {
        if ((event.flags and MotionEvent.FLAG_WINDOW_IS_OBSCURED) != 0) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if ((event.flags and MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED) != 0) {
                return true
            }
        }
        return false
    }

    private fun renderKeyboard() {
        val container = rootContainer ?: return
        val layout = engine.currentLayout
        val config = engine.config
        val theme = config.theme
        val highContrast = config.highContrast

        container.setBackgroundColor(
            if (highContrast) 0xFF000000.toInt() else theme.backgroundArgb.toInt()
        )
        container.removeAllViews()

        container.addView(buildToolbar(theme))

        if (isClipboardPanelOpen && !engine.isSecureSession) {
            container.addView(buildClipboardPanel(theme))
            return
        }

        val rowHeight = when {
            config.showNumberRow && config.largeText -> dp(54)
            config.showNumberRow -> dp(48)
            config.largeText -> dp(66)
            else -> dp(58)
        }
        val rowMarginBottom = dp(if (config.showNumberRow) 6 else 8)
        val keyHorizontalMargin = dp(2)
        val isEmojiMode = layout.mode == KeyboardMode.EMOJIS

        for ((rowIndex, row) in layout.rows.withIndex()) {
            val rowView = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                filterTouchesWhenObscured = true
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    rowHeight
                ).apply {
                    if (rowIndex < layout.rows.lastIndex) {
                        bottomMargin = rowMarginBottom
                    }
                }
            }

            for (key in row.keys) {
                rowView.addView(buildKeyView(key, keyHorizontalMargin, isEmojiMode, theme))
            }
            container.addView(rowView)
        }
    }

    private fun buildToolbar(theme: KeyboardTheme): View {
        val config = engine.config
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            filterTouchesWhenObscured = true
            setBackgroundColor(theme.toolbarBackgroundArgb.toInt())
            val hPad = dp(4)
            val vPad = dp(4)
            setPadding(hPad, vPad, hPad, vPad)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(40)
            ).apply {
                bottomMargin = dp(6)
            }
        }

        val shuffleBtn = buildToolbarPill(
            label = if (engine.isSecureSession) getString(R.string.toolbar_shuffle_secure) else "🔀",
            accessibilityDescription = getString(R.string.cd_shuffle_layout),
            theme = theme,
            highlighted = false,
            weight = if (engine.isSecureSession) 1.2f else 0.72f
        ) {
            isClipboardPanelOpen = false
            engine.shuffleNow()
            if (!engine.isSecureSession) {
                prefs.save(engine.config)
            }
            renderKeyboard()
            announceAccessibility(getString(R.string.announce_keyboard_shuffled))
        }

        if (engine.isSecureSession) {
            val secureBadgeLabel = if (isAutoSensitiveField) {
                getString(R.string.toolbar_secure_auto)
            } else {
                getString(R.string.toolbar_secure_manual)
            }
            val secureBadge = buildToolbarPill(
                label = secureBadgeLabel,
                accessibilityDescription = getString(
                    if (isAutoSensitiveField) R.string.cd_secure_auto else R.string.cd_secure_manual
                ),
                theme = theme,
                highlighted = true,
                weight = 3.2f
            ) {
                if (!isAutoSensitiveField) {
                    engine.setManualSecureSession(false)
                    renderKeyboard()
                    announceAccessibility(getString(R.string.announce_exited_secure_mode))
                }
            }
            toolbar.addView(shuffleBtn)
            toolbar.addView(secureBadge)
            return toolbar
        }

        val modeLabel = when {
            !config.randomizationEnabled -> getString(R.string.mode_off)
            config.autoShuffleOnOpen -> getString(R.string.mode_auto)
            else -> getString(R.string.mode_manual)
        }

        val modeBtn = buildToolbarPill(
            label = modeLabel,
            accessibilityDescription = getString(R.string.cd_randomization_mode, modeLabel),
            theme = theme,
            highlighted = config.randomizationEnabled,
            weight = 0.95f
        ) {
            isClipboardPanelOpen = false
            when {
                !config.randomizationEnabled -> {
                    engine.setAutoShuffleOnOpen(true)
                    engine.setRandomizationEnabled(true)
                }
                config.autoShuffleOnOpen -> {
                    engine.setAutoShuffleOnOpen(false)
                }
                else -> {
                    engine.setRandomizationEnabled(false)
                }
            }
            prefs.save(engine.config)
            renderKeyboard()
            val updatedMode = when {
                !engine.config.randomizationEnabled -> getString(R.string.mode_off_desc)
                engine.config.autoShuffleOnOpen -> getString(R.string.mode_auto_desc)
                else -> getString(R.string.mode_manual_desc)
            }
            announceAccessibility(getString(R.string.announce_randomization_mode, updatedMode))
        }

        val patternBtn = buildToolbarPill(
            label = if (config.randomizationEnabled) {
                config.pattern.localizedShortLabel(this)
            } else {
                getString(R.string.pattern_standard_qwerty_short)
            },
            accessibilityDescription = getString(
                R.string.cd_shuffle_pattern,
                if (config.randomizationEnabled) {
                    config.pattern.localizedDisplayName(this)
                } else {
                    getString(R.string.pattern_standard_qwerty)
                }
            ),
            theme = theme,
            highlighted = false,
            weight = 0.95f
        ) {
            isClipboardPanelOpen = false
            if (!config.randomizationEnabled) {
                engine.setRandomizationEnabled(true)
            } else {
                engine.cyclePattern()
            }
            prefs.save(engine.config)
            renderKeyboard()
            announceAccessibility(
                getString(R.string.announce_pattern, engine.config.pattern.localizedDisplayName(this))
            )
        }

        val themeBtn = buildToolbarPill(
            label = "🎨",
            accessibilityDescription = getString(R.string.cd_change_theme, theme.displayName),
            theme = theme,
            highlighted = false,
            weight = 0.68f
        ) {
            engine.cycleTheme()
            prefs.save(engine.config)
            renderKeyboard()
            announceAccessibility(getString(R.string.announce_theme, engine.config.theme.displayName))
        }

        val clipboardBtn = buildToolbarPill(
            label = "📋",
            accessibilityDescription = getString(
                if (isClipboardPanelOpen) R.string.cd_close_clipboard else R.string.cd_open_clipboard
            ),
            theme = theme,
            highlighted = isClipboardPanelOpen,
            weight = 0.68f
        ) {
            isClipboardPanelOpen = !isClipboardPanelOpen
            renderKeyboard()
            announceAccessibility(
                getString(
                    if (isClipboardPanelOpen) R.string.announce_clipboard_opened
                    else R.string.announce_keyboard_restored
                )
            )
        }

        val voiceBtn = buildToolbarPill(
            label = "🎤",
            accessibilityDescription = getString(R.string.cd_voice_typing),
            theme = theme,
            highlighted = false,
            weight = 0.68f
        ) {
            isClipboardPanelOpen = false
            VoiceInputHelper.launchVoiceTyping(this)
        }

        val secureBtn = buildToolbarPill(
            label = "🔒",
            accessibilityDescription = getString(R.string.cd_enable_secure_mode),
            theme = theme,
            highlighted = false,
            weight = 0.68f
        ) {
            isClipboardPanelOpen = false
            engine.setManualSecureSession(true)
            renderKeyboard()
            announceAccessibility(getString(R.string.announce_secure_mode_enabled))
        }

        toolbar.addView(shuffleBtn)
        toolbar.addView(modeBtn)
        toolbar.addView(patternBtn)
        toolbar.addView(themeBtn)
        toolbar.addView(clipboardBtn)
        toolbar.addView(voiceBtn)
        toolbar.addView(secureBtn)
        return toolbar
    }

    private fun buildClipboardPanel(theme: KeyboardTheme): View {
        val panelHeight = dp(58) * 4 + dp(8) * 3
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            filterTouchesWhenObscured = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                panelHeight
            )
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(38)
            ).apply {
                bottomMargin = dp(8)
            }
        }

        val backBtn = buildToolbarPill(
            label = getString(R.string.clipboard_back_label),
            accessibilityDescription = getString(R.string.cd_return_to_keyboard),
            theme = theme,
            highlighted = false,
            weight = 1.2f
        ) {
            isClipboardPanelOpen = false
            renderKeyboard()
        }

        val titleView = TextView(this).apply {
            text = getString(R.string.clipboard_title)
            gravity = Gravity.CENTER
            setTextColor(if (engine.config.highContrast) 0xFFFFFFFF.toInt() else theme.controlTextArgb.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.8f)
        }

        val clearBtn = buildToolbarPill(
            label = getString(R.string.clipboard_clear),
            accessibilityDescription = getString(R.string.cd_clear_clipboard),
            theme = theme,
            highlighted = false,
            weight = 0.9f
        ) {
            clipboardHelper.clearHistory()
            renderKeyboard()
            announceAccessibility(getString(R.string.announce_clipboard_cleared))
        }

        headerRow.addView(backBtn)
        headerRow.addView(titleView)
        headerRow.addView(clearBtn)
        panel.addView(headerRow)

        val entries = clipboardHelper.getEntries()
        if (entries.isEmpty()) {
            val emptyView = TextView(this).apply {
                text = getString(R.string.clipboard_empty)
                gravity = Gravity.CENTER
                setTextColor(theme.controlTextArgb.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }
            panel.addView(emptyView)
            return panel
        }

        val listContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        for (entry in entries.take(4)) {
            val itemView = TextView(this).apply {
                text = entry.displayLabel()
                contentDescription = if (entry.isSensitive) {
                    getString(R.string.cd_clipboard_sensitive)
                } else {
                    getString(R.string.cd_clipboard_paste, entry.displayLabel(40))
                }
                gravity = Gravity.CENTER_VERTICAL
                maxLines = 1
                filterTouchesWhenObscured = true
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setTextColor(if (engine.config.highContrast) 0xFFFFFFFF.toInt() else theme.textArgb.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, if (engine.config.largeText) 16f else 14f)
                background = createKeyBackground(
                    normalColor = if (engine.config.highContrast) 0xFF111111.toInt() else theme.keyBackgroundArgb.toInt(),
                    pressedColor = theme.keyPressedArgb.toInt(),
                    cornerRadiusDp = 10,
                    highContrastBorder = engine.config.highContrast
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(46)
                ).apply {
                    bottomMargin = dp(6)
                }
                isClickable = true
                setOnTouchListener { _, event -> isTouchObscured(event) }
                setOnClickListener { view ->
                    triggerHaptic(view)
                    currentInputConnection?.commitText(entry.text, 1)
                    isClipboardPanelOpen = false
                    renderKeyboard()
                }
            }
            listContainer.addView(itemView)
        }

        panel.addView(listContainer)
        return panel
    }

    private fun buildToolbarPill(
        label: String,
        accessibilityDescription: String,
        theme: KeyboardTheme,
        highlighted: Boolean,
        weight: Float,
        onClick: () -> Unit
    ): TextView {
        val highContrast = engine.config.highContrast
        val bgColor = when {
            highContrast && highlighted -> 0xFFFFFF00.toInt()
            highContrast -> 0xFF111111.toInt()
            highlighted -> theme.activeControlArgb.toInt()
            else -> theme.controlBackgroundArgb.toInt()
        }
        val pressedColor = if (highContrast) 0xFF333333.toInt() else theme.keyPressedArgb.toInt()
        val textColor = when {
            highContrast && highlighted -> 0xFF000000.toInt()
            highContrast -> 0xFFFFFFFF.toInt()
            highlighted && theme == KeyboardTheme.NEON_CYBER -> 0xFF0B0714.toInt()
            highlighted -> 0xFFFFFFFF.toInt()
            else -> theme.controlTextArgb.toInt()
        }

        return TextView(this).apply {
            text = label
            contentDescription = accessibilityDescription
            gravity = Gravity.CENTER
            maxLines = 1
            filterTouchesWhenObscured = true
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (engine.config.largeText) 13.5f else 12f)
            background = createKeyBackground(
                normalColor = bgColor,
                pressedColor = pressedColor,
                cornerRadiusDp = 16,
                highContrastBorder = highContrast
            )
            isClickable = true
            isFocusable = false
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.MATCH_PARENT,
                weight
            ).apply {
                leftMargin = dp(2)
                rightMargin = dp(2)
            }
            setOnTouchListener { _, event -> isTouchObscured(event) }
            setOnClickListener { view ->
                triggerHaptic(view)
                onClick()
            }
        }
    }

    private fun buildKeyView(
        key: KeyboardKey,
        horizontalMarginPx: Int,
        isEmojiMode: Boolean,
        theme: KeyboardTheme
    ): View {
        val highContrast = engine.config.highContrast
        val largeText = engine.config.largeText
        val customArgb = if (highContrast) null else key.customBackgroundArgb
        val bgColor = when {
            highContrast && key.isActive -> 0xFFFFFF00.toInt()
            highContrast && key.isControl -> 0xFF1A1A1A.toInt()
            highContrast -> 0xFF000000.toInt()
            customArgb != null -> customArgb.toInt()
            key.isActive -> theme.activeControlArgb.toInt()
            key.isControl -> theme.controlBackgroundArgb.toInt()
            else -> theme.keyBackgroundArgb.toInt()
        }
        val pressedColor = when {
            highContrast -> 0xFF333333.toInt()
            customArgb != null -> ColorCodec.pressedVariant(customArgb).toInt()
            else -> theme.keyPressedArgb.toInt()
        }
        val textColor = when {
            highContrast && key.isActive -> 0xFF000000.toInt()
            highContrast -> 0xFFFFFFFF.toInt()
            customArgb != null -> ColorCodec.contrastingTextArgb(customArgb, theme.backgroundArgb).toInt()
            key.isActive && theme == KeyboardTheme.NEON_CYBER -> 0xFF0B0714.toInt()
            key.isActive -> 0xFFFFFFFF.toInt()
            key.isControl -> theme.controlTextArgb.toInt()
            else -> theme.textArgb.toInt()
        }

        val textSizeSp = when {
            isEmojiMode && !key.isControl -> if (largeText) 27f else 23f
            key.isControl -> if (largeText) 19f else 16f
            else -> if (largeText) 25f else 21f
        }

        val textView = TextView(this).apply {
            text = key.label
            contentDescription = key.contentDescription
            gravity = Gravity.CENTER
            filterTouchesWhenObscured = true
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
            isAllCaps = false
            isClickable = true
            isFocusable = false
            background = createKeyBackground(
                normalColor = bgColor,
                pressedColor = pressedColor,
                cornerRadiusDp = 8,
                highContrastBorder = highContrast
            )
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.MATCH_PARENT,
                key.weight
            ).apply {
                leftMargin = horizontalMarginPx
                rightMargin = horizontalMarginPx
            }
        }

        ViewCompat.setAccessibilityDelegate(textView, object : AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(
                host: View,
                info: AccessibilityNodeInfoCompat
            ) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.roleDescription = getString(
                    if (key.isControl) R.string.a11y_role_control_key else R.string.a11y_role_key
                )
            }
        })

        if (key.action is KeyAction.Backspace) {
            var downX = 0f
            var wordDeletedBySwipe = false
            textView.setOnClickListener { view ->
                triggerHaptic(view)
                handleKeyPress(key.action)
            }
            textView.setOnTouchListener { view, event ->
                if (isTouchObscured(event)) {
                    view.isPressed = false
                    stopBackspaceRepeat()
                    return@setOnTouchListener true
                }
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        view.isPressed = true
                        downX = event.rawX
                        wordDeletedBySwipe = false
                        triggerHaptic(view)
                        handleKeyPress(key.action)
                        repeatHandler.postDelayed(backspaceRepeatRunnable, BACKSPACE_INITIAL_DELAY_MS)
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val deltaX = event.rawX - downX
                        if (!wordDeletedBySwipe && deltaX < -dp(BACKSPACE_WORD_SWIPE_DP)) {
                            wordDeletedBySwipe = true
                            stopBackspaceRepeat()
                            deletePreviousWord()
                            triggerHaptic(view)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        view.isPressed = false
                        stopBackspaceRepeat()
                        true
                    }
                    else -> false
                }
            }
        } else if (key.action is KeyAction.Space) {
            var lastX = 0f
            var movedCursor = false
            val stepPx = dp(SPACE_CURSOR_STEP_DP).toFloat()
            textView.setOnClickListener { view ->
                triggerHaptic(view)
                handleKeyPress(key.action)
            }
            textView.setOnTouchListener { view, event ->
                if (isTouchObscured(event)) {
                    view.isPressed = false
                    return@setOnTouchListener true
                }
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        view.isPressed = true
                        lastX = event.rawX
                        movedCursor = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val deltaX = event.rawX - lastX
                        if (abs(deltaX) >= stepPx) {
                            movedCursor = true
                            val steps = (deltaX / stepPx).toInt()
                            val keyCode = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
                            repeat(abs(steps)) {
                                sendDownUpKeyEvents(keyCode)
                            }
                            lastX += steps * stepPx
                            triggerHaptic(view)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        view.isPressed = false
                        if (!movedCursor) {
                            triggerHaptic(view)
                            handleKeyPress(key.action)
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        view.isPressed = false
                        true
                    }
                    else -> false
                }
            }
        } else if (key.action is KeyAction.Character && !isEmojiMode) {
            var longPressTriggered = false
            textView.setOnClickListener { view ->
                triggerHaptic(view)
                handleKeyPress(key.action)
            }
            textView.setOnTouchListener { view, event ->
                if (isTouchObscured(event)) {
                    view.isPressed = false
                    cancelLongPressAndPreview()
                    return@setOnTouchListener true
                }
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        view.isPressed = true
                        longPressTriggered = false
                        showKeyPreviewPopup(view, key.label, theme, highContrast)
                        if (key.secondaryLabels.isNotEmpty()) {
                            val runnable = Runnable {
                                longPressTriggered = true
                                dismissPreviewPopup()
                                triggerHaptic(view)
                                showSecondaryCharsPopup(view, key.secondaryLabels, theme, highContrast)
                            }
                            longPressRunnable = runnable
                            repeatHandler.postDelayed(runnable, LONG_PRESS_ACCENTS_DELAY_MS)
                        }
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (longPressTriggered && secondaryPopup != null) {
                            updateSecondarySelection(event.rawX, view)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        view.isPressed = false
                        cancelPendingLongPress()
                        dismissPreviewPopup()
                        if (longPressTriggered) {
                            val chosen = secondaryPopupOptions.getOrNull(secondarySelectedIndex)
                            dismissSecondaryPopup()
                            if (chosen != null) {
                                triggerHaptic(view)
                                handleKeyPress(KeyAction.Character(chosen))
                            }
                        } else {
                            triggerHaptic(view)
                            handleKeyPress(key.action)
                        }
                        true
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        view.isPressed = false
                        cancelPendingLongPress()
                        dismissPreviewPopup()
                        dismissSecondaryPopup()
                        true
                    }
                    else -> false
                }
            }
        } else {
            textView.setOnTouchListener { _, event -> isTouchObscured(event) }
            textView.setOnClickListener { view ->
                triggerHaptic(view)
                handleKeyPress(key.action)
            }
        }

        return textView
    }

    private fun triggerHaptic(view: View) {
        if (engine.config.hapticFeedbackEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    private fun announceAccessibility(message: String) {
        rootContainer?.announceForAccessibility(message)
    }

    private fun handleKeyPress(action: KeyAction) {
        val previousShift = engine.currentLayout.shiftState
        val output = engine.onKeyPressed(action)

        when (output) {
            is KeyOutput.CommitText -> {
                currentInputConnection?.commitText(output.text, 1)
                if (previousShift == ShiftState.ONCE && engine.currentLayout.shiftState == ShiftState.OFF) {
                    renderKeyboard()
                }
            }
            KeyOutput.DeleteBackward -> performDeleteBackward()
            KeyOutput.PerformEnter -> performEnter()
            KeyOutput.SwitchSystemKeyboard -> switchToNextInputMethod(false)
            KeyOutput.LayoutChanged -> renderKeyboard()
        }
    }

    private fun performDeleteBackward() {
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!TextUtils.isEmpty(selected)) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun deletePreviousWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(64, 0)?.toString() ?: return
        if (before.isEmpty()) return
        var idx = before.length
        while (idx > 0 && before[idx - 1].isWhitespace()) {
            idx--
        }
        while (idx > 0 && !before[idx - 1].isWhitespace()) {
            idx--
        }
        val deleteCount = before.length - idx
        if (deleteCount > 0) {
            ic.deleteSurroundingText(deleteCount, 0)
        }
    }

    private fun showKeyPreviewPopup(
        anchor: View,
        label: String,
        theme: KeyboardTheme,
        highContrast: Boolean
    ) {
        dismissPreviewPopup()
        val width = maxOf(anchor.width, dp(42))
        val height = dp(52)
        val previewView = TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setTextColor(if (highContrast) 0xFF000000.toInt() else theme.textArgb.toInt())
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(if (highContrast) 0xFFFFFF00.toInt() else theme.keyPressedArgb.toInt())
                setStroke(dp(1), if (highContrast) 0xFFFFFFFF.toInt() else 0x55FFFFFF)
            }
        }
        val popup = PopupWindow(previewView, width, height, false).apply {
            isTouchable = false
            isClippingEnabled = false
        }
        previewPopup = popup
        val offsetX = (anchor.width - width) / 2
        val offsetY = -(anchor.height + height + dp(6))
        popup.showAsDropDown(anchor, offsetX, offsetY)
    }

    private fun showSecondaryCharsPopup(
        anchor: View,
        options: List<String>,
        theme: KeyboardTheme,
        highContrast: Boolean
    ) {
        dismissSecondaryPopup()
        val strip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (highContrast) 0xFF111111.toInt() else theme.toolbarBackgroundArgb.toInt())
                setStroke(dp(2), if (highContrast) 0xFFFFFF00.toInt() else theme.activeControlArgb.toInt())
            }
        }

        val itemWidth = dp(42)
        val itemHeight = dp(44)
        val views = ArrayList<TextView>(options.size)
        for (option in options) {
            val btn = TextView(this).apply {
                text = option
                contentDescription = option
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
                layoutParams = LinearLayout.LayoutParams(itemWidth, itemHeight).apply {
                    leftMargin = dp(2)
                    rightMargin = dp(2)
                }
                setOnClickListener { view ->
                    triggerHaptic(view)
                    handleKeyPress(KeyAction.Character(option))
                    dismissSecondaryPopup()
                }
            }
            views.add(btn)
            strip.addView(btn)
        }

        secondaryPopupViews = views
        secondaryPopupOptions = options
        secondarySelectedIndex = 0
        secondaryPopupTheme = theme
        secondaryPopupHighContrast = highContrast
        applySecondarySelectionStyles()

        strip.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val popupWidth = strip.measuredWidth
        val popupHeight = strip.measuredHeight
        val popup = PopupWindow(strip, popupWidth, popupHeight, false).apply {
            isOutsideTouchable = true
            isFocusable = false
        }
        secondaryPopup = popup
        val offsetX = (anchor.width - popupWidth) / 2
        val offsetY = -(anchor.height + popupHeight + dp(8))
        popup.showAsDropDown(anchor, offsetX, offsetY)
    }

    private fun updateSecondarySelection(rawX: Float, hapticAnchor: View) {
        val views = secondaryPopupViews
        if (views.isEmpty()) return
        val location = IntArray(2)
        var bestIndex = 0
        var bestDistance = Float.MAX_VALUE

        for (i in views.indices) {
            val itemView = views[i]
            itemView.getLocationOnScreen(location)
            val left = location[0].toFloat()
            val right = left + itemView.width
            if (rawX in left..right) {
                bestIndex = i
                break
            }
            val center = (left + right) / 2f
            val distance = abs(rawX - center)
            if (distance < bestDistance) {
                bestDistance = distance
                bestIndex = i
            }
        }

        if (bestIndex != secondarySelectedIndex) {
            secondarySelectedIndex = bestIndex
            applySecondarySelectionStyles()
            triggerHaptic(hapticAnchor)
        }
    }

    private fun applySecondarySelectionStyles() {
        val theme = secondaryPopupTheme
        val highContrast = secondaryPopupHighContrast
        for (i in secondaryPopupViews.indices) {
            val isSelected = i == secondarySelectedIndex
            val btn = secondaryPopupViews[i]
            val bgColor = when {
                highContrast && isSelected -> 0xFFFFFF00.toInt()
                highContrast -> 0xFF000000.toInt()
                isSelected -> theme.activeControlArgb.toInt()
                else -> theme.keyBackgroundArgb.toInt()
            }
            val textColor = when {
                highContrast && isSelected -> 0xFF000000.toInt()
                highContrast -> 0xFFFFFFFF.toInt()
                isSelected && theme == KeyboardTheme.NEON_CYBER -> 0xFF0B0714.toInt()
                isSelected -> 0xFFFFFFFF.toInt()
                else -> theme.textArgb.toInt()
            }
            btn.setTextColor(textColor)
            btn.background = GradientDrawable().apply {
                cornerRadius = dp(8).toFloat()
                setColor(bgColor)
                if (highContrast) {
                    setStroke(dp(if (isSelected) 2 else 1), 0xFFFFFFFF.toInt())
                }
            }
        }
    }

    private fun cancelPendingLongPress() {
        longPressRunnable?.let { repeatHandler.removeCallbacks(it) }
        longPressRunnable = null
    }

    private fun cancelLongPressAndPreview() {
        cancelPendingLongPress()
        dismissPreviewPopup()
    }

    private fun dismissPreviewPopup() {
        previewPopup?.dismiss()
        previewPopup = null
    }

    private fun dismissSecondaryPopup() {
        secondaryPopup?.dismiss()
        secondaryPopup = null
        secondaryPopupViews = emptyList()
        secondaryPopupOptions = emptyList()
        secondarySelectedIndex = 0
    }

    private fun dismissAllPopups() {
        cancelPendingLongPress()
        dismissPreviewPopup()
        dismissSecondaryPopup()
    }

    private fun performEnter() {
        val ic = currentInputConnection ?: return
        val imeOptions = currentEditorInfo?.imeOptions ?: 0
        val actionId = imeOptions and EditorInfo.IME_MASK_ACTION
        val isNoEnterAction = (imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0

        if (!isNoEnterAction && actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(actionId)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    private fun stopBackspaceRepeat() {
        repeatHandler.removeCallbacks(backspaceRepeatRunnable)
    }

    private fun createKeyBackground(
        normalColor: Int,
        pressedColor: Int,
        cornerRadiusDp: Int,
        highContrastBorder: Boolean = false
    ): StateListDrawable {
        val radius = dp(cornerRadiusDp).toFloat()
        val normalDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(normalColor)
            if (highContrastBorder) {
                setStroke(dp(2), 0xFFFFFFFF.toInt())
            }
        }
        val pressedDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(pressedColor)
            if (highContrastBorder) {
                setStroke(dp(2), 0xFFFFFF00.toInt())
            }
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressedDrawable)
            addState(intArrayOf(), normalDrawable)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val BACKSPACE_INITIAL_DELAY_MS = 400L
        private const val BACKSPACE_REPEAT_INTERVAL_MS = 65L
        private const val LONG_PRESS_ACCENTS_DELAY_MS = 350L
        private const val SPACE_CURSOR_STEP_DP = 18
        private const val BACKSPACE_WORD_SWIPE_DP = 36
    }
}
