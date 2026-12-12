import CoreGraphics
import Foundation

/// Lays out the export's immutable filter snapshot with the same geometry as Android.
enum B50ExportFilterSummary {
    static func layout(
        filters: BestTableFilterSettings,
        theoretical: Bool,
        constantMode: Best50ConstantMode,
        labels: B50ExportLabels,
        measure: (String, CGFloat, Int) -> CGFloat
    ) -> B50ExportFilterLayout? {
        let groups = theoretical ? [] : Self.groups(filters)
        let mode = theoretical ? .version : constantMode
        guard theoretical || !groups.isEmpty || mode != .server else { return nil }
        let title = theoretical ? labels.theoreticalTitle
            : groups.isEmpty ? labels.configurationTitle : labels.filterTitle
        let modeLabel = switch mode {
        case .server: labels.defaultConstant
        case .fitted: labels.fittedConstant
        case .version: labels.versionConstant
        }
        return withoutActuallyEscaping(measure) { measure in
            let flow = TextFlow(measure: measure)
            let header = flow.layout([
                Run(text: title, size: 12, weight: 650),
                Run(text: modeLabel, tone: .secondary, gap: 16)
            ], startX: left, startBaseline: 251)
            var texts = header.texts
            var baseline = header.baseline
            if !groups.isEmpty {
                var cursor = left
                baseline += 25
                let groupRuns = groups.map { runs(for: $0, labels: labels) }
                let separateResults = groupRuns.reduce(CGFloat.zero) { $0 + flow.width($1) }
                    + groupGap * CGFloat(groups.count - 1) > contentWidth
                    && groups.contains { chartKeys.contains($0.key) }
                    && groups.contains { !chartKeys.contains($0.key) }
                var onResultRow = false
                for (group, runs) in zip(groups, groupRuns) {
                    if separateResults && !chartKeys.contains(group.key) && !onResultRow {
                        cursor = left
                        baseline += lineHeight
                        onResultRow = true
                    }
                    let gap = cursor > left ? groupGap : 0
                    if cursor > left && flow.width(runs) + gap > right - cursor {
                        cursor = left
                        baseline += lineHeight
                    } else {
                        cursor += gap
                    }
                    let result = flow.layout(runs, startX: cursor, startBaseline: baseline)
                    texts += result.texts
                    cursor = result.x
                    baseline = result.baseline
                }
            }
            return B50ExportFilterLayout(texts: texts, backgroundBottom: baseline + 16)
        }
    }

    private struct Value {
        let text: String
        var tone: B50ExportFilterTone = .primary
    }

    private struct Group {
        let key: String
        let values: [Value]
    }

    private static func runs(for group: Group, labels: B50ExportLabels) -> [Run] {
        [Run(text: labels.filterGroupLabels[group.key] ?? group.key, size: 9.5, tone: .secondary)]
            + group.values.enumerated().map { index, value in
                Run(
                    text: (index == 0 ? "" : " / ") + value.text,
                    tone: value.tone,
                    gap: index == 0 ? 8 : 0,
                    wrapInRemaining: index == 0
                )
            }
    }

    private static func groups(_ filters: BestTableFilterSettings) -> [Group] {
        [
            Group(key: "difficulty", values: values(
                filters.selectedDifficulties, order: difficultyOrder, transform: difficulty
            )),
            Group(key: "level", values: filters.hasLevelRangeFilter ? [Value(text: levelRange(filters))] : []),
            Group(key: "genre", values: values(filters.selectedCategories) { Value(text: $0) }),
            Group(key: "type", values: values(filters.selectedTypes, order: ["DX", "STD"]) {
                Value(text: ["standard", "std"].contains($0.lowercased()) ? "STD" : $0.uppercased())
            }),
            Group(key: "rank", values: values(filters.selectedRanks, order: rankOrder) {
                Value(text: $0.uppercased())
            }),
            Group(key: "stars", values: filters.selectedDXStars.filter(DXScoreStars.levels.contains).sorted().map {
                Value(text: "\($0) ★")
            }),
            Group(key: "fc", values: values(filters.selectedFC, order: ["AP+", "AP", "FC+", "FC"], transform: fc)),
            Group(key: "fs", values: values(
                filters.selectedFS, order: ["FDX+", "FDX", "FS+", "FS", "SYNC"], transform: fs
            ))
        ].filter { !$0.values.isEmpty }
    }

    private static func values(
        _ selection: Set<String>, order: [String] = [], transform: (String) -> Value
    ) -> [Value] {
        var seen: Set<String> = []
        return selection.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .map(transform)
            .filter { seen.insert($0.text).inserted }
            .sorted { first, second in
                let firstIndex = order.firstIndex(of: first.text) ?? .max
                let secondIndex = order.firstIndex(of: second.text) ?? .max
                return firstIndex == secondIndex ? first.text < second.text : firstIndex < secondIndex
            }
    }

    private static func levelRange(_ filters: BestTableFilterSettings) -> String {
        let format = FloatingPointFormatStyle<Double>.number.precision(.fractionLength(1))
            .grouping(.never).locale(Locale(identifier: "en_US_POSIX"))
        return "\(filters.minLevel.formatted(format)) – \(filters.maxLevel.formatted(format))"
    }

