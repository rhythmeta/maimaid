import SwiftUI

/// Draw the stroke behind the same glyph layout that the marquee scrolls.
nonisolated struct TitleOutlineRenderer: TextRenderer {
    let radius: CGFloat

    var displayPadding: EdgeInsets {
        EdgeInsets(top: radius, leading: radius, bottom: radius, trailing: radius)
    }

    func draw(layout: Text.Layout, in context: inout GraphicsContext) {
        var outline = context
        outline.addFilter(.colorMultiply(.black))
        outline.drawLayer { layer in
            for step in 0..<12 {
                let angle = CGFloat(step) * .pi / 6
                var offset = layer
                offset.translateBy(x: radius * cos(angle), y: radius * sin(angle))
                for line in layout { offset.draw(line) }
            }
        }
        for line in layout { context.draw(line) }
    }
}
