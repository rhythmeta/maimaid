import Foundation
import UIKit

/// Captures profile metadata before export work can yield to a profile change.
@MainActor
struct B50ExportProfileSnapshot {
    let userName: String?
    let server: String
    let avatarData: Data?

    init(profile: UserProfile?, config: SyncConfig?, images: CollectibleImageStore = .shared) {
        let storedAvatarData: Data?
        let avatarURL: String?
        if let profile {
            userName = profile.name
            server = profile.server
            storedAvatarData = profile.avatarData
            avatarURL = profile.avatarUrl
        } else {
            userName = config?.userName
            server = "jp"
            storedAvatarData = config?.avatarData
            avatarURL = config?.avatarUrl
        }

        if let storedAvatarData, UIImage(data: storedAvatarData) != nil {
            avatarData = storedAvatarData
        } else if let id = StaticAssetURL.presetAvatarID(from: avatarURL),
                  let cached = images.cachedAvatarData(id: id) {
            avatarData = cached
        } else if let avatarURL, let url = URL(string: avatarURL) {
            avatarData = ImageDownloader.shared.cachedImage(from: url)?.pngData()
        } else {
            avatarData = nil
        }
    }
}
