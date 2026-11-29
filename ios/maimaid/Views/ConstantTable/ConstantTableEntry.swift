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
