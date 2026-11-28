import Foundation
import UIKit

/// Captures profile metadata before export work can yield to a profile change.
@MainActor
struct B50ExportProfileSnapshot {
    let userName: String?
    let server: String
    let avatarData: Data?

    init(profile: UserProfile?, config: SyncConfig?) {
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

        avatarData = Self.availableAvatarData(storedData: storedAvatarData, avatarURL: avatarURL)
    }

    private static func availableAvatarData(storedData: Data?, avatarURL: String?) -> Data? {
        if let storedData, UIImage(data: storedData) != nil {
            return storedData
        }

        let downloader = ImageDownloader.shared
        if let iconID = StaticAssetURL.presetAvatarID(from: avatarURL) {
            if let image = downloader.loadImage(iconId: iconID) {
                return image.pngData()
            }
            for url in StaticAssetURL.presetAvatarURLs(for: iconID) {
                if let image = downloader.cachedImage(from: url) {
                    return image.pngData()
                }
            }
        }

        guard let avatarURL, let url = URL(string: avatarURL) else { return nil }
        return downloader.cachedImage(from: url)?.pngData()
    }
}
