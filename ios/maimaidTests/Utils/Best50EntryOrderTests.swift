import Foundation
import Testing
@testable import maimaid

@MainActor
struct Best50EntryOrderTests {
    private typealias Fixtures = Best50EntryOrderTestFixtures

    @Test("Rating takes precedence over achievement and DX percentage")
    func ratingIsThePrimaryKey() {
        let lowerRating = Fixtures.entry(
            identifier: "lower-rating", rating: 299, achievement: 101, dxScore: 1_000
        )
        let higherRating = Fixtures.entry(
            identifier: "higher-rating", rating: 300, achievement: 99, dxScore: 1
        )

        #expect(Best50EntryOrder.precedes(higherRating, lowerRating))
        #expect(Best50EntryOrder.precedes(lowerRating, higherRating) == false)
        #expect(
            [lowerRating, higherRating].sorted(by: Best50EntryOrder.precedes).map(\.songIdentifier)
                == ["higher-rating", "lower-rating"]
        )
    }

    @Test("Equal ratings use achievement before DX percentage")
    func achievementBreaksRatingTies() {
        let lowerAchievement = Fixtures.entry(
            identifier: "lower-achievement", achievement: 100.1, dxScore: 1_000
        )
        let higherAchievement = Fixtures.entry(
            identifier: "higher-achievement", achievement: 100.2, dxScore: 1
        )

        #expect(Best50EntryOrder.precedes(higherAchievement, lowerAchievement))
        #expect(Best50EntryOrder.precedes(lowerAchievement, higherAchievement) == false)
        #expect(
            [lowerAchievement, higherAchievement].sorted(by: Best50EntryOrder.precedes).map(\.songIdentifier)
                == ["higher-achievement", "lower-achievement"]
        )
    }

    @Test("Equal ratings and achievements use DX percentage rather than raw DX score")
    func dxPercentageBreaksAchievementTies() {
        let lowerPercentage = Fixtures.entry(
            identifier: "ninety-percent", dxScore: 2_700, maxDxScore: 3_000
        )
        let middlePercentage = Fixtures.entry(
            identifier: "ninety-five-percent", dxScore: 2_851, maxDxScore: 3_000
        )
        let higherPercentage = Fixtures.entry(
            identifier: "ninety-six-percent", dxScore: 1_440, maxDxScore: 1_500
        )

        let sorted = [lowerPercentage, middlePercentage, higherPercentage]
            .sorted(by: Best50EntryOrder.precedes)

        #expect(sorted.map(\.songIdentifier) == [
            "ninety-six-percent", "ninety-five-percent", "ninety-percent"
        ])
        #expect(Best50EntryOrder.precedes(higherPercentage, lowerPercentage))
        #expect(Best50EntryOrder.precedes(lowerPercentage, higherPercentage) == false)
    }

    @Test("Nonpositive DX scores or maxima are equivalent to zero percent", arguments: [
        (score: 0, maximum: 3_000),
        (score: -1, maximum: 3_000),
        (score: 2_900, maximum: 0),
        (score: 2_900, maximum: -1),
        (score: 0, maximum: 0),
        (score: -1, maximum: -1)
    ])
    func invalidDxDataUsesZero(score: Int, maximum: Int) {
        let invalid = Fixtures.entry(identifier: "invalid", dxScore: score, maxDxScore: maximum)
        let missing = Fixtures.entry(identifier: "missing", dxScore: 0, maxDxScore: 0)
        let recorded = Fixtures.entry(identifier: "recorded", dxScore: 1, maxDxScore: 1_000)

        #expect(Best50EntryOrder.precedes(recorded, invalid))
        #expect(Best50EntryOrder.precedes(invalid, recorded) == false)
        #expect(Best50EntryOrder.precedes(invalid, missing) == false)
        #expect(Best50EntryOrder.precedes(missing, invalid) == false)
        #expect(
            [invalid, missing, recorded].sorted(by: Best50EntryOrder.precedes).map(\.songIdentifier)
                == ["recorded", "invalid", "missing"]
        )
    }

    @Test("Equivalent DX fractions retain their input order across shuffled identifiers", arguments: [
        ["zulu", "alpha", "mike"],
        ["mike", "zulu", "alpha"],
        ["alpha", "mike", "zulu"]
    ])
    func equivalentFractionsStayStable(identifiers: [String]) {
        let entries = identifiers.enumerated().map { index, identifier in
            Fixtures.entry(
                identifier: identifier,
                dxScore: (index + 1) * 500,
                maxDxScore: (index + 1) * 1_000
            )
        }

        for lhs in entries {
            for rhs in entries {
                #expect(Best50EntryOrder.precedes(lhs, rhs) == false)
            }
        }
        #expect(entries.sorted(by: Best50EntryOrder.precedes).map(\.songIdentifier) == identifiers)
    }

    @Test("A full sort preserves every entry when all ordering keys tie")
    func fullTiesStayStable() {
        let entries = (0..<96).map { index in
            Fixtures.entry(identifier: "song-\((index * 37) % 96)")
        }

        #expect(
            entries.sorted(by: Best50EntryOrder.precedes).map(\.id) == entries.map(\.id)
        )
    }

    @Test("B15 and B35 cutoffs retain higher achievement, then higher DX percentage")
    func calculationSortsBothBucketsBeforeApplyingCutoffs() async throws {
        let defaults = UserDefaults.app
        let previousVersions = defaults.object(forKey: UserDefaultsKeys.maimaiVersionSequence)
        defer {
            if let previousVersions {
                defaults.set(previousVersions, forKey: UserDefaultsKeys.maimaiVersionSequence)
            } else {
                defaults.removeObject(forKey: UserDefaultsKeys.maimaiVersionSequence)
            }
        }
        defaults.maimaiVersionSequence = Fixtures.versions
        let input = Fixtures.cutoffInput()
        let candidateRatings = input.scoreMap.values.filter { $0.rate < 101 }.map {
            RatingUtils.calculateRating(internalLevel: 13, achievement: $0.rate)
        }
        try #require(candidateRatings.count == 6)
        try #require(Set(candidateRatings).count == 1, "Cutoff candidates must have equal ratings.")

        let result = await RatingUtils.calculateB50(
            input: input, b35Count: 35, b15Count: 15, latestVersion: "PRiSM PLUS"
        )

        #expect(result.b35.map(\.songIdentifier) ==
            (0..<34).map { "old-fill-\($0)" } + ["old-z-higher-percentage"])
        #expect(result.b15.map(\.songIdentifier) ==
            (0..<14).map { "new-fill-\($0)" } + ["new-z-higher-percentage"])
        let oldCutoff = try #require(result.b35.last)
        let newCutoff = try #require(result.b15.last)
        for entry in [oldCutoff, newCutoff] {
            #expect(entry.achievement == 100.2)
            #expect(entry.dxScore == 1_440)
            #expect(entry.maxDxScore == 1_500)
        }
    }
}
