import Foundation

/// Everything that changes the selected Best 50, including status-only score updates.
struct B50CalculationParameters: Equatable {
    let profileID: UUID?
    let server: GameServer?
    let songCount: Int
    let b35Limit: Int
    let b15Limit: Int
    let version: String?
    let hasVersionOverride: Bool
    let constantMode: Best50ConstantMode
    let theoretical: Bool
    let filters: BestTableFilterSettings
    let scores: [String: RatingUtils.ScoreCalculationData]
}
