import SwiftUI

struct HomeProfileFlyingCard: View {
    let progress: CGFloat
    let profile: UserProfile
    let rating: Int?
    let origin: CGRect
    let destination: CGRect
    let reduceMotion: Bool

    var body: some View {
        let expansion = reduceMotion ? 1 : progress
        let top = destination.minY + (origin.minY - destination.minY) * (1 - expansion)

        ProfileCardView(profile: profile, rating: rating, accessory: .switchProfile, expansion: expansion)
            .frame(width: destination.width)
            .offset(x: destination.minX, y: top)
            .opacity(reduceMotion ? progress : 1)
            .allowsHitTesting(false)
    }
}
