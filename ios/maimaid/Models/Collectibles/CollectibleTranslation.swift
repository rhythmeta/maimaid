import Foundation

nonisolated struct CollectibleTranslation: Codable, Hashable, Sendable {
    var name: String?
    var description: String?
    var genre: String?
    var condition: String?
}
