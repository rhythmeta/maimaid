import SwiftUI
import SwiftData

struct CollectibleSongsSection: View {
    let references: [CollectibleSong]
    @Environment(\.modelContext) private var modelContext
    @Query private var songs: [Song]
    @Query private var sheets: [Sheet]
    @Query(filter: #Predicate<UserProfile> { $0.isActive }) private var activeProfiles: [UserProfile]
    @State private var scoreCache: [String: Score] = [:]

    init(references: [CollectibleSong]) {
        self.references = references
        let ids = references.compactMap(\.id)
        _sheets = Query(filter: #Predicate<Sheet> { ids.contains($0.songId) })
    }

    var body: some View {
        let lookup = CollectibleSongLookup(songs: songs, sheets: sheets)
        Section("collectible_songs") {
            ForEach(references, id: \.self) { ref in
                Group {
                    if let match = lookup.resolve(ref) {
                        SongDetailLink(song: match.song, preferredType: match.type) {
                            SongRowView(
                                song: match.song,
                                chartType: match.type,
                                scoreCache: scoreCache,
                                showsCardBackground: false
                            )
                        }
                    } else {
                        NavigationLink(value: ref) {
                            HStack {
                                Image(systemName: "music.note")
                                    .foregroundStyle(.secondary)
                                    .accessibilityHidden(true)
                                UnlistedSongLabel(song: ref)
                            }
                        }
                    }
                }
                .alignmentGuide(.listRowSeparatorLeading) { _ in 0 }
                .alignmentGuide(.listRowSeparatorTrailing) { $0.width }
            }
        }
        .task(id: activeProfiles.first?.id) { refreshScores() }
        .onReceive(NotificationCenter.default.publisher(for: .maimaiScoresDidChange)) { notification in
            if let profileID = notification.object as? UUID, profileID != activeProfiles.first?.id { return }
            refreshScores()
        }
    }

    private func refreshScores() {
        scoreCache = ScoreService.shared.scoreMap(context: modelContext)
    }
}
