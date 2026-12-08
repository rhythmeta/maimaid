import SwiftUI

struct HomeProfileSwitcherChoice: View {
    let profile: UserProfile
    let sourceCenter: CGFloat
    let reveal: CGFloat
    let reduceMotion: Bool
    let drag: HomeProfileSwitcherDrag
    let onSelect: (UserProfile) -> Void

    var body: some View {
        ProfileCardView(
            profile: profile,
            rating: nil,
            action: { onSelect(profile) },
            accessory: .none,
            isHeldByDrag: drag.highlightedID == profile.id,
            expansion: 0,
            shadowOpacity: 0.16
        )
        // Read in the outer switcher space, inside the row's reveal transforms.
        .onGeometryChange(for: CGRect.self) { proxy in
            proxy.frame(in: .named(HomeProfileSwitcherDrag.coordinateSpace))
        } action: { drag.setOptionFrame($0, for: profile.id) }
        .visualEffect { content, proxy in
            let center = proxy.frame(in: .named(HomeProfileSwitcherDrag.optionsCoordinateSpace)).midY
            let distance = sourceCenter - center
            let scale = 0.96 + 0.04 * min(1, max(0, reveal))
            return content
                .offset(y: reduceMotion ? 0 : distance * (1 - reveal))
                .scaleEffect(reduceMotion ? 1 : scale)
        }
        .onDisappear { drag.setOptionFrame(nil, for: profile.id) }
    }
}
