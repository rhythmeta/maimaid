import Foundation

nonisolated struct CollectibleSong: Codable, Hashable, Sendable {
    var id: Int?
    let title: String
    var chartType: String?

    static func titleKey(_ name: String) -> String {
        name.precomposedStringWithCompatibilityMapping.lowercased().filter { !$0.isWhitespace }
    }

    @concurrent
    func linkedItems(in items: [Collectible]) async -> [Collectible] {
        let key = Self.titleKey(title)
        return items.filter { item in
            item.relatedSongs.contains { song in
                if let id, let other = song.id { return id == other }
                return !key.isEmpty && key == Self.titleKey(song.title)
            }
        }
    }
}
