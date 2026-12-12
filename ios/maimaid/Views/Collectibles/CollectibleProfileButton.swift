import SwiftData
import SwiftUI

struct CollectibleProfileButton: View {
    let item: Collectible
    @Environment(DetailToast.self) private var toast
    @Environment(\.modelContext) private var context
    @Query(filter: #Predicate<UserProfile> { $0.isActive }) private var profiles: [UserProfile]

    private var selected: Bool {
        guard let profile = profiles.first else { return false }
        if item.kind == .title { return profile.plate == item.name }
        return profile.avatarData == nil && StaticAssetURL.presetAvatarID(from: profile.avatarUrl) == item.id
    }

    var body: some View {
        Button {
            do {
                try UserProfileMutationService.apply(item, context: context)
                toast.show(item.kind == .title ? String(localized: "collectible_set_title_done")
                    : String(localized: "collectible_set_avatar_done"))
            } catch {
                toast.show(error.localizedDescription)
            }
        } label: {
            Group {
                if item.kind == .title {
                    Text(selected ? "collectible_current_title" : "collectible_set_title")
                } else {
                    Text(selected ? "collectible_current_avatar" : "collectible_set_avatar")
                }
            }
            .frame(maxWidth: .infinity)
        }
        .controlSize(.large)
        .buttonStyle(.borderedProminent)
        .disabled(selected)
    }
}
