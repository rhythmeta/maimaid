import Foundation
import CoreGraphics
import CoreText

/// Native vector drawing using the same logical coordinates as the Android poster.
struct ConstantTableExportCanvas {
    let context: CGContext
    let document: ConstantTableExportDocument
    let images: ConstantTableExportImages
    let palette: B50ExportPalette
    var typography = B50ExportTypography()

    var green: CGColor { B50ExportPalette.color(palette.dark ? "91b39f" : "75a18e") }
    var utage: CGColor { B50ExportPalette.color(palette.dark ? "e295ba" : "be658f") }
    var chartAccent: CGColor { document.settings.utageOnly ? utage : green }

    mutating func draw() {
        roundedRect(CGRect(x: 0, y: 0, width: ConstantTableExportLayout.width, height: document.height),
                    color: palette.background)
        drawHeader()
        var top = document.sectionTop
        for section in document.sections {
            drawSection(section, top: top)
            top += ConstantTableExportLayout.sectionHeight(
                count: section.entries.count, includesScores: document.settings.includeScores
            )
        }
        if document.sections.isEmpty {
            text(document.labels.empty, x: 730, baseline: top + 85, size: 18,
                 color: palette.secondary, alignment: .center)
            top += 195
        }
        drawFooter(top: top)
    }

    mutating func drawFooter(top: CGFloat) {
        line(from: CGPoint(x: 44, y: top + 5), to: CGPoint(x: 1416, y: top + 5), color: palette.line, width: 0.8)
        text("made with maimaid", x: 44, baseline: top + 41, size: 12,
             color: palette.accent, weight: 650, tracking: 0.2)
        text("DESIGNED BY SHIKOCHIN", x: 44, baseline: top + 59, size: 7.5,
             color: palette.secondary, weight: 500, tracking: 2)
        text(document.labels.version, x: 1416, baseline: top + 40, size: 9,
             color: palette.secondary, weight: 500, alignment: .right)
        text(document.date, x: 1416, baseline: top + 58, size: 8,
             color: palette.subtle, weight: 500, alignment: .right, tracking: 0.8)
    }

    mutating func font(size: CGFloat, weight: Int) -> CTFont {
        typography.font(size: size, weight: weight)
    }

    mutating func makeLine(
        _ value: String, size: CGFloat, color: CGColor, weight: Int = 400, tracking: CGFloat = 0
    ) -> CTLine {
        let attributes: [NSAttributedString.Key: Any] = [
            NSAttributedString.Key(kCTFontAttributeName as String): font(size: size, weight: weight),
            NSAttributedString.Key(kCTForegroundColorAttributeName as String): color,
            NSAttributedString.Key(kCTKernAttributeName as String): tracking
        ]
        return CTLineCreateWithAttributedString(NSAttributedString(string: value, attributes: attributes))
    }

    mutating func measure(_ value: String, size: CGFloat, weight: Int = 400, tracking: CGFloat = 0) -> CGFloat {
        let line = makeLine(value, size: size, color: palette.primary, weight: weight, tracking: tracking)
        return CGFloat(CTLineGetTypographicBounds(line, nil, nil, nil))
    }

    mutating func inkBounds(_ value: String, size: CGFloat, weight: Int) -> CGRect {
        let line = makeLine(value, size: size, color: palette.primary, weight: weight)
        return CTLineGetBoundsWithOptions(line, .useGlyphPathBounds)
    }

    mutating func text(
        _ value: String, x positionX: CGFloat, baseline: CGFloat, size: CGFloat, color: CGColor,
        weight: Int = 400, alignment: B50ExportTextAlignment = .left, tracking: CGFloat = 0,
        maxWidth: CGFloat? = nil, gradient: [CGColor]? = nil
    ) {
        guard maxWidth == nil || (maxWidth ?? 0) > 0 else { return }
        var line = makeLine(value, size: size, color: color, weight: weight, tracking: tracking)
        if let maxWidth, CTLineGetTypographicBounds(line, nil, nil, nil) > maxWidth {
            let token = makeLine("…", size: size, color: color, weight: weight)
            guard let truncated = CTLineCreateTruncatedLine(line, Double(maxWidth), .end, token) else { return }
            line = truncated
        }
        let width = CGFloat(CTLineGetTypographicBounds(line, nil, nil, nil))
        let left = switch alignment {
        case .right: positionX - width
        case .center: positionX - width / 2
        default: positionX
        }
        context.saveGState()
        context.translateBy(x: left, y: baseline)
        context.scaleBy(x: 1, y: -1)
        context.textMatrix = .identity
        context.textPosition = .zero
        if let gradient, let shading = CGGradient(
            colorsSpace: B50ExportPalette.colorSpace, colors: gradient as CFArray, locations: nil
        ) {
            context.setTextDrawingMode(.clip)
            CTLineDraw(line, context)
            context.drawLinearGradient(
                shading, start: CGPoint(x: 0, y: size * 0.9), end: CGPoint(x: max(width, 1), y: 0),
                options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
            )
        } else {
            CTLineDraw(line, context)
        }
        context.restoreGState()
    }

    func roundedRect(_ rect: CGRect, color: CGColor, radius: CGFloat = 0) {
        context.setFillColor(color)
        context.addPath(CGPath(roundedRect: rect, cornerWidth: radius, cornerHeight: radius, transform: nil))
        context.fillPath()
    }

    func circle(x positionX: CGFloat, y positionY: CGFloat, radius: CGFloat, color: CGColor) {
        context.setFillColor(color)
        context.fillEllipse(in: CGRect(
            x: positionX - radius, y: positionY - radius, width: radius * 2, height: radius * 2
        ))
    }

    func line(from: CGPoint, to end: CGPoint, color: CGColor, width: CGFloat = 1) {
        context.setStrokeColor(color)
        context.setLineWidth(width)
        context.move(to: from)
        context.addLine(to: end)
        context.strokePath()
    }

    func drawImage(_ image: CGImage, in rect: CGRect, radius: CGFloat) {
        context.saveGState()
        context.addPath(CGPath(roundedRect: rect, cornerWidth: radius, cornerHeight: radius, transform: nil))
        context.clip()
        let scale = max(rect.width / CGFloat(image.width), rect.height / CGFloat(image.height))
        context.interpolationQuality = .high
        context.translateBy(x: rect.midX, y: rect.midY)
        context.scaleBy(x: scale, y: -scale)
        context.draw(image, in: CGRect(x: -CGFloat(image.width) / 2, y: -CGFloat(image.height) / 2,
                                      width: CGFloat(image.width), height: CGFloat(image.height)))
        context.restoreGState()
    }

    func alpha(_ color: CGColor, _ value: CGFloat) -> CGColor { color.copy(alpha: value) ?? color }

    func number(_ value: Double, decimals: Int) -> String {
        value.formatted(
            .number.precision(.fractionLength(decimals)).grouping(.never).locale(Locale(identifier: "en_US_POSIX"))
        )
    }
}
