import SwiftUI

struct HomeProfileSwitcherOverlay: View {
    let source: UserProfile
    let sourceRating: Int?
    let selection: UserProfile?
    let selectionRating: Int?
    let options: [UserProfile]
    let cardFrame: CGRect
    let viewport: CGSize
    let selectionOrigin: CGRect
    let isClosing: Bool
    let reveal: CGFloat
    let flight: CGFloat
    let errorMessage: String?
    let onAppear: (Bool) -> Void
    let onClose: () -> Void
    let onSelect: (UserProfile, CGRect) -> Void
    let onFlightAppear: () -> Void

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let placement = HomeProfileSwitcherPlacement(anchor: cardFrame, viewport: viewport)
        let opacity = Double(min(1, max(0, reveal)))

        ZStack(alignment: .topLeading) {
            Button(action: onClose) {
                Rectangle().fill(.black.opacity(0.22 * opacity))
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .ignoresSafeArea()
            .accessibilityHidden(true)

            HomeProfileSwitcherOptions(
                profiles: options,
                placement: placement,
                reveal: reveal,
                isClosing: isClosing,
                switchedID: selection?.id,
                errorMessage: errorMessage,
                onSelect: onSelect
            )

            ProfileCardView(
                profile: source,
                rating: sourceRating,
                action: onClose,
                accessory: isClosing && selection == nil ? .switchProfile : .current
            )
            .frame(width: cardFrame.width)
            .shadow(color: .black.opacity(0.14 * opacity), radius: 12, y: 5)
            .offset(x: cardFrame.minX, y: cardFrame.minY)
            .accessibilityHint(Text(.HomeProfileSwitch.homeProfileSwitchDismiss))

            if let selection {
                HomeProfileFlyingCard(
                    progress: flight,
                    profile: selection,
                    rating: selectionRating,
                    origin: selectionOrigin,
                    destination: cardFrame,
                    reduceMotion: reduceMotion
                )
                .onAppear(perform: onFlightAppear)
                .transition(.identity)
            }
        }
        .frame(width: viewport.width, height: viewport.height, alignment: .topLeading)
        .coordinateSpace(.named("homeProfileSwitcher"))
        .accessibilityAction(.escape, onClose)
        .onAppear { onAppear(placement.opensAbove) }
    }
}
