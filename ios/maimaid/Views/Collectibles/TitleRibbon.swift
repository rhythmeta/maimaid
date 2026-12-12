import SwiftUI

struct TitleRibbon: View {
    let item: Collectible
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.dynamicTypeSize) private var typeSize
    @ScaledMetric(relativeTo: .body) private var height = 34.0

    var body: some View {
        let palette = TitleRibbonPalette.palette(for: item.rare)
        let unit = height / 25
        Group {
            if reduceMotion || typeSize.isAccessibilitySize {
                Text(item.displayName).font(.body.bold()).multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.vertical, unit * 3)
            } else {
                MarqueeText(text: item.displayName, font: .body, fontWeight: .bold, color: .white, alignment: .center)
                    .frame(height: unit * 18)
            }
        }
        .foregroundStyle(.white)
        .textRenderer(TitleOutlineRenderer(radius: 1.05 * unit))
        .padding(.horizontal)
        .frame(maxWidth: .infinity, minHeight: unit * 18)
        .background(palette.face, in: .capsule)
        .padding(unit * 2)
        .background(palette.rim, in: .capsule)
        .padding(.bottom, unit * 3)
        .background(palette.shadow, in: .capsule)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(item.displayName)
        .accessibilityValue(Text((item.rare ?? .normal).label))
    }
}
