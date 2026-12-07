import CoreGraphics
import Foundation
import SwiftData
import Testing

@testable import maimaid

@MainActor
struct HomeProfileSwitcherTests {
    @Test func profileSwitchPersistsOneActiveProfile() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let original = UserProfile(name: "Original", isActive: true, playerRating: 15_000)
        let target = UserProfile(name: "Target", server: "cn", playerRating: 12_000, plate: "Plate")
        context.insert(original)
        context.insert(target)
        try context.save()

        try UserProfileMutationService.activate(profileId: target.id, context: context)

        let stored = try ModelContext(container).fetch(FetchDescriptor<UserProfile>())
        #expect(stored.filter(\.isActive).map(\.id) == [target.id])
        #expect(stored.first(where: { $0.id == target.id })?.plate == "Plate")
        #expect(original.playerRating == 15_000)
    }

    @Test func missingTargetKeepsTheOriginalProfileActive() throws {
        let container = try makeContainer()
        let context = container.mainContext
        let original = UserProfile(name: "Original", isActive: true)
        context.insert(original)
        try context.save()

        #expect(throws: UserProfileMutationError.self) {
            try UserProfileMutationService.activate(profileId: UUID(), context: context)
        }
        #expect(original.isActive)
    }

    @Test func previousProfilesRatingIsNeverUsedForTheNewProfile() {
        let target = UUID()
        let previous = HomeProfileRating(profileID: UUID(), total: 15_000)
        let current = HomeProfileRating(profileID: target, total: 13_000)

        #expect(HomeProfileRating.display(profileID: target, reported: 0, calculated: previous) == 0)
        #expect(HomeProfileRating.display(profileID: target, reported: 12_000, calculated: previous) == 12_000)
        #expect(HomeProfileRating.display(profileID: target, reported: 12_000, calculated: current) == 13_000)
        #expect(HomeProfileRating.display(profileID: target, reported: 14_000, calculated: current) == 14_000)
    }

    @Test func listUsesAvailableSpaceWithoutShiftingTheCard() {
        let viewport = CGSize(width: 400, height: 600)
        let topCard = CGRect(x: 16, y: 22, width: 368, height: 92)
        let bottomCard = CGRect(x: 16, y: 478, width: 368, height: 92)

        let below = HomeProfileSwitcherPlacement(anchor: topCard, viewport: viewport)
        #expect(below.opensAbove == false)
        #expect(below.options.minY == topCard.maxY + 8)
        #expect(below.options.height == 384)

        let above = HomeProfileSwitcherPlacement(anchor: bottomCard, viewport: viewport)
        #expect(above.opensAbove)
        #expect(above.options.maxY == bottomCard.minY - 8)
        #expect(above.options.width == bottomCard.width)
    }

    @Test func shortListsOnlyOccupyTheirContentAndLongListsKeepTheScrollLimit() {
        let viewport = CGSize(width: 400, height: 600)
        let topCard = CGRect(x: 16, y: 22, width: 368, height: 92)
        let bottomCard = CGRect(x: 16, y: 478, width: 368, height: 92)

        let below = HomeProfileSwitcherPlacement(anchor: topCard, viewport: viewport)
        let shortBelow = below.optionsFrame(contentHeight: 64)
        #expect(shortBelow.minY == below.options.minY)
        #expect(shortBelow.height == 64)
        #expect(below.optionsFrame(contentHeight: 500) == below.options)

        let above = HomeProfileSwitcherPlacement(anchor: bottomCard, viewport: viewport)
        let shortAbove = above.optionsFrame(contentHeight: 64)
        #expect(shortAbove.maxY == above.options.maxY)
        #expect(shortAbove.height == 64)
    }

    private func makeContainer() throws -> ModelContainer {
        try ModelContainer(
            for: UserProfile.self, SyncConfig.self,
            configurations: ModelConfiguration(isStoredInMemoryOnly: true)
        )
    }
}
