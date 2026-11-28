import Foundation
import CoreGraphics
import CoreText

/// Native vector drawing inside SwiftUI's ImageRenderer, using the same baseline grid as Android.
struct B50ExportCanvas {
    let context: CGContext
    let document: B50ExportDocument
    let images: B50ExportImages
    let palette: B50ExportPalette
    var fonts: [String: CTFont] = [:]

    mutating func draw() {
        context.setFillColor(palette.background)
        context.fill(CGRect(x: 0, y: 0, width: B50ExportLayout.width, height: document.height))
        drawHeader()
        var top = B50ExportLayout.headerHeight + (document.entries.isEmpty ? 0 : 24)
        if !document.b15.isEmpty {
            drawSection(document.b15, title: document.labels.newTitle, isNew: true, top: top)
            top += B50ExportLayout.sectionHeight(document.b15.count)
        }
        if !document.b35.isEmpty {
            drawSection(document.b35, title: document.labels.oldTitle, isNew: false, top: top)
        }
        if document.entries.isEmpty {
            text(document.labels.noScores, x: 730, baseline: 310, size: 25, color: palette.secondary,
                 weight: 600, alignment: .center)
            text(document.labels.emptyDescription, x: 730, baseline: 348, size: 14, color: palette.secondary,
                 alignment: .center, maxWidth: B50ExportLayout.width - 88)
        }
        drawFooter(top: document.height - 78)
    }

    mutating func font(size: CGFloat, weight: Int) -> CTFont {
        let key = "\(size)-\(weight)"
        if let font = fonts[key] { return font }
        let descriptor = CTFontDescriptorCreateWithAttributes([
            kCTFontNameAttribute: "Sora-Regular",
            kCTFontVariationAttribute: [NSNumber(value: 0x77676874): NSNumber(value: weight)]
        ] as CFDictionary)
        let font = CTFontCreateWithFontDescriptor(descriptor, size, nil)
        fonts[key] = font
        return font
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
