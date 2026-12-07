import SwiftUI

struct HomeProfileSwitcherChoice: View {
    let profile: UserProfile
    let onSelect: (UserProfile, CGRect) -> Void
    @State private var frame: CGRect = .zero

    var body: some View {
        ProfileCardView(profile: profile, rating: nil, action: select, accessory: .none, expansion: 0)
            .onGeometryChange(for: CGRect.self) { proxy in
                proxy.frame(in: .named("homeProfileSwitcher"))
            } action: { frame = $0 }
    }

    private func select() {
        guard !frame.isEmpty else { return }
        onSelect(profile, frame)
    }
}
