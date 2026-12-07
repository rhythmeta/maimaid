import CoreGraphics

/// Native vector drawing inside SwiftUI's ImageRenderer, using the same baseline grid as Android.
struct B50ExportCanvas: ExportCanvas {
    let context: CGContext
    let document: B50ExportDocument
    let images: B50ExportImages
    let palette: B50ExportPalette
    var typography = B50ExportTypography()

    mutating func draw() {
        context.setFillColor(palette.background)
        context.fill(CGRect(x: 0, y: 0, width: B50ExportLayout.width, height: document.height))
        drawHeader()
        drawFilterSummary()
        drawHeaderRings()
        var top = document.sectionTop
        if !document.b15.isEmpty {
            drawSection(document.b15, title: document.labels.newTitle, isNew: true, top: top)
            top += B50ExportLayout.sectionHeight(document.b15.count)
        }
        if !document.b35.isEmpty {
            drawSection(document.b35, title: document.labels.oldTitle, isNew: false, top: top)
        }
        if document.entries.isEmpty {
            text(document.labels.noScores, x: 730, baseline: top + 90, size: 25, color: palette.secondary,
                 weight: 600, alignment: .center)
            text(document.labels.emptyDescription, x: 730, baseline: top + 128, size: 14, color: palette.secondary,
                 alignment: .center, maxWidth: B50ExportLayout.width - 88)
        }
        drawFooter(top: document.height - 78)
    }
}
