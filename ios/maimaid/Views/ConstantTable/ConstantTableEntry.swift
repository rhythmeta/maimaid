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
}