    private static func difficulty(_ value: String) -> Value {
        switch value.lowercased().filter({ !$0.isWhitespace && !":_-".contains($0) }) {
        case "basic": Value(text: "Basic", tone: .basic)
        case "advanced": Value(text: "Advanced", tone: .advanced)
        case "expert": Value(text: "Expert", tone: .expert)
        case "master": Value(text: "Master", tone: .master)
        case "remaster": Value(text: "Re:Master", tone: .remaster)
        default: Value(text: value)
        }
    }

    private static func fc(_ value: String) -> Value {
        let text = ThemeUtils.normalizeFC(value)
        let tone: B50ExportFilterTone = text.hasPrefix("AP") ? .ap : text.hasPrefix("FC") ? .fc : .primary
        return Value(text: text, tone: tone)
    }

    private static func fs(_ value: String) -> Value {
        let normalized = ThemeUtils.normalizeFS(value)
        let text = normalized == "S" ? "SYNC" : normalized
        let tone: B50ExportFilterTone = text.hasPrefix("FDX") ? .fdx
            : text.hasPrefix("FS") || text == "SYNC" ? .fs : .primary
        return Value(text: text, tone: tone)
    }

    private struct Run {
        let text: String
        var size: CGFloat = 11
        var weight: Int = 500
        var tone: B50ExportFilterTone = .primary
        var gap: CGFloat = 0
        var wrapInRemaining = false
    }

    private struct FlowResult {
        let texts: [B50ExportFilterText]
        // swiftlint:disable:next identifier_name
        let x: CGFloat
        let baseline: CGFloat
    }

    private struct Measurement: Hashable {
        let text: String
        let size: CGFloat
        let weight: Int
    }

    private final class TextFlow {
        private let measure: (String, CGFloat, Int) -> CGFloat
        private var measurements: [Measurement: CGFloat] = [:]

        init(measure: @escaping (String, CGFloat, Int) -> CGFloat) {
            self.measure = measure
        }

        private func width(_ text: String, size: CGFloat, weight: Int) -> CGFloat {
            let key = Measurement(text: text, size: size, weight: weight)
            if let cached = measurements[key] { return cached }
            let measured = measure(text, size, weight)
            let width = measured.isFinite && measured >= 0 ? measured : CGFloat(text.count) * size
            measurements[key] = width
            return width
        }

        func width(_ runs: [Run]) -> CGFloat {
            runs.enumerated().reduce(0) { result, pair in
                result + width(pair.element.text, size: pair.element.size, weight: pair.element.weight)
                    + (pair.offset == 0 ? 0 : pair.element.gap)
            }
        }

        // Keep the atomic-run and grapheme fallback paths together so they share cursor updates.
        // swiftlint:disable:next function_body_length
        func layout(_ runs: [Run], startX: CGFloat, startBaseline: CGFloat) -> FlowResult {
            var texts: [B50ExportFilterText] = []
            var cursor = startX
            var baseline = startBaseline
            func nextLine() {
                cursor = left
                baseline += lineHeight
            }
            func append(_ value: String, run: Run) -> CGFloat {
                let measured = width(value, size: run.size, weight: run.weight)
                let size = measured > contentWidth ? run.size * contentWidth / measured : run.size
                texts.append(B50ExportFilterText(
                    text: value, x: cursor, baseline: baseline, size: size, weight: run.weight, tone: run.tone
                ))
                return min(width(value, size: size, weight: run.weight), contentWidth)
            }
            for run in runs {
                let fullWidth = width(run.text, size: run.size, weight: run.weight)
                var gap = cursor > left ? run.gap : 0
                if fullWidth + gap <= right - cursor {
                    cursor += gap
                    cursor += append(run.text, run: run)
                    continue
                }
                if fullWidth <= contentWidth && !run.wrapInRemaining {
                    nextLine()
                    cursor += append(run.text, run: run)
                    continue
                }
                if gap >= right - cursor {
                    nextLine()
                    gap = 0
                }
                cursor += gap
                var chunk = ""
                for character in run.text {
                    let grapheme = String(character)
                    if !chunk.isEmpty && width(chunk + grapheme, size: run.size, weight: run.weight) > right - cursor {
                        cursor += append(chunk, run: run)
                        nextLine()
                        chunk = ""
                    }
                    if chunk.isEmpty && cursor > left
                        && width(grapheme, size: run.size, weight: run.weight) > right - cursor {
                        nextLine()
                    }
                    if chunk.isEmpty && width(grapheme, size: run.size, weight: run.weight) > contentWidth {
                        cursor += append(grapheme, run: run)
                    } else {
                        chunk += grapheme
                    }
                }
                if !chunk.isEmpty { cursor += append(chunk, run: run) }
            }
            return FlowResult(texts: texts, x: cursor, baseline: baseline)
        }
    }

    private static let left: CGFloat = 58
    private static let right: CGFloat = 1402
    private static let contentWidth = right - left
    private static let lineHeight: CGFloat = 22
    private static let groupGap: CGFloat = 25
    private static let chartKeys: Set<String> = ["difficulty", "level", "genre", "type"]
    private static let difficultyOrder = ["Basic", "Advanced", "Expert", "Master", "Re:Master"]
    private static let rankOrder = ["SSS+", "SSS", "SS+", "SS", "S+", "S", "AAA", "AA", "A", "BBB", "BB", "B", "C", "D"]
}
