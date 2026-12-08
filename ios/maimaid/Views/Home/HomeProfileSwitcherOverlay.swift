import SwiftUI

struct HomeProfileSwitcherOverlay: View {
    let source: UserProfile
    let sourceRating: Int?
    let selection: UserProfile?
    let selectionRating: Int?
    let options: [UserProfile]
    let cardFrame: CGRect
    let viewport: CGSize
    let selectionOffset: CGSize
    let isClosing: Bool
    let reveal: CGFloat
    let flight: CGFloat
    let errorMessage: String?
    let drag: HomeProfileSwitcherDrag
    let onAppear: (Bool) -> Void
    let onClose: () -> Void
    let onSelect: (UserProfile) -> Void
    let onFlightAppear: () -> Void

    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let placement = HomeProfileSwitcherPlacement(anchor: cardFrame, viewport: viewport)
        let opacity = Double(min(1, max(0, reveal)))
        let dimOpacity = colorScheme == .dark ? 0.60 : 0.30

        ZStack(alignment: .topLeading) {
            Button(action: onClose) {
                Rectangle().fill(.black.opacity(dimOpacity * opacity))
                    .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .ignoresSafeArea()
            .accessibilityHidden(true)

            HomeProfileSwitcherOptions(
                profiles: options,
                placement: placement,
                sourceFrame: cardFrame,
                reveal: reveal,
                isClosing: isClosing,
                switchedID: selection?.id,
                errorMessage: errorMessage,
                drag: drag,
                onSelect: onSelect
            )

            ProfileCardView(
                profile: source,
                rating: sourceRating,
                action: onClose,
                accessory: isClosing && selection == nil ? .switchProfile : .current,
                shadowOpacity: 0.02 + 0.14 * opacity
            )
            .frame(width: cardFrame.width)
            .offset(x: cardFrame.minX, y: cardFrame.minY)
            .accessibilityHint(Text(.HomeProfileSwitch.homeProfileSwitchDismiss))

            if let selection {
                HomeProfileFlyingCard(
                    progress: flight,
                    profile: selection,
                    rating: selectionRating,
                    launchOffset: selectionOffset,
                    destination: cardFrame,
                    reduceMotion: reduceMotion
                )
                .onAppear(perform: onFlightAppear)
                .transition(.identity)
            }
        }
        .frame(width: viewport.width, height: viewport.height, alignment: .topLeading)
        .accessibilityAction(.escape, onClose)
        .onAppear { onAppear(placement.opensAbove) }
    }
}
