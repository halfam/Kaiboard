import UIKit
import RandomKeyShared

final class KeyboardViewController: UIInputViewController {

    private static let suiteName = "group.es.halfam.kaiboard.shared"
    private static let keyRandomizationEnabled = "randomization_enabled"
    private static let keyAutoShuffle = "auto_shuffle_on_open"
    private static let keyPattern = "shuffle_pattern"
    private static let keyTheme = "keyboard_theme"
    private static let keyCustomColors = "custom_key_colors"
    private static let keyHighContrast = "high_contrast"
    private static let keyLargeText = "large_text"
    private static let keyHapticFeedback = "haptic_feedback"
    private static let keyShowNumberRow = "show_number_row"

    private var engine: RandomKeyboardEngine!
    private let rootStackView = UIStackView()
    private let toolbarStackView = UIStackView()
    private let rowsStackView = UIStackView()
    private var rowsHeightConstraint: NSLayoutConstraint?
    private let impactGenerator = UIImpactFeedbackGenerator(style: .light)
    private var keyActionsByTag: [Int: KeyAction] = [:]
    private var secondaryCharsByTag: [Int: [String]] = [:]
    private var secondaryPopupView: UIView?
    private var secondaryOptionButtons: [UIButton] = []
    private var secondaryOptionValues: [String] = []
    private var secondarySelectedIndex: Int = 0
    private var lastSpacePanX: CGFloat = 0
    private var backspaceTimer: Timer?

