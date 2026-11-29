import CoreGraphics

extension B50ExportCanvas {
    mutating func drawFilterSummary() {
        guard let summary = document.filterSummary else { return }
        line(from: CGPoint(x: 44, y: summary.top), to: CGPoint(x: B50ExportLayout.width - 44, y: summary.top),
             color: alpha(palette.accent, 0.17))
        for run in summary.texts {
            var value = run.text
            var left = run.x
            let separator = " / "
            if value.hasPrefix(separator) {
                text(separator, x: left, baseline: run.baseline, size: run.size,
                     color: palette.primary, weight: run.weight)
                left += measure(separator, size: run.size, weight: run.weight)
                value.removeFirst(separator.count)
            }
            text(value, x: left, baseline: run.baseline, size: run.size,
                 color: filterColor(run.tone), weight: run.weight)
        }
    }

    private func filterColor(_ tone: B50ExportFilterTone) -> CGColor {
        switch tone {
        case .primary: palette.primary
        case .secondary: palette.secondary
        default:
            Self.filterAccentColors[tone].map(B50ExportPalette.color) ?? palette.primary
        }
    }

    private static let filterAccentColors: [B50ExportFilterTone: String] = [
        .basic: "4eae79", .advanced: "b58b3c", .expert: "d67580",
        .master: "9d7bcc", .remaster: "ad91c5", .ap: "b49a5c",
        .fc: "79a57b", .fdx: "c68e49", .fs: "879fbd"
    ]
}
