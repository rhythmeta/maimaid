import Foundation

/// A profile-scoped chart snapshot, independent of SwiftData while filtering or exporting.
struct ConstantTableEntry: Identifiable, Sendable {
    let id: String
    let songIdentifier: String
    let songTitle: String
    let imageName: String
    let difficulty: String
    let type: String
    let level: Double
    let category: String
    let version: String?
    let isFavorite: Bool
    let rank: String?
    let fc: String?
    let fs: String?
    let achievement: Double?
    /// Whether this exact sheet is playable on the profile's active server.
    let isPlayableOnActiveServer: Bool
    /// False only when no sheet of the song is playable on any server (a removed song).
    let isAvailableAnywhere: Bool

    init(
        id: String, songIdentifier: String, songTitle: String, imageName: String,
        difficulty: String, type: String, level: Double, category: String, version: String?,
        isFavorite: Bool, rank: String?, fc: String?, fs: String?, achievement: Double?,
        isPlayableOnActiveServer: Bool = true, isAvailableAnywhere: Bool = true
    ) {
        self.id = id
        self.songIdentifier = songIdentifier
        self.songTitle = songTitle
        self.imageName = imageName
        self.difficulty = difficulty
        self.type = type
        self.level = level
        self.category = category
        self.version = version
        self.isFavorite = isFavorite
        self.rank = rank
        self.fc = fc
        self.fs = fs
        self.achievement = achievement
        self.isPlayableOnActiveServer = isPlayableOnActiveServer
        self.isAvailableAnywhere = isAvailableAnywhere
    }

    var isUtage: Bool {
        type.localizedStandardContains("utage")
            || category.localizedStandardContains("utage")
            || category.localizedStandardContains("宴")
    }

    /// Keep the banquet variant visible when multiple charts share the same jacket.
    var utageKind: String {
        let label = difficulty.trimmingCharacters(in: CharacterSet(charactersIn: "[]【】［］")
            .union(.whitespacesAndNewlines))
        let regularDifficulties = ["basic", "advanced", "expert", "master", "remaster", "re:master", "utage"]
        guard !label.isEmpty, !regularDifficulties.contains(label.lowercased()) else { return "宴" }
        return label
    }
}
