import SwiftUI

struct HomeProfileSwitcherChoice: View {
    let profile: UserProfile
    let viewportOrigin: CGPoint
    let sourceCenter: CGFloat
    let reveal: CGFloat
    let reduceMotion: Bool
    let onSelect: (UserProfile, CGRect) -> Void
    @State private var frame: CGRect = .zero

    var body: some View {
        ProfileCardView(
            profile: profile, rating: nil, action: select, accessory: .none, expansion: 0, shadowOpacity: 0.16
        )
        .onGeometryChange(for: CGRect.self) { proxy in
            proxy.frame(in: .named("homeProfileSwitcherOptions"))
        } action: { frame = $0 }
        .visualEffect { content, proxy in
            let center = proxy.frame(in: .named("homeProfileSwitcherOptions")).midY
            let distance = sourceCenter - center
            let scale = 0.96 + 0.04 * min(1, max(0, reveal))
            return content
                .offset(y: reduceMotion ? 0 : distance * (1 - reveal))
                .scaleEffect(reduceMotion ? 1 : scale)
        }
    }

    private func select() {
        guard !frame.isEmpty else { return }
        onSelect(profile, frame.offsetBy(dx: viewportOrigin.x, dy: viewportOrigin.y))
    }
}
