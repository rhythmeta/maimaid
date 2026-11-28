import Foundation
@testable import maimaid

@MainActor
enum Best50EntryOrderTestFixtures {
    // Match other rating suites so their shared catalog preference has the same value.
    static let versions = ["BUDDiES", "PRiSM", "PRiSM PLUS", "CiRCLE", "CiRCLE PLUS", "MAGiCAL"]

    static func entry(
        identifier: String,
        rating: Int = 300,
        achievement: Double = 100,
        dxScore: Int = 950,
        maxDxScore: Int = 1_000
    ) -> RatingUtils.RatingEntry {
        RatingUtils.RatingEntry(
            songId: 1,
            songIdentifier: identifier,
            songTitle: identifier,
            imageName: nil,
            achievement: achievement,
            rating: rating,
            level: 14,
            diff: "master",
            type: "dx",
            dxScore: dxScore,
            maxDxScore: maxDxScore
        )
    }

    static func cutoffInput() -> RatingUtils.CalculationInput {
        var songs: [RatingUtils.SongCalculationData] = []
        var scores: [String: RatingUtils.ScoreCalculationData] = [:]
        for group in [
            (prefix: "old", version: "PRiSM", capacity: 35),
            (prefix: "new", version: "PRiSM PLUS", capacity: 15)
        ] {
            for index in 0..<(group.capacity - 1) {
                let fixture = song(
                    identifier: "\(group.prefix)-fill-\(index)",
                    version: group.version,
                    level: 15,
                    achievement: 101,
                    dx: (score: 3_000, total: 1_000)
                )
                songs.append(fixture.song)
                scores[fixture.score.sheetId] = fixture.score
            }
            let cutoffCandidates = [
                song(
                    identifier: "\(group.prefix)-a-lower-achievement",
                    version: group.version,
                    achievement: 100.1,
                    dx: (score: 3_000, total: 1_000)
                ),
                song(
                    identifier: "\(group.prefix)-b-higher-raw-dx",
                    version: group.version,
                    achievement: 100.2,
                    dx: (score: 2_700, total: 1_000)
                ),
                song(
                    identifier: "\(group.prefix)-z-higher-percentage",
                    version: group.version,
                    achievement: 100.2,
                    dx: (score: 1_440, total: 500)
                )
            ]
            for fixture in cutoffCandidates {
                songs.append(fixture.song)
                scores[fixture.score.sheetId] = fixture.score
            }
        }
        return RatingUtils.CalculationInput(songs: songs, userProfileId: nil, server: .cn, scoreMap: scores)
    }

    private static func song(
        identifier: String,
        version: String,
        level: Double = 13,
        achievement: Double,
        dx: (score: Int, total: Int)
    ) -> (song: RatingUtils.SongCalculationData, score: RatingUtils.ScoreCalculationData) {
        let song = RatingUtils.SongCalculationData(
            songId: 1,
            songIdentifier: identifier,
            title: identifier,
            artist: "",
            imageName: "",
            version: version,
            category: "maimai",
            isLocked: false,
            sheets: [
                RatingUtils.SheetCalculationData(
                    songIdentifier: identifier,
                    type: "dx",
                    difficulty: "master",
                    version: version,
                    total: dx.total,
                    calculationLevel: level,
                    isPlayable: true
                )
            ]
        )
        let scoreData = RatingUtils.ScoreCalculationData(
            sheetId: "\(identifier)_dx_master",
            rate: achievement,
            rank: RatingUtils.calculateRank(achievement: achievement),
            dxScore: dx.score,
            fc: nil,
            fs: nil
        )
        return (song, scoreData)
    }
}
