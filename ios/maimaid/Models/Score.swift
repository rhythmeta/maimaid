import Foundation
import SwiftData

@Model
final class Score {
    #Index<Score>([\.userProfileId, \.sheetId], [\.sheetId])

    var sheetId: String // Combines songId, type, and difficulty for uniqueness
    var rate: Double // Percentage, e.g., 100.5000
    var rank: String // SSS+, SSS, SS, etc.
    var achievementDate: Date
    var dxScore: Int = 0
    var fc: String?
    var fs: String?
    /// How many times this chart was played, as reported by the China-server
    /// cabinet (`music.json`). Only SGWCMAID imports fill it; every other
    /// source leaves it nil, which the UI renders as "no data".
    var playCount: Int?
    var userProfileId: UUID? // Links score to a specific user profile

    var sheet: Sheet?

    init(
        sheetId: String, rate: Double, rank: String, dxScore: Int = 0, fc: String? = nil, fs: String? = nil,
        achievementDate: Date = Date(), playCount: Int? = nil, userProfileId: UUID? = nil
    ) {
        self.sheetId = sheetId
        self.rate = rate
        self.rank = rank
        self.dxScore = dxScore
        self.fc = fc
        self.fs = fs
        self.achievementDate = achievementDate
        self.playCount = playCount
        self.userProfileId = userProfileId
    }
}
