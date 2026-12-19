import SwiftUI
import RandomKeyShared

@main
struct RandomKeyHostApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
        }
    }
}

struct ContentView: View {
    private static let suiteName = "group.es.halfam.kaiboard.shared"

    @AppStorage("randomization_enabled", store: UserDefaults(suiteName: suiteName))
    private var randomizationEnabled: Bool = true

    @AppStorage("auto_shuffle_on_open", store: UserDefaults(suiteName: suiteName))
    private var autoShuffleOnOpen: Bool = true

    @AppStorage("shuffle_pattern", store: UserDefaults(suiteName: suiteName))
    private var shufflePattern: String = "FULL_RANDOM"

    @AppStorage("keyboard_theme", store: UserDefaults(suiteName: suiteName))
    private var keyboardTheme: String = "MIDNIGHT"

    @AppStorage("custom_key_colors", store: UserDefaults(suiteName: suiteName))
    private var rawKeyColors: String = ""

    @AppStorage("high_contrast", store: UserDefaults(suiteName: suiteName))
    private var highContrast: Bool = false

    @AppStorage("large_text", store: UserDefaults(suiteName: suiteName))
    private var largeText: Bool = false

    @AppStorage("haptic_feedback", store: UserDefaults(suiteName: suiteName))
    private var hapticFeedbackEnabled: Bool = true

    @AppStorage("show_number_row", store: UserDefaults(suiteName: suiteName))
    private var showNumberRow: Bool = false

    @State private var selectedLetter: String = "a"
    @State private var selectedFormat: ColorFormat = .hex
    @State private var colorInputText: String = "#3B82F6"
    @State private var inputError: String?
    @State private var sampleText: String = ""

    private var keyColors: [String: Int64] {
        let map = ColorCodec.shared.deserializeKeyColors(raw: rawKeyColors)
        var result: [String: Int64] = [:]
        for (k, v) in map {
            result[k] = v.int64Value
        }
        return result
    }

    private var activeTheme: KeyboardTheme {
        KeyboardTheme.entries.first(where: { $0.name == keyboardTheme }) ?? .midnight
    }

    private var currentArgb: Int64 {
        keyColors[selectedLetter] ?? activeTheme.keyBackgroundArgb
    }

    private let paletteColumns = Array(repeating: GridItem(.flexible(), spacing: 6), count: 6)

    var body: some View {
        TabView {
            setupTab
                .tabItem { Label("Setup", systemImage: "keyboard") }

            shuffleTab
                .tabItem { Label("Shuffle", systemImage: "shuffle") }

            colorsTab
                .tabItem { Label("Colors", systemImage: "paintpalette") }

            accessibilityTab
                .tabItem { Label("Access", systemImage: "figure.walk.circle") }
        }
        .onAppear {
            colorInputText = ColorCodec.shared.format(argb: currentArgb, format: .hex)
        }
    }

    private var setupTab: some View {
        NavigationView {
            Form {
                Section(header: Text("Test Area")) {
                    TextField("Tap here to test — use toolbar to shuffle or change theme", text: $sampleText)
                }

                Section(header: Text("Setup")) {
                    Text("1. Open Settings > General > Keyboard > Keyboards")
                    Text("2. Tap Add New Keyboard and choose Kaiboard")
                    Text("3. Switch to Kaiboard using the globe key")
                }

                Section(header: Text("Quick Tips")) {
                    Text("Long-press vowels, n, c, ?, ! for accents")
                    Text("Swipe horizontally on Space to move the cursor")
                }
            }
            .navigationTitle("Kaiboard")
        }
    }

    private var shuffleTab: some View {
        NavigationView {
            Form {
                Section(header: Text("Randomization Behavior")) {
                    Toggle("Randomize keyboard", isOn: $randomizationEnabled)
                    Toggle("Auto-shuffle on keyboard open", isOn: $autoShuffleOnOpen)
                        .disabled(!randomizationEnabled)
                    Toggle("Show number row (1–0)", isOn: $showNumberRow)
                }

                Section(header: Text("Shuffle Pattern")) {
                    Picker("Pattern", selection: $shufflePattern) {
                        ForEach(ShufflePattern.entries, id: \.name) { item in
                            Text(item.displayName).tag(item.name)
                        }
                    }
                    .pickerStyle(.inline)
                    .disabled(!randomizationEnabled)
                }
            }
            .navigationTitle("Shuffle")
        }
    }

