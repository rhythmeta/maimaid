import SwiftUI

struct HomeProfileSwitcherOptions: View {
    let profiles: [UserProfile]
    let placement: HomeProfileSwitcherPlacement
    let reveal: CGFloat
    let isClosing: Bool
    let switchedID: UUID?
    let errorMessage: String?
    let onSelect: (UserProfile, CGRect) -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var contentHeight: CGFloat?

    var body: some View {
        let frame = placement.optionsFrame(contentHeight: contentHeight)
        let travel = min(104, frame.height) * (placement.opensAbove ? 1 : -1)

        ScrollView {
            LazyVStack(spacing: 8) {
                if let errorMessage {
                    VStack(alignment: .leading) {
                        Text(.HomeProfileSwitch.homeProfileSwitchFailed).font(.headline)
                        Text(errorMessage).font(.footnote)
                    }
                    .padding()
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(.background, in: .rect(cornerRadius: 16))
                }

                ForEach(profiles) { profile in
                    HomeProfileSwitcherChoice(profile: profile, onSelect: onSelect)
                        .opacity(switchedID == profile.id ? 0 : 1)
                        .accessibilityHidden(switchedID == profile.id)
                }
            }
        }
        .onScrollGeometryChange(for: CGFloat.self) { $0.contentSize.height } action: { _, height in
            if height > 0 { contentHeight = height }
        }
        .defaultScrollAnchor(placement.opensAbove ? .bottom : .top, for: .alignment)
        .scrollBounceBehavior(.basedOnSize)
        .scrollIndicators(.hidden)
        .frame(width: frame.width, height: frame.height)
        .offset(y: reduceMotion ? 0 : travel * (1 - reveal))
        .opacity(Double(min(1, max(0, reveal))))
        .frame(width: frame.width, height: frame.height)
        .clipped()
        .contentShape(.rect)
        .offset(x: frame.minX, y: frame.minY)
        .allowsHitTesting(!isClosing)
        .accessibilityHidden(isClosing)
    }
}
