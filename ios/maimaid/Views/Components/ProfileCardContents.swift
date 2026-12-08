import SwiftUI

@Animatable
struct ProfileCardContents: View {
    @AnimatableIgnored var profile: UserProfile?
    @AnimatableIgnored var rating: Int?
    @AnimatableIgnored var accessory: ProfileCardView.Accessory
    var expansion: CGFloat
    var shadowOpacity: Double

    @AnimatableIgnored @Environment(\.isProfileCardPressed) private var isPressed

    var body: some View {
        let avatarSize = 40 + 20 * expansion
        let inset = 12 + 4 * expansion

        HStack(spacing: inset) {
            AvatarImageView(
                imageData: profile?.avatarData,
                avatarURL: profile?.avatarUrl,
                size: avatarSize,
                placeholderSystemName: "person.circle.fill",
                placeholderTint: .blue.opacity(0.6),
                placeholderBackground: .blue.opacity(0.08)
            )
            .accessibilityHidden(true)
            .overlay(alignment: .bottomTrailing) {
                if let rating {
                    ProfileCardRatingBadge(rating: rating)
                        .offset(x: 4, y: 4)
                }
            }

            VStack(alignment: .leading, spacing: 0) {
                HStack(spacing: 6) {
                    Text(profile?.name ?? String(localized: "home.profile.unbound"))
                        .font(.headline)
                        .foregroundStyle(.primary)
                        .lineLimit(1)
                        .layoutPriority(1)

                    if let profile, let server = GameServer(rawValue: profile.server) {
                        ScoreTintBadge(text: server.displayName, tint: serverColor(server))
                    }
                }

                if let plate = profile?.plate, !plate.allSatisfy(\.isWhitespace) {
                    Text(plate)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                        .padding(.top, 4)
                } else {
                    ProfileCardEditHintLayout(expansion: expansion) {
                        Text("home.profile.editHint")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                            .padding(.top, 4)
                    }
                    .clipped()
                    .opacity(expansion)
                    .accessibilityHidden(expansion <= 0)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            switch accessory {
            case .current:
                Image(systemName: "checkmark")
                    .foregroundStyle(Color.accentColor)
                    .frame(width: 44)
                    .accessibilityLabel(Text("userProfile.active"))
            case .switchProfile:
                Image(systemName: "arrow.up.arrow.down")
                    .foregroundStyle(.secondary)
                    .frame(width: 44)
                    .accessibilityHidden(true)
            case .switchButtonSpace:
                Color.clear.frame(width: 44, height: 1)
                    .accessibilityHidden(true)
            case .disclosure:
                Image(systemName: "chevron.right")
                    .font(.footnote.bold())
                    .foregroundStyle(.secondary.opacity(0.3))
                    .accessibilityHidden(true)
            case .none:
                EmptyView()
            }
        }
        .padding(inset)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            RoundedRectangle(cornerRadius: 28)
                .fill(Color(.secondarySystemGroupedBackground))
                .shadow(color: .black.opacity(shadowOpacity), radius: 8, x: 0, y: 4)
                .overlay {
                    RoundedRectangle(cornerRadius: 28)
                        .fill(.primary.opacity(isPressed ? 0.08 : 0))
                }
        }
        .overlay {
            RoundedRectangle(cornerRadius: 28).strokeBorder(.primary.opacity(0.05), lineWidth: 1)
                .allowsHitTesting(false)
        }
        .contentShape(.rect(cornerRadius: 28))
    }

    private func serverColor(_ server: GameServer) -> Color {
        switch server {
        case .jp: .red
        case .intl: .blue
        case .cn: .orange
        }
    }
}
