import Foundation
import Testing
@testable import maimaid

@MainActor
struct Best50StatsTests {
    @Test("Averages all resolved chart constants, including entries without DX data")
    func averagesAllChartConstants() throws {
        let entries = [
            entry(achievement: 100.0, dxScore: 0, maxDxScore: 3_000, level: 13.5),
            entry(achievement: 99.0, dxScore: 2_800, maxDxScore: 3_000, level: 14.2),
            entry(achievement: 98.0, dxScore: 2_700, maxDxScore: 3_000, level: 14.8)
        ]

        let stats = try #require(Best50StatsCalculator.calculate(entries))
        let singleEntryStats = try #require(Best50StatsCalculator.calculate(Array(entries.suffix(1))))

        #expect(abs(stats.averageConstant - (13.5 + 14.2 + 14.8) / 3) < 0.000001)
        #expect(singleEntryStats.averageConstant == 14.8)
    }

    @Test("Averages every entry but only counts recorded DX scores")
    func averagesEveryEntryButOnlyRecordedDxScores() throws {
        let stats = try #require(Best50StatsCalculator.calculate([
            entry(achievement: 100.0, dxScore: 3_000, maxDxScore: 3_000),
            entry(achievement: 99.0, dxScore: 2_400, maxDxScore: 3_000),
            entry(achievement: 97.0, dxScore: 0, maxDxScore: 3_000)
        ]))

        #expect(abs(stats.averageAchievement - (100.0 + 99.0 + 97.0) / 3) < 0.0001)
        #expect(abs(stats.dxAchievement - 90.0) < 0.0001)
        #expect(stats.dxStars == 2)
        #expect(stats.hasDxData)
    }

    @Test("Missing DX scores do not drag the average down")
    func missingDxScoresAreIgnored() throws {
        let stats = try #require(Best50StatsCalculator.calculate([
            entry(achievement: 100.0, dxScore: 2_910, maxDxScore: 3_000),
            entry(achievement: 100.0, dxScore: 0, maxDxScore: 3_000)
        ]))

        #expect(abs(stats.dxAchievement - 97.0) < 0.0001)
        #expect(stats.dxStars == 5)
        #expect(stats.hasDxData)
    }

    @Test("Buckets without recorded DX data report no stars", arguments: [
        (score: 0, maximum: 3_000),
        (score: -1, maximum: 3_000),
        (score: 1, maximum: 0),
        (score: 1, maximum: -1)
    ])
    func noDxData(score: Int, maximum: Int) throws {
        let stats = try #require(Best50StatsCalculator.calculate([
            entry(achievement: 100.0, dxScore: score, maxDxScore: maximum)
        ]))

        #expect(stats.hasDxData == false)
        #expect(stats.dxAchievement == 0)
        #expect(stats.dxStars == 0)
        #expect(stats.averageAchievement == 100)
        #expect(stats.averageConstant == 14)
    }

    @Test("A recorded zero-star DX score is still DX data")
    func recordedZeroStarScoreIsData() throws {
        let stats = try #require(Best50StatsCalculator.calculate([
            entry(achievement: 100.0, dxScore: 1, maxDxScore: 1_000),
            entry(achievement: 100.0, dxScore: 0, maxDxScore: 1_000)
        ]))

        #expect(stats.hasDxData)
        #expect(abs(stats.dxAchievement - 0.1) < 0.000001)
        #expect(stats.dxStars == 0)
    }

    @Test("DX average weights each chart equally instead of weighting note counts")
    func dxAverageWeightsEachChartEqually() throws {
        let stats = try #require(Best50StatsCalculator.calculate([
            entry(achievement: 100.0, dxScore: 970, maxDxScore: 1_000),
            entry(achievement: 100.0, dxScore: 8_500, maxDxScore: 10_000),
            entry(achievement: 100.0, dxScore: 1, maxDxScore: 0)
        ]))

        #expect(abs(stats.dxAchievement - 91) < 0.000001)
        #expect(stats.dxStars == 2)
    }

    @Test("Average DX star thresholds are inclusive", arguments: [
        (rate: 0.0, stars: 0),
        (rate: 0.85, stars: 1),
        (rate: 0.90, stars: 2),
        (rate: 0.93, stars: 3),
        (rate: 0.95, stars: 4),
        (rate: 0.97, stars: 5),
        (rate: 1.0, stars: 5)
    ])
    func averageDxStarThresholds(rate: Double, stars: Int) {
        #expect(RatingUtils.dxStars(rate: rate) == stars)
        if rate > 0, rate < 1 {
            #expect(RatingUtils.dxStars(rate: rate.nextDown) == stars - 1)
        }
    }

    @Test("Empty buckets have no stats")
    func emptyBucket() {
        #expect(Best50StatsCalculator.calculate([]) == nil)
    }

    private func entry(
        achievement: Double,
        dxScore: Int,
        maxDxScore: Int,
        level: Double = 14.0
    ) -> RatingUtils.RatingEntry {
        RatingUtils.RatingEntry(
            songId: 1,
            songIdentifier: "song",
            songTitle: "Song",
            imageName: "song.png",
            achievement: achievement,
            rating: 300,
            level: level,
            diff: "master",
            type: "dx",
            dxScore: dxScore,
            maxDxScore: maxDxScore,
            fc: nil,
            fs: nil
        )
    }
}
