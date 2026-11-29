import CoreGraphics
import Foundation

extension ConstantTableExportCanvas {
    private var headerAccent: CGColor {
        document.settings.utageOnly
            ? B50ExportPalette.color(palette.dark ? "dba9bf" : "ab6c87")
            : palette.accent
    }

    mutating func drawHeader() {
        roundedRect(CGRect(x: 0, y: 0, width: 1460, height: document.headerHeight), color: palette.header)
        context.saveGState()
        context.clip(to: CGRect(x: 0, y: 0, width: 1460, height: document.headerHeight))
        let gradientColor: String
        if document.settings.utageOnly {
            gradientColor = palette.dark ? "392731" : "f2dfe7"
        } else {
            gradientColor = palette.dark ? "252b33" : "e8e8e8"
        }
        if let gradient = CGGradient(
            colorsSpace: B50ExportPalette.colorSpace,
            colors: [B50ExportPalette.color(gradientColor), palette.header] as CFArray,
            locations: [0, 1]
        ) {
            context.drawRadialGradient(
                gradient, startCenter: CGPoint(x: 1212, y: 116), startRadius: 0,
                endCenter: CGPoint(x: 1212, y: 116), endRadius: 1000,
                options: [.drawsAfterEndLocation]
            )
        }
        text(String(document.entries.count), x: 1414, baseline: 181, size: 205,
             color: alpha(headerAccent, 0.045), weight: 800, alignment: .right, tracking: -14)
        context.restoreGState()
        // Poster background rings intentionally extend beyond the header, behind all foreground.
        drawHeaderRings()
        text(document.labels.title, x: 43, baseline: 112, size: 64,
             color: palette.primary, weight: 750, tracking: -2, maxWidth: 700)
        text(document.labels.version, x: 44, baseline: 140, size: 10, color: palette.secondary)
        text(document.settings.utageOnly ? "UTAGE CHART CONSTANT" : "CHART CONSTANT",
             x: 1415, baseline: 47, size: 10,
             color: headerAccent,
             weight: 600, alignment: .right, tracking: 2.5)
        let rangeSize = min(94, 600 / max(1, measure(document.rangeLabel, size: 94, weight: 800)) * 94)
        text(document.rangeLabel, x: 1415, baseline: 135, size: rangeSize,
             color: palette.primary, weight: 800, alignment: .right, tracking: -3)
        line(from: CGPoint(x: 44, y: 165), to: CGPoint(x: 1416, y: 165), color: palette.line, width: 0.8)
        drawHeaderMetrics()
        if document.settings.includeScores {
            drawDistribution(title: document.labels.ranks, x: 580, width: 380,
                             buckets: rankBuckets(document.entries, includeUnplayed: false))
            drawDistribution(title: document.labels.combo, x: 1002, width: 194, buckets: comboBuckets())
            drawDistribution(title: document.labels.sync, x: 1222, width: 194, buckets: syncBuckets())
        } else {
            line(from: CGPoint(x: 514, y: 187), to: CGPoint(x: 514, y: 227), color: palette.line, width: 0.8)
            text(document.date, x: 546, baseline: 206, size: 30,
                 color: palette.primary, weight: 750, tracking: -0.8)
            text(document.labels.generated, x: 546, baseline: 226, size: 9, color: palette.secondary)
            drawDistribution(title: document.labels.types, x: 900, width: 516, buckets: typeBuckets())
        }
        drawFilters()
    }

    private mutating func drawHeaderMetrics() {
        circle(x: 49, y: 198, radius: 3.5, color: chartAccent)
        text(String(document.entries.count), x: 62, baseline: 206, size: 30,
             color: palette.primary, weight: 750, tracking: -1.2)
        text(document.labels.charts, x: 62, baseline: 226, size: 9, color: palette.secondary, maxWidth: 135)
        line(from: CGPoint(x: 200, y: 187), to: CGPoint(x: 200, y: 227), color: palette.line, width: 0.8)
        let count = document.sections.count
        text(count < 10 ? "0\(count)" : String(count),
             x: 231, baseline: 206, size: 30, color: palette.primary, weight: 750, tracking: -1.2)
        text(document.labels.groups, x: 231, baseline: 226, size: 9, color: palette.secondary, maxWidth: 105)
        line(from: CGPoint(x: 340, y: 187), to: CGPoint(x: 340, y: 227), color: palette.line, width: 0.8)
        let primary: String
        if document.settings.includeScores {
            let played = document.entries.filter { $0.achievement != nil }.count
            let percent = document.entries.isEmpty ? 0 : Double(played) * 100 / Double(document.entries.count)
            primary = number(percent, decimals: 1) + "%"
        } else {
            primary = String(Set(document.entries.map(\.songIdentifier)).count)
        }
        text(primary, x: 372, baseline: 206, size: 30, color: palette.primary, weight: 750, tracking: -1.2)
        text(document.settings.includeScores ? document.labels.played : document.labels.songs,
             x: 372, baseline: 226, size: 9, color: palette.secondary, maxWidth: 195)
    }

    private func drawHeaderRings() {
        context.setLineWidth(0.8)
        let rings: [(CGFloat, CGFloat)] = [(230, 0.15), (271, 0.1), (315, 0.06)]
        for (radius, opacity) in rings {
            context.setStrokeColor(alpha(headerAccent, opacity))
            context.strokeEllipse(in: CGRect(x: 1288 - radius, y: 80 - radius, width: radius * 2, height: radius * 2))
        }
    }

    private mutating func drawFilters() {
        guard !document.filterLines.isEmpty else { return }
        line(from: CGPoint(x: 44, y: 248), to: CGPoint(x: 1416, y: 248), color: palette.line, width: 0.8)
        text(document.labels.filters, x: 44, baseline: 280, size: 11,
             color: palette.primary, weight: 650, maxWidth: 150)
        let left = max(127, 44 + measure(document.labels.filters, size: 11, weight: 650) + 24)
        for (index, value) in document.filterLines.enumerated() {
            text(value, x: left, baseline: 280 + CGFloat(index) * 19, size: 10,
                 color: palette.secondary, weight: 500, maxWidth: 1416 - left)
        }
    }
}
