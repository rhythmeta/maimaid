import SwiftData
import SwiftUI

struct HomeProfileSwitcher<Content: View>: View {
    @Binding var isSwitchingProfile: Bool
    let profiles: [UserProfile]
    let activeProfile: UserProfile?
    let rating: Int
    let onEdit: () -> Void
    @ViewBuilder var content: Content

    @Environment(\.modelContext) private var modelContext
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var source: UserProfile?
    @State private var sourceRating: Int?
    @State private var selection: UserProfile?
    @State private var selectionOrigin: CGRect = .zero
    @State private var isClosing = false
    @State private var reveal: CGFloat = 0
    @State private var flight: CGFloat = 0
    @State private var longPressFeedback = false
    @State private var errorMessage: String?

    var body: some View {
        let card = ProfileCardView(
            profile: activeProfile,
            rating: rating,
            action: edit,
            switchAction: switchAction,
            longPressAction: longPressAction
        )
        let selectionRating = selection.map { profile in
            profile.id == activeProfile?.id ? rating : max(0, profile.playerRating)
        }
        let dashboard = ScrollView(.vertical) {
            VStack(spacing: 16) {
                card.anchorPreference(key: HomeProfileCardAnchor.self, value: .bounds) { anchor in
                    Optional(anchor)
                }
                content
            }
            .padding(16)
        }
        return dashboard
            .scrollDisabled(source != nil)
            .accessibilityHidden(source != nil)
            .overlayPreferenceValue(HomeProfileCardAnchor.self) { anchor in
                if let anchor, let source {
                    GeometryReader { proxy in
                        HomeProfileSwitcherOverlay(
                            source: source,
                            sourceRating: sourceRating,
                            selection: selection,
                            selectionRating: selectionRating,
                            options: profiles.filter { $0.id != source.id },
                            cardFrame: proxy[anchor],
                            viewport: proxy.size,
                            selectionOrigin: selectionOrigin,
                            isClosing: isClosing,
                            reveal: reveal,
                            flight: flight,
                            errorMessage: errorMessage,
                            onAppear: expand,
                            onClose: close,
                            onSelect: select,
                            onFlightAppear: fly
                        )
                    }
                    .transition(.identity)
                }
            }
            .onChange(of: activeProfile?.id) { _, id in
                if let source, id != source.id, id != selection?.id { close() }
            }
            .sensoryFeedback(.impact(weight: .medium), trigger: longPressFeedback)
            .onDisappear(perform: reset)
    }

    private var canSwitch: Bool { activeProfile != nil && profiles.count > 1 }

    private var switchAction: (() -> Void)? {
        guard canSwitch else { return nil }
        return { open() }
    }

    private var longPressAction: (() -> Void)? {
        guard canSwitch else { return nil }
        return { open(playsHaptic: true) }
    }

    private func edit() {
        guard source == nil else { return }
        onEdit()
    }

    private func open(playsHaptic: Bool = false) {
        guard source == nil, canSwitch, let activeProfile else { return }
        sourceRating = rating
        source = activeProfile
        if playsHaptic { longPressFeedback.toggle() }
    }

    private func expand(_ opensAbove: Bool) {
        guard !isClosing else { return }
        let animation: Animation = reduceMotion || opensAbove
            ? .easeOut(duration: 0.2)
            : .spring(duration: 0.36, bounce: 0.24)
        withAnimation(animation) { reveal = 1 }
    }

    private func close() {
        guard source != nil, !isClosing else { return }
        isClosing = true
        withAnimation(.easeInOut(duration: reduceMotion ? 0.14 : 0.22)) {
            reveal = 0
        } completion: {
            reset()
        }
    }

    private func select(_ profile: UserProfile, frame: CGRect) {
        guard !isClosing else { return }
        isSwitchingProfile = true
        do {
            try UserProfileMutationService.activate(profileId: profile.id, context: modelContext)
            errorMessage = nil
            isClosing = true
            selectionOrigin = frame
            selection = profile
            withAnimation(.easeInOut(duration: reduceMotion ? 0.14 : 0.20)) { reveal = 0 }
        } catch {
            isSwitchingProfile = false
            errorMessage = error.localizedDescription
        }
    }

    private func fly() {
        withAnimation(.easeInOut(duration: reduceMotion ? 0.15 : 0.22)) {
            flight = 1
        } completion: {
            reset()
        }
    }

    private func reset() {
        source = nil
        sourceRating = nil
        selection = nil
        selectionOrigin = .zero
        reveal = 0
        flight = 0
        isClosing = false
        isSwitchingProfile = false
        errorMessage = nil
    }
}
