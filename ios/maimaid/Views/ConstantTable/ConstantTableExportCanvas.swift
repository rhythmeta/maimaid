import CoreGraphics

/// Native vector drawing using the same logical coordinates as the Android poster.
struct ConstantTableExportCanvas: ExportCanvas {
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
        for (section, frame) in zip(document.sections, document.sectionFrames) {
            let rowTop = document.sectionTop + frame.minY
            if frame.minX == 0 {
                line(from: CGPoint(x: 44, y: rowTop), to: CGPoint(x: 1416, y: rowTop), color: palette.line, width: 0.8)
            }
            context.saveGState()
            context.translateBy(x: frame.minX, y: 0)
            drawSection(section, top: rowTop, height: frame.height)
            context.restoreGState()
            top = rowTop + frame.height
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
}
