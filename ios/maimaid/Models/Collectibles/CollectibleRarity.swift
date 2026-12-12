import Foundation

nonisolated enum CollectibleRarity: String, Codable, CaseIterable, Sendable {
    case normal = "Normal"
    case bronze = "Bronze"
    case silver = "Silver"
    case gold = "Gold"
    case rainbow = "Rainbow"

    var label: LocalizedStringResource {
        switch self {
        case .normal: "collectible_normal"
        case .bronze: "collectible_bronze"
        case .silver: "collectible_silver"
        case .gold: "collectible_gold"
        case .rainbow: "collectible_rainbow"
        }
    }
}
