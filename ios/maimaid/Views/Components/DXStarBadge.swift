import SwiftUI

struct DXStarBadge: View {
    let stars: Int
    var font: Font = .caption.bold()
    var textHeight: CGFloat?

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ScoreTintBadge(
            text: "\(stars) ★",
            tint: Color(hex: ThemeUtils.dxStarBadgeHex(stars, highContrastOnLight: colorScheme == .light)),
            font: font,
            textHeight: textHeight
        )
    }
}
