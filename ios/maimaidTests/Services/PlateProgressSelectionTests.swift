import Testing
@testable import maimaid

@MainActor
struct PlateProgressSelectionTests {
    private let oldFrame = VersionPlateGroup(
        name: "舞代", platePrefix: "舞", versions: ["maimai", "GreeN"], isOldFrame: true,
        hasSho: true, includeReMasterByDefault: true
    )
    private let original = VersionPlateGroup(
        name: "maimai", platePrefix: "真", versions: ["maimai"], isOldFrame: true,
        hasSho: false, includeReMasterByDefault: false
    )

    @Test func defaultFiltersAndOldFrameOptions() {
        let selection = PlateProgressSnapshot.Selection(group: oldFrame)
        #expect(selection.group.displayName == "舞代")
        #expect(selection.difficulty == "master")
        #expect(selection.plate == .sho)
        #expect(selection.availableDifficulties == ["basic", "advanced", "expert", "master", "remaster"])
        #expect(selection.availablePlates == [.kiwami, .sho, .shin, .maimai])
    }

    @Test func changingGroupResolvesAndHidesUnsupportedOptions() {
        let previous = PlateProgressSnapshot.Selection(group: oldFrame, difficulty: "remaster", plate: .sho)
        #expect(previous.difficulty == "remaster")
        let selection = PlateProgressSnapshot.Selection(
            group: original, difficulty: previous.difficulty, plate: previous.plate
        )
        #expect(selection.group.displayName == "真")
        #expect(selection.difficulty == "master")
        #expect(selection.plate == .kiwami)
        #expect(selection.availableDifficulties == ["basic", "advanced", "expert", "master"])
        #expect(selection.availablePlates == [.kiwami, .shin, .maimai])
    }

    @Test func invalidStoredDifficultyPreservesSupportedPlate() {
        let selection = PlateProgressSnapshot.Selection(group: original, difficulty: "unknown", plate: .maimai)
        #expect(selection.difficulty == "master")
        #expect(selection.plate == .maimai)
    }
}
