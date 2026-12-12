import Testing
@testable import maimaid

@MainActor
struct Best50ExportDistributionTests {
    @Test("Empty selections have no distribution segments")
    func emptySelection() {
        let result = Best50ExportDistributionCalculator.calculate([])

        for distribution in [result.ranks, result.dxStars] {
            #expect(distribution.total == 0)
            #expect(distribution.buckets.isEmpty)
        }
    }

    @Test("All fourteen ranks follow canonical descending order")
    func allRanksInDescendingOrder() {
        let entries = RatingUtils.rankThresholds.map { entry(achievement: $0.threshold) }
        let result = Best50ExportDistributionCalculator.calculate(entries).ranks
        let expectedOrder = [
            "SSS+", "SSS", "SS+", "SS", "S+", "S", "AAA", "AA", "A", "BBB", "BB", "B", "C", "D"
        ]

        #expect(result.total == 14)
        #expect(Best50ExportDistributionCalculator.rankOrder == expectedOrder)
        #expect(result.buckets.map(\.key) == expectedOrder)
        #expect(result.buckets.map(\.count) == Array(repeating: 1, count: 14))
        for bucket in result.buckets {
            #expect(abs(bucket.proportion - 1.0 / 14) < 0.000001)
        }
    }

    @Test("Achievements immediately below rank thresholds stay in the lower rank")
    func immediatelyBelowRankThresholds() throws {
        for (lower, upper) in zip(RatingUtils.rankThresholds, RatingUtils.rankThresholds.dropFirst()) {
            let result = Best50ExportDistributionCalculator.calculate([
                entry(achievement: upper.threshold.nextDown)
            ]).ranks
            let bucket = try #require(result.buckets.first)

            #expect(result.buckets.count == 1)
            #expect(bucket.key == lower.rank)
            #expect(bucket.count == 1)
            #expect(bucket.proportion == 1)
        }
    }

    @Test("DX-star segments use exact scores at every threshold")
    func exactDxScoreThresholds() {
        let scores = [1, 8_499, 8_500, 8_999, 9_000, 9_299, 9_300, 9_499, 9_500, 9_699, 9_700, 10_000]
        let result = Best50ExportDistributionCalculator.calculate(
            scores.map { entry(dxScore: $0, maxDxScore: 10_000) }
        ).dxStars

        #expect(result.total == 12)
        #expect(result.buckets.map(\.key) == ["0", "1", "2", "3", "4", "5", "6"])
        #expect(result.buckets.map(\.count) == [2, 2, 2, 2, 2, 1, 1])
        for bucket in result.buckets {
            #expect(abs(bucket.proportion - Double(bucket.count) / 12) < 0.000001)
        }
    }

    @Test("Fractional DX-star boundaries round up to a reachable score", arguments: [
        (score: 255, stars: "0"), (score: 256, stars: "1"),
        (score: 270, stars: "1"), (score: 271, stars: "2"),
        (score: 279, stars: "2"), (score: 280, stars: "3"),
        (score: 285, stars: "3"), (score: 286, stars: "4"),
        (score: 291, stars: "4"), (score: 292, stars: "5")
    ])
    func fractionalDxScoreThresholds(score: Int, stars: String) throws {
        let result = Best50ExportDistributionCalculator.calculate([
            entry(dxScore: score, maxDxScore: 301)
        ]).dxStars
        let bucket = try #require(result.buckets.first)

        #expect(result.total == 1)
        #expect(result.buckets.count == 1)
        #expect(bucket.key == stars)
    }

    @Test("Invalid or missing DX data is excluded while recorded zero-star scores remain")
    func missingAndInvalidDxData() throws {
        let entries = [
            entry(dxScore: 0),
            entry(dxScore: -1),
            entry(dxScore: 1, maxDxScore: 0),
            entry(dxScore: 1, maxDxScore: -1),
            entry(dxScore: 1_001, maxDxScore: 1_000),
            entry(dxScore: 1)
        ]
        let result = Best50ExportDistributionCalculator.calculate(entries)
        let bucket = try #require(result.dxStars.buckets.first)

        #expect(result.ranks.total == 6)
        #expect(result.dxStars.total == 1)
        #expect(result.dxStars.buckets.count == 1)
        #expect(bucket.key == "0")
        #expect(bucket.count == 1)
        #expect(bucket.proportion == 1)
    }

    @Test("Selections without recorded DX scores retain rank counts and have no star segments")
    func noRecordedDxScores() throws {
        let entries = (0..<3).map { _ in entry(dxScore: 0) }
        let result = Best50ExportDistributionCalculator.calculate(entries)
        let rank = try #require(result.ranks.buckets.first)

        #expect(result.ranks.total == 3)
        #expect(rank.count == 3)
        #expect(result.dxStars.total == 0)
        #expect(result.dxStars.buckets.isEmpty)
    }

    @Test("Ranks count the full selection and stars count only recorded DX scores")
    func differentRankAndDxDenominators() {
        let newEntries = (0..<15).map { _ in entry(achievement: 100.5, dxScore: 970) }
        let oldEntries = (0..<35).map { index in
            entry(achievement: 99.0, dxScore: index < 10 ? 900 : 0)
        }
        let result = Best50ExportDistributionCalculator.calculate(newEntries + oldEntries)

        #expect(result.ranks.total == 50)
        #expect(result.ranks.buckets.map(\.key) == ["SSS+", "SS"])
        #expect(result.ranks.buckets.map(\.count) == [15, 35])
        #expect(result.ranks.buckets.map(\.proportion) == [0.3, 0.7])
        #expect(result.dxStars.total == 25)
        #expect(result.dxStars.buckets.map(\.key) == ["2", "5"])
        #expect(result.dxStars.buckets.map(\.count) == [10, 15])
        #expect(result.dxStars.buckets.map(\.proportion) == [0.4, 0.6])
        for distribution in [result.ranks, result.dxStars] {
            #expect(distribution.buckets.reduce(0) { $0 + $1.count } == distribution.total)
            #expect(abs(distribution.buckets.reduce(0) { $0 + $1.proportion } - 1) < 0.000001)
        }
    }

    @Test("Single entries fill the distribution and omit absent categories")
    func singleEntry() throws {
        let result = Best50ExportDistributionCalculator.calculate([entry()])

        for distribution in [result.ranks, result.dxStars] {
            let bucket = try #require(distribution.buckets.first)
            #expect(distribution.total == 1)
            #expect(distribution.buckets.count == 1)
            #expect(bucket.count == 1)
            #expect(bucket.proportion == 1)
        }
        #expect(result.ranks.buckets.first?.key == "SSS")
        #expect(result.dxStars.buckets.first?.key == "4")
    }

    private func entry(
        achievement: Double = 100.0,
        dxScore: Int = 950,
        maxDxScore: Int = 1_000
    ) -> RatingUtils.RatingEntry {
        RatingUtils.RatingEntry(
            songId: 1,
            songIdentifier: "song",
            songTitle: "Song",
            imageName: nil,
            achievement: achievement,
            rating: 300,
            level: 14.0,
            diff: "master",
            type: "dx",
            dxScore: dxScore,
            maxDxScore: maxDxScore
        )
    }
}
