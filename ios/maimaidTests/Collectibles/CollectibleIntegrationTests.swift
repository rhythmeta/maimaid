import Foundation
import SwiftData
import Testing
@testable import maimaid

@MainActor
struct CollectibleIntegrationTests {
    @Test func exactNameWinsAndAmbiguousSongsStayUnlisted() {
        let song = song("ホントノ", key: "local")
        var lookup = CollectibleSongLookup(songs: [song], sheets: [])
        let ref = CollectibleSong(id: 12090, title: " ﾎﾝﾄﾉ ")
        #expect(lookup.resolve(ref)?.song === song)
        let other = self.song("ホン トノ", key: "other")
        lookup = CollectibleSongLookup(songs: [song, other], sheets: [])
        #expect(lookup.resolve(.init(title: song.title))?.song === song)
        #expect(lookup.resolve(ref) == nil)
        #expect(lookup.resolve(.init(title: "ホント")) == nil)
        let sheet = Sheet(songIdentifier: "other", type: "dx", difficulty: "master", level: "14", songId: 12090)
        sheet.song = other
        lookup = CollectibleSongLookup(songs: [song, other], sheets: [sheet])
        #expect(lookup.resolve(ref)?.song === other)
        #expect(lookup.resolve(ref)?.type == "dx")
        #expect(lookup.resolve(.init(id: 12090, title: "renamed"))?.song === other)
    }

    @Test func applyOnlyChangesActiveProfileAndPreservesBlankTitle() throws {
        let container = try ModelContainer(for: UserProfile.self, SyncConfig.self,
                                           configurations: ModelConfiguration(isStoredInMemoryOnly: true))
        let context = container.mainContext
        let active = UserProfile(name: "one", avatarData: Data([1]), isActive: true)
        let other = UserProfile(name: "two", avatarData: Data([2]), plate: "unchanged")
        context.insert(active)
        context.insert(other)
        try context.save()
        defer { ScoreService.shared.invalidateAllCaches() }
        try UserProfileMutationService.apply(.init(kind: .title, id: 258147, name: "　"), context: context)
        #expect(active.avatarData == Data([1]))
        try UserProfileMutationService.apply(.init(kind: .icon, id: 42, name: "icon"), context: context)
        #expect(active.avatarData == nil)
        #expect(StaticAssetURL.presetAvatarID(from: active.avatarUrl) == 42)
        #expect(active.plate == "　")
        #expect(other.plate == "unchanged")
        #expect(other.avatarData == Data([2]))
        try UserProfileMutationService.save(profileId: active.id, values: .init(
            name: "edited", plate: "　", server: .jp, avatarData: nil, avatarURL: active.avatarUrl
        ), context: context)
        #expect(active.plate == "　")
    }

    private func song(_ title: String, key: String) -> Song {
        Song(songIdentifier: key, category: "", title: title, artist: "", imageName: "", sortOrder: 0,
             isNew: false, isLocked: false)
    }
}
