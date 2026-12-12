import Foundation
import SwiftData

/// Retained in the SwiftData schema for existing installations. New metadata lives in CollectibleStore.
@Model
final class MaimaiIcon {
    @Attribute(.unique) var id: Int
    var name: String
    var descriptionText: String
    var genre: String

    init(id: Int, name: String, descriptionText: String, genre: String) {
        self.id = id
        self.name = name
        self.descriptionText = descriptionText
        self.genre = genre
    }

    var iconUrl: String {
        Self.avatarURL(for: id)
    }

    static func avatarURL(for id: Int) -> String {
        StaticAssetURL.presetAvatarURL(for: id)?.absoluteString ?? ""
    }

    static func isPresetAvatarURL(_ avatarURL: String?) -> Bool {
        StaticAssetURL.presetAvatarID(from: avatarURL) != nil
    }
}