    private var defaults: UserDefaults {
        UserDefaults(suiteName: Self.suiteName) ?? .standard
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        engine = RandomKeyboardEngine(
            shuffler: FisherYatesKeyShuffler(),
            includeGlobeKey: needsInputModeSwitchKey,
            initialConfig: loadConfig()
        )

        rootStackView.axis = .vertical
        rootStackView.spacing = 6
        rootStackView.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(rootStackView)

        toolbarStackView.axis = .horizontal
        toolbarStackView.spacing = 6
        toolbarStackView.distribution = .fillEqually
        toolbarStackView.translatesAutoresizingMaskIntoConstraints = false
        toolbarStackView.heightAnchor.constraint(equalToConstant: 36).isActive = true

        rowsStackView.axis = .vertical
        rowsStackView.spacing = 6
        rowsStackView.distribution = .fillEqually
        rowsStackView.translatesAutoresizingMaskIntoConstraints = false
        let heightConstraint = rowsStackView.heightAnchor.constraint(equalToConstant: 256)
        heightConstraint.isActive = true
        rowsHeightConstraint = heightConstraint

        rootStackView.addArrangedSubview(toolbarStackView)
        rootStackView.addArrangedSubview(rowsStackView)

        NSLayoutConstraint.activate([
            rootStackView.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 3),
            rootStackView.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -3),
            rootStackView.topAnchor.constraint(equalTo: view.topAnchor, constant: 6),
            rootStackView.bottomAnchor.constraint(equalTo: view.bottomAnchor, constant: -10)
        ])

        renderKeyboard()
    }

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        stopBackspaceRepeat()
        _ = engine.updateConfig(newConfig: loadConfig())
        _ = engine.onKeyboardOpened(isSensitiveField: false)
        renderKeyboard()
    }

    override func textWillChange(_ textInput: UITextInput?) {
        super.textWillChange(textInput)
        stopBackspaceRepeat()
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        stopBackspaceRepeat()
    }

    deinit {
        stopBackspaceRepeat()
    }

    private func renderKeyboard() {
        dismissSecondaryPopup()
        let layout = engine.currentLayout
        let config = engine.config
        let theme = config.theme

        if config.showNumberRow {
            rowsHeightConstraint?.constant = config.largeText ? 310 : 280
        } else {
            rowsHeightConstraint?.constant = config.largeText ? 292 : 256
        }
        view.backgroundColor = config.highContrast ? .black : UIColor(argb: theme.backgroundArgb)
        renderToolbar(theme: theme)
        renderRows(layout: layout, theme: theme)
    }

    private func renderToolbar(theme: KeyboardTheme) {
        toolbarStackView.arrangedSubviews.forEach {
            toolbarStackView.removeArrangedSubview($0)
            $0.removeFromSuperview()
        }

        let config = engine.config
        let shuffleBtn = makeToolbarButton(
            title: "🔀 Shuffle",
            accessibilityLabel: "Shuffle keyboard layout",
            theme: theme,
            highlighted: false,
            action: #selector(onShuffleNowTapped)
        )

        if engine.isSecureSession {
            let secureBadge = makeToolbarButton(
                title: "🔒 Secure Mode — Exit",
                accessibilityLabel: "Secure Mode active, double tap to exit",
                theme: theme,
                highlighted: true,
                action: #selector(onToggleSecureSession)
            )
            [shuffleBtn, secureBadge].forEach {
                toolbarStackView.addArrangedSubview($0)
            }
            return
        }

        let modeTitle: String
        if !config.randomizationEnabled {
            modeTitle = "Off"
        } else if config.autoShuffleOnOpen {
            modeTitle = "Auto"
        } else {
            modeTitle = "Manual"
        }

        let modeBtn = makeToolbarButton(
            title: modeTitle,
            accessibilityLabel: "Randomization mode: \(modeTitle)",
            theme: theme,
            highlighted: config.randomizationEnabled,
            action: #selector(onCycleRandomizationMode)
        )
        let patternBtn = makeToolbarButton(
            title: config.randomizationEnabled ? config.pattern.shortLabel : "QWERTY",
            accessibilityLabel: "Shuffle pattern: \(config.randomizationEnabled ? config.pattern.displayName : "Standard QWERTY")",
            theme: theme,
            highlighted: false,
            action: #selector(onCyclePattern)
        )
        let themeBtn = makeToolbarButton(
            title: "🎨 \(theme.displayName)",
            accessibilityLabel: "Change color theme, current: \(theme.displayName)",
            theme: theme,
            highlighted: false,
            action: #selector(onCycleTheme)
        )
        let secureBtn = makeToolbarButton(
            title: "🔒",
            accessibilityLabel: "Enable Secure Mode",
            theme: theme,
            highlighted: false,
            action: #selector(onToggleSecureSession)
        )

        [shuffleBtn, modeBtn, patternBtn, themeBtn, secureBtn].forEach {
            toolbarStackView.addArrangedSubview($0)
        }
    }

    private func makeToolbarButton(
        title: String,
        accessibilityLabel: String,
        theme: KeyboardTheme,
        highlighted: Bool,
        action: Selector
    ) -> UIButton {
        let highContrast = engine.config.highContrast
        let button = UIButton(type: .system)
        button.setTitle(title, for: .normal)
        button.accessibilityLabel = accessibilityLabel
        button.titleLabel?.font = UIFont.systemFont(ofSize: engine.config.largeText ? 14 : 12.5, weight: .medium)
        button.layer.cornerRadius = 14
        button.clipsToBounds = true
        if highContrast {
            button.backgroundColor = highlighted ? .yellow : UIColor(white: 0.08, alpha: 1.0)
            button.setTitleColor(highlighted ? .black : .white, for: .normal)
            button.layer.borderWidth = 2
            button.layer.borderColor = UIColor.white.cgColor
        } else {
            button.backgroundColor = highlighted
                ? UIColor(argb: theme.activeControlArgb)
                : UIColor(argb: theme.controlBackgroundArgb)
            let textColor = highlighted
                ? (theme == .neonCyber ? UIColor(argb: 0xFF0B0714) : UIColor.white)
                : UIColor(argb: theme.controlTextArgb)
            button.setTitleColor(textColor, for: .normal)
        }
        button.addTarget(self, action: action, for: .touchUpInside)
        return button
    }

    private func renderRows(layout: KeyboardLayout, theme: KeyboardTheme) {
        rowsStackView.arrangedSubviews.forEach { subview in
            rowsStackView.removeArrangedSubview(subview)
            subview.removeFromSuperview()
        }
        keyActionsByTag.removeAll()
        secondaryCharsByTag.removeAll()

        let isEmojiMode = layout.mode == .emojis
        var nextTag = 1
        for row in layout.rows {
            let rowStack = UIStackView()
            rowStack.axis = .horizontal
            rowStack.spacing = 4
            rowStack.distribution = .fill
            rowStack.alignment = .fill

            var firstButton: UIButton?
            var firstWeight: Float = 1.0

            for key in row.keys {
                let button = makeKeyButton(key: key, tag: nextTag, isEmojiMode: isEmojiMode, theme: theme)
                keyActionsByTag[nextTag] = key.action
                if !key.secondaryLabels.isEmpty {
                    secondaryCharsByTag[nextTag] = key.secondaryLabels
                }
                nextTag += 1

                rowStack.addArrangedSubview(button)

                if let anchorButton = firstButton {
                    let multiplier = CGFloat(key.weight / firstWeight)
                    button.widthAnchor.constraint(equalTo: anchorButton.widthAnchor, multiplier: multiplier).isActive = true
                } else {
                    firstButton = button
                    firstWeight = key.weight
                }
            }

            rowsStackView.addArrangedSubview(rowStack)
        }
    }

    private func makeKeyButton(
        key: KeyboardKey,
        tag: Int,
        isEmojiMode: Bool,
        theme: KeyboardTheme
    ) -> UIButton {
        let highContrast = engine.config.highContrast
        let largeText = engine.config.largeText
        let button = UIButton(type: .system)
        button.tag = tag
        button.setTitle(key.label, for: .normal)
        button.accessibilityLabel = key.contentDescription
        button.accessibilityTraits = .keyboardKey
        let fontSize: CGFloat = (isEmojiMode && !key.isControl)
            ? (largeText ? 27 : 23)
            : (key.isControl ? (largeText ? 19 : 16) : (largeText ? 25 : 21))
        button.titleLabel?.font = UIFont.systemFont(ofSize: fontSize, weight: .medium)
        button.layer.cornerRadius = 8
        button.clipsToBounds = true

        if highContrast {
            button.layer.borderWidth = 2
            button.layer.borderColor = UIColor.white.cgColor
            if key.isActive {
                button.backgroundColor = .yellow
                button.setTitleColor(.black, for: .normal)
            } else {
                button.backgroundColor = key.isControl ? UIColor(white: 0.1, alpha: 1.0) : .black
                button.setTitleColor(.white, for: .normal)
            }
        } else if let customArgb = key.customBackgroundArgb?.int64Value {
            button.backgroundColor = UIColor(argb: customArgb)
            let contrast = ColorCodec.shared.contrastingTextArgb(backgroundArgb: customArgb, surfaceArgb: theme.backgroundArgb)
            button.setTitleColor(UIColor(argb: contrast), for: .normal)
        } else if key.isActive {
            button.backgroundColor = UIColor(argb: theme.activeControlArgb)
            button.setTitleColor(theme == .neonCyber ? UIColor(argb: 0xFF0B0714) : .white, for: .normal)
        } else if key.isControl {
            button.backgroundColor = UIColor(argb: theme.controlBackgroundArgb)
            button.setTitleColor(UIColor(argb: theme.controlTextArgb), for: .normal)
        } else {
            button.backgroundColor = UIColor(argb: theme.keyBackgroundArgb)
            button.setTitleColor(UIColor(argb: theme.textArgb), for: .normal)
        }

        if key.action is KeyActionNextKeyboard {
            button.addTarget(self, action: #selector(handleInputModeList(from:with:)), for: .allTouchEvents)
        } else if key.action is KeyActionBackspace {
            button.addTarget(self, action: #selector(onBackspaceDown), for: .touchDown)
            button.addTarget(self, action: #selector(onBackspaceUp), for: [.touchUpInside, .touchUpOutside, .touchCancel])
        } else {
            button.addTarget(self, action: #selector(onKeyTapped(_:)), for: .touchUpInside)
            if key.action is KeyActionSpace {
                let pan = UIPanGestureRecognizer(target: self, action: #selector(onSpacePan(_:)))
                button.addGestureRecognizer(pan)
            } else if !key.secondaryLabels.isEmpty && !isEmojiMode {
                let longPress = UILongPressGestureRecognizer(target: self, action: #selector(onKeyLongPressed(_:)))
                longPress.minimumPressDuration = 0.35
                button.addGestureRecognizer(longPress)
            }
        }

        return button
    }

    @objc private func onShuffleNowTapped() {
        triggerHaptic()
        _ = engine.shuffleNow()
        if !engine.isSecureSession {
            saveConfig(engine.config)
        }
        renderKeyboard()
        UIAccessibility.post(notification: .announcement, argument: "Keyboard shuffled")
    }

    @objc private func onToggleSecureSession() {
        triggerHaptic()
        _ = engine.setManualSecureSession(enabled: !engine.isSecureSession)
        renderKeyboard()
        UIAccessibility.post(
            notification: .announcement,
            argument: engine.isSecureSession ? "Secure Mode enabled" : "Exited Secure Mode"
        )
    }

    private func triggerHaptic() {
        if engine.config.hapticFeedbackEnabled {
            impactGenerator.impactOccurred()
        }
    }

    @objc private func onCycleRandomizationMode() {
        let config = engine.config
        if !config.randomizationEnabled {
            _ = engine.setAutoShuffleOnOpen(enabled: true)
            _ = engine.setRandomizationEnabled(enabled: true)
        } else if config.autoShuffleOnOpen {
            _ = engine.setAutoShuffleOnOpen(enabled: false)
        } else {
            _ = engine.setRandomizationEnabled(enabled: false)
        }
        saveConfig(engine.config)
        renderKeyboard()
    }

    @objc private func onCyclePattern() {
        if !engine.config.randomizationEnabled {
            _ = engine.setRandomizationEnabled(enabled: true)
        } else {
            _ = engine.cyclePattern()
        }
        saveConfig(engine.config)
        renderKeyboard()
    }

    @objc private func onCycleTheme() {
        _ = engine.cycleTheme()
        saveConfig(engine.config)
        renderKeyboard()
    }

    @objc private func onKeyTapped(_ sender: UIButton) {
        guard let action = keyActionsByTag[sender.tag] else { return }
        dismissSecondaryPopup()
        triggerHaptic()
        handleKeyPress(action)
    }

    @objc private func onSpacePan(_ gesture: UIPanGestureRecognizer) {
        let translation = gesture.translation(in: view)
        if gesture.state == .began {
            lastSpacePanX = 0
        } else if gesture.state == .changed {
            let delta = translation.x - lastSpacePanX
            let step: CGFloat = 16
            if abs(delta) >= step {
                let offset = Int(delta / step)
                textDocumentProxy.adjustTextPosition(byCharacterOffset: offset)
                lastSpacePanX += CGFloat(offset) * step
                triggerHaptic()
            }
        }
    }

    @objc private func onKeyLongPressed(_ gesture: UILongPressGestureRecognizer) {
        guard let button = gesture.view as? UIButton else { return }

        switch gesture.state {
        case .began:
            guard let options = secondaryCharsByTag[button.tag], !options.isEmpty else { return }
            triggerHaptic()
            showSecondaryPopup(above: button, options: options)
        case .changed:
            let pointInView = gesture.location(in: view)
            updateSecondarySelection(at: pointInView)
        case .ended:
            if secondaryOptionValues.indices.contains(secondarySelectedIndex) {
                let chosen = secondaryOptionValues[secondarySelectedIndex]
                triggerHaptic()
                handleKeyPress(KeyActionCharacter(value: chosen))
            }
            dismissSecondaryPopup()
        case .cancelled, .failed:
            dismissSecondaryPopup()
        default:
            break
        }
    }

    private func showSecondaryPopup(above anchor: UIButton, options: [String]) {
        dismissSecondaryPopup()
        let theme = engine.config.theme
        let highContrast = engine.config.highContrast

        let strip = UIStackView()
        strip.axis = .horizontal
        strip.spacing = 4
        strip.alignment = .fill
        strip.distribution = .fillEqually
        strip.isLayoutMarginsRelativeArrangement = true
        strip.layoutMargins = UIEdgeInsets(top: 4, left: 4, bottom: 4, right: 4)
        strip.backgroundColor = highContrast ? .black : UIColor(argb: theme.toolbarBackgroundArgb)
        strip.layer.cornerRadius = 10
        strip.layer.borderWidth = 2
        strip.layer.borderColor = (highContrast ? UIColor.yellow : UIColor(argb: theme.activeControlArgb)).cgColor
        strip.translatesAutoresizingMaskIntoConstraints = false

        var buttons: [UIButton] = []
        for option in options {
            let btn = UIButton(type: .system)
            btn.setTitle(option, for: .normal)
            btn.accessibilityLabel = option
            btn.titleLabel?.font = UIFont.systemFont(ofSize: 21, weight: .medium)
            btn.layer.cornerRadius = 7
            btn.widthAnchor.constraint(equalToConstant: 38).isActive = true
            btn.heightAnchor.constraint(equalToConstant: 42).isActive = true
            btn.addAction(UIAction { [weak self] _ in
                self?.triggerHaptic()
                self?.handleKeyPress(KeyActionCharacter(value: option))
                self?.dismissSecondaryPopup()
            }, for: .touchUpInside)
            buttons.append(btn)
            strip.addArrangedSubview(btn)
        }

        secondaryOptionButtons = buttons
        secondaryOptionValues = options
        secondarySelectedIndex = 0
        applySecondarySelectionStyles()

        view.addSubview(strip)
        let centerX = strip.centerXAnchor.constraint(equalTo: anchor.centerXAnchor)
        centerX.priority = .defaultHigh
        NSLayoutConstraint.activate([
            centerX,
            strip.leadingAnchor.constraint(greaterThanOrEqualTo: view.leadingAnchor, constant: 4),
            strip.trailingAnchor.constraint(lessThanOrEqualTo: view.trailingAnchor, constant: -4),
            strip.bottomAnchor.constraint(equalTo: anchor.topAnchor, constant: -6)
        ])
        secondaryPopupView = strip
    }

    private func updateSecondarySelection(at pointInView: CGPoint) {
        guard !secondaryOptionButtons.isEmpty else { return }
        var bestIndex = 0
        var bestDistance = CGFloat.greatestFiniteMagnitude

        for (index, btn) in secondaryOptionButtons.enumerated() {
            let frame = btn.convert(btn.bounds, to: view)
            if frame.minX...frame.maxX ~= pointInView.x {
                bestIndex = index
                break
            }
            let distance = abs(pointInView.x - frame.midX)
            if distance < bestDistance {
                bestDistance = distance
                bestIndex = index
            }
        }

        if bestIndex != secondarySelectedIndex {
            secondarySelectedIndex = bestIndex
            applySecondarySelectionStyles()
            triggerHaptic()
        }
    }

    private func applySecondarySelectionStyles() {
        let theme = engine.config.theme
        let highContrast = engine.config.highContrast
        for (index, btn) in secondaryOptionButtons.enumerated() {
            let isSelected = index == secondarySelectedIndex
            if highContrast {
                btn.backgroundColor = isSelected ? .yellow : UIColor(white: 0.1, alpha: 1.0)
                btn.setTitleColor(isSelected ? .black : .white, for: .normal)
            } else {
                btn.backgroundColor = isSelected ? UIColor(argb: theme.activeControlArgb) : UIColor(argb: theme.keyBackgroundArgb)
                btn.setTitleColor(
                    isSelected && theme == .neonCyber ? UIColor(argb: 0xFF0B0714) : (isSelected ? .white : UIColor(argb: theme.textArgb)),
                    for: .normal
                )
            }
        }
    }

    private func dismissSecondaryPopup() {
        secondaryPopupView?.removeFromSuperview()
        secondaryPopupView = nil
        secondaryOptionButtons.removeAll()
        secondaryOptionValues.removeAll()
        secondarySelectedIndex = 0
    }

    @objc private func onBackspaceDown() {
        handleKeyPress(KeyActionBackspace.shared)
        stopBackspaceRepeat()
        backspaceTimer = Timer.scheduledTimer(withTimeInterval: 0.4, repeats: false) { [weak self] _ in
            self?.backspaceTimer = Timer.scheduledTimer(withTimeInterval: 0.065, repeats: true) { [weak self] _ in
                self?.textDocumentProxy.deleteBackward()
            }
        }
    }

    @objc private func onBackspaceUp() {
        stopBackspaceRepeat()
    }

    private func stopBackspaceRepeat() {
        backspaceTimer?.invalidate()
        backspaceTimer = nil
    }

    private func handleKeyPress(_ action: KeyAction) {
        let previousShift = engine.currentLayout.shiftState
        let output = engine.onKeyPressed(action: action)

        switch output {
        case let commit as KeyOutputCommitText:
            textDocumentProxy.insertText(commit.text)
            if previousShift == .once && engine.currentLayout.shiftState == .off {
                renderKeyboard()
            }
        case is KeyOutputDeleteBackward:
            textDocumentProxy.deleteBackward()
        case is KeyOutputPerformEnter:
            textDocumentProxy.insertText("\n")
        case is KeyOutputSwitchSystemKeyboard:
            advanceToNextInputMode()
        case is KeyOutputLayoutChanged:
            renderKeyboard()
        default:
            break
        }
    }

    private func loadConfig() -> KeyboardConfig {
        let hasRandomKey = defaults.object(forKey: Self.keyRandomizationEnabled) != nil
        let randomizationEnabled = hasRandomKey ? defaults.bool(forKey: Self.keyRandomizationEnabled) : true
        let hasAutoKey = defaults.object(forKey: Self.keyAutoShuffle) != nil
        let autoShuffle = hasAutoKey ? defaults.bool(forKey: Self.keyAutoShuffle) : true
        let patternName = defaults.string(forKey: Self.keyPattern) ?? ShufflePattern.fullRandom.name
        let themeName = defaults.string(forKey: Self.keyTheme) ?? KeyboardTheme.midnight.name
        let rawCustomColors = defaults.string(forKey: Self.keyCustomColors) ?? ""
        let highContrast = defaults.bool(forKey: Self.keyHighContrast)
        let largeText = defaults.bool(forKey: Self.keyLargeText)
        let hasHapticKey = defaults.object(forKey: Self.keyHapticFeedback) != nil
        let hapticFeedback = hasHapticKey ? defaults.bool(forKey: Self.keyHapticFeedback) : true
        let showNumberRow = defaults.bool(forKey: Self.keyShowNumberRow)

        let pattern = ShufflePattern.entries.first(where: { $0.name == patternName }) ?? .fullRandom
        let theme = KeyboardTheme.entries.first(where: { $0.name == themeName }) ?? .midnight
        let keyColors = ColorCodec.shared.deserializeKeyColors(raw: rawCustomColors)

        return KeyboardConfig(
            randomizationEnabled: randomizationEnabled,
            autoShuffleOnOpen: autoShuffle,
            pattern: pattern,
            theme: theme,
            keyColors: keyColors,
            highContrast: highContrast,
            largeText: largeText,
            hapticFeedbackEnabled: hapticFeedback,
            showNumberRow: showNumberRow
        )
    }

    private func saveConfig(_ config: KeyboardConfig) {
        defaults.set(config.randomizationEnabled, forKey: Self.keyRandomizationEnabled)
        defaults.set(config.autoShuffleOnOpen, forKey: Self.keyAutoShuffle)
        defaults.set(config.pattern.name, forKey: Self.keyPattern)
        defaults.set(config.theme.name, forKey: Self.keyTheme)
        let serialized = ColorCodec.shared.serializeKeyColors(colors: config.keyColors)
        defaults.set(serialized, forKey: Self.keyCustomColors)
        defaults.set(config.highContrast, forKey: Self.keyHighContrast)
        defaults.set(config.largeText, forKey: Self.keyLargeText)
        defaults.set(config.hapticFeedbackEnabled, forKey: Self.keyHapticFeedback)
        defaults.set(config.showNumberRow, forKey: Self.keyShowNumberRow)
    }
}

private extension UIColor {
    convenience init(argb: Int64) {
        let a = CGFloat((argb >> 24) & 0xFF) / 255.0
        let r = CGFloat((argb >> 16) & 0xFF) / 255.0
        let g = CGFloat((argb >> 8) & 0xFF) / 255.0
        let b = CGFloat(argb & 0xFF) / 255.0
        self.init(red: r, green: g, blue: b, alpha: a)
    }
}
