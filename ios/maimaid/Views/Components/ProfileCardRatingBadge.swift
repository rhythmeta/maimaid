import SwiftUI

struct ProfileCardRatingBadge: View {
    let rating: Int

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        Text("\(rating)")
            .font(.system(size: 10, weight: .black, design: .rounded))
            .foregroundStyle(ThemeUtils.ratingGradient(rating))
            .brightness(colorScheme == .light ? -0.28 : 0)
            .padding(.horizontal, 6)
            .padding(.vertical, 2)
            .background(colorScheme == .light ? Color.white : Color.black, in: Capsule())
            .overlay {
                Capsule().stroke(
                    colorScheme == .light ? .black.opacity(0.10) : .white.opacity(0.24),
                    lineWidth: 1
                )
            }
    }
}