    private var colorsTab: some View {
        NavigationView {
            Form {
                Section(header: Text("Key Color Theme")) {
                    Picker("Theme", selection: $keyboardTheme) {
                        ForEach(KeyboardTheme.entries, id: \.name) { item in
                            Text(item.displayName).tag(item.name)
                        }
                    }
                }

                Section(header: Text("Per-Letter Colors")) {
                    letterGrid

                    HStack(spacing: 12) {
                        Text(selectedLetter.uppercased())
                            .font(.title2.bold())
                            .frame(width: 52, height: 52)
                            .background(Color(argb: currentArgb))
                            .foregroundColor(Color(argb: ColorCodec.shared.contrastingTextArgb(backgroundArgb: currentArgb, surfaceArgb: activeTheme.backgroundArgb)))
                            .cornerRadius(10)

                        VStack(alignment: .leading, spacing: 2) {
                            Text(ColorCodec.shared.format(argb: currentArgb, format: .hex))
                            Text(ColorCodec.shared.format(argb: currentArgb, format: .rgb))
                            Text(ColorCodec.shared.format(argb: currentArgb, format: .argb))
                            Text(ColorCodec.shared.format(argb: currentArgb, format: .hsl))
                        }
                        .font(.caption.monospaced())
                    }

                    Picker("Format", selection: $selectedFormat) {
                        ForEach(ColorFormat.entries, id: \.self) { fmt in
                            Text(fmt.label).tag(fmt)
                        }
                    }
                    .pickerStyle(.segmented)

                    formatEditor

                    Text("Extended Palette (36 colors)")
                        .font(.caption)
                        .foregroundColor(.secondary)

                    LazyVGrid(columns: paletteColumns, spacing: 6) {
                        ForEach(ColorCodec.shared.EXTENDED_PALETTE, id: \.int64Value) { num in
                            let argb = num.int64Value
                            RoundedRectangle(cornerRadius: 8)
                                .fill(Color(argb: argb))
                                .frame(height: 30)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 8)
                                        .stroke(argb == currentArgb ? Color.primary : Color.clear, lineWidth: 2)
                                )
                                .accessibilityLabel("Color \(ColorCodec.shared.argbToHex(argb: argb, includeAlpha: false))")
                                .onTapGesture {
                                    setColor(argb)
                                }
                        }
                    }

                    HStack {
                        Button("Reset Letter") {
                            var updated = keyColors
                            updated.removeValue(forKey: selectedLetter)
                            saveKeyColors(updated)
                        }
                        Spacer()
                        Button("Reset All", role: .destructive) {
                            saveKeyColors([:])
                        }
                    }
                }
            }
            .navigationTitle("Colors")
        }
    }

    private var accessibilityTab: some View {
        NavigationView {
            Form {
                Section(header: Text("Accessibility")) {
                    Toggle("High contrast keys & borders", isOn: $highContrast)
                    Toggle("Large keys & text", isOn: $largeText)
                    Toggle("Haptic feedback on key press", isOn: $hapticFeedbackEnabled)
                }
            }
            .navigationTitle("Accessibility")
        }
    }

    private var letterGrid: some View {
        let letters = Keysets.shared.LETTERS
        let rows = [
            Array(letters[0..<10]),
            Array(letters[10..<20]),
            Array(letters[20..<27])
        ]
        return VStack(spacing: 4) {
            ForEach(rows.indices, id: \.self) { rowIdx in
                HStack(spacing: 4) {
                    ForEach(rows[rowIdx], id: \.self) { letter in
                        let bg = keyColors[letter] ?? activeTheme.keyBackgroundArgb
                        let fg = ColorCodec.shared.contrastingTextArgb(backgroundArgb: bg, surfaceArgb: activeTheme.backgroundArgb)
                        Text(letter.uppercased())
                            .font(.caption.bold())
                            .frame(maxWidth: .infinity, minHeight: 32)
                            .background(Color(argb: bg))
                            .foregroundColor(Color(argb: fg))
                            .cornerRadius(6)
                            .overlay(
                                RoundedRectangle(cornerRadius: 6)
                                    .stroke(selectedLetter == letter ? Color.accentColor : Color.clear, lineWidth: 2)
                            )
                            .accessibilityLabel("Letter \(letter.uppercased())")
                            .onTapGesture {
                                selectedLetter = letter
                                colorInputText = ColorCodec.shared.format(argb: currentArgb, format: .hex)
                            }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private var formatEditor: some View {
        switch selectedFormat {
        case .hex:
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    TextField("#RRGGBB, #AARRGGBB, rgb(...), hsl(...)", text: $colorInputText)
                        .textFieldStyle(.roundedBorder)
                        .autocapitalization(.none)
                    Button("Apply") {
                        if let parsed = ColorCodec.shared.parseColor(raw: colorInputText)?.int64Value {
                            inputError = nil
                            setColor(parsed)
                        } else {
                            inputError = "Invalid color format"
                        }
                    }
                }
                if let err = inputError {
                    Text(err).font(.caption).foregroundColor(.red)
                }
            }
        case .rgb:
            rgbSliders(includeAlpha: false)
        case .argb:
            rgbSliders(includeAlpha: true)
        case .hsl:
            hslSliders
        default:
            EmptyView()
        }
    }

    private func rgbSliders(includeAlpha: Bool) -> some View {
        let rgba = ColorCodec.shared.argbToRgba(argb: currentArgb)
        return VStack(spacing: 6) {
            if includeAlpha {
                channelSlider("A", value: Double(rgba.a), range: 0...255) { a in
                    setColor(ColorCodec.shared.rgbaToArgb(a: Int32(a), r: rgba.r, g: rgba.g, b: rgba.b))
                }
            }
            channelSlider("R", value: Double(rgba.r), range: 0...255) { r in
                setColor(ColorCodec.shared.rgbaToArgb(a: includeAlpha ? rgba.a : 255, r: Int32(r), g: rgba.g, b: rgba.b))
            }
            channelSlider("G", value: Double(rgba.g), range: 0...255) { g in
                setColor(ColorCodec.shared.rgbaToArgb(a: includeAlpha ? rgba.a : 255, r: rgba.r, g: Int32(g), b: rgba.b))
            }
            channelSlider("B", value: Double(rgba.b), range: 0...255) { b in
                setColor(ColorCodec.shared.rgbaToArgb(a: includeAlpha ? rgba.a : 255, r: rgba.r, g: rgba.g, b: Int32(b)))
            }
        }
    }

    private var hslSliders: some View {
        let hsl = ColorCodec.shared.argbToHsl(argb: currentArgb)
        return VStack(spacing: 6) {
            channelSlider("H°", value: Double(hsl.h), range: 0...360) { h in
                setColor(ColorCodec.shared.hslToArgb(h: Float(h), s: hsl.s, l: hsl.l, a: hsl.a))
            }
            channelSlider("S%", value: Double(hsl.s), range: 0...100) { s in
                setColor(ColorCodec.shared.hslToArgb(h: hsl.h, s: Float(s), l: hsl.l, a: hsl.a))
            }
            channelSlider("L%", value: Double(hsl.l), range: 0...100) { l in
                setColor(ColorCodec.shared.hslToArgb(h: hsl.h, s: hsl.s, l: Float(l), a: hsl.a))
            }
        }
    }

    private func channelSlider(
        _ label: String,
        value: Double,
        range: ClosedRange<Double>,
        onChange: @escaping (Double) -> Void
    ) -> some View {
        HStack {
            Text(label).font(.caption.monospaced()).frame(width: 28, alignment: .leading)
            Slider(value: Binding(get: { value }, set: { onChange($0) }), in: range, step: 1)
            Text("\(Int(value))").font(.caption.monospaced()).frame(width: 34, alignment: .trailing)
        }
    }

    private func setColor(_ argb: Int64) {
        var updated = keyColors
        updated[selectedLetter] = argb
        saveKeyColors(updated)
        colorInputText = ColorCodec.shared.format(argb: argb, format: .hex)
    }

    private func saveKeyColors(_ map: [String: Int64]) {
        var kotlinMap: [String: KotlinLong] = [:]
        for (k, v) in map {
            kotlinMap[k] = KotlinLong(value: v)
        }
        rawKeyColors = ColorCodec.shared.serializeKeyColors(colors: kotlinMap)
    }
}

private extension Color {
    init(argb: Int64) {
        let a = Double((argb >> 24) & 0xFF) / 255.0
        let r = Double((argb >> 16) & 0xFF) / 255.0
        let g = Double((argb >> 8) & 0xFF) / 255.0
        let b = Double(argb & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: a)
    }
}
