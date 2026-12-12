import SwiftUI

struct UnlistedSongLabel: View {
    let song: CollectibleSong

    var body: some View {
        VStack(alignment: .leading) {
            if !song.title.isEmpty { Text(song.title).bold() }
            HStack {
                if let id = song.id {
                    Text(verbatim: "ID \(id) ·").fixedSize()
                }
                Text("collectible_unlisted")
            }
            .font(.subheadline)
            .foregroundStyle(.secondary)
        }
    }
}
