import SwiftUI

struct UnlistedSongView: View {
    let song: CollectibleSong
    @Environment(\.locale) private var locale
    @State private var linked: [Collectible]?
    @State private var store = CollectibleStore.shared

    var body: some View {
        List {
            UnlistedSongLabel(song: song)
            if let linked {
                Section("collectible_related") {
                    ForEach(linked, id: \.key) { item in
                        NavigationLink(value: item) {
                            VStack(alignment: .leading) {
                                if item.kind == .title {
                                    TitleRibbon(item: item)
                                } else {
                                    Text(item.displayName).bold()
                                }
                                Text(verbatim: "ID \(item.id)").font(.caption).foregroundStyle(.secondary)
                                if let condition = item.condition, !condition.isEmpty {
                                    Text(condition)
                                    if let translated = item.translation(for: locale)?.condition,
                                       !translated.isEmpty, translated != condition {
                                        Text(translated).foregroundStyle(.secondary)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                ProgressView("collectible_loading")
            }
        }
        .navigationTitle("collectible_song_detail")
        .task(id: store.revision) {
            let matches = await song.linkedItems(in: store.items)
            if !Task.isCancelled { linked = matches }
        }
    }
}
