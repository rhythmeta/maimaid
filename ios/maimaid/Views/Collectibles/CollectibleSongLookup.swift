import SwiftData

struct CollectibleSongLookup {
    private let byTitle: [String: [Song]]
    private let byProvider: [Int: [Sheet]]

    init(songs: [Song], sheets: [Sheet]) {
        byTitle = Dictionary(grouping: songs) { CollectibleSong.titleKey($0.title) }
        byProvider = Dictionary(grouping: sheets.filter { $0.songId > 0 }, by: \.songId)
    }

    func resolve(_ reference: CollectibleSong) -> (song: Song, type: String?)? {
        let key = CollectibleSong.titleKey(reference.title)
        let candidates = key.isEmpty ? [] : byTitle[key, default: []]
        let exact = candidates.filter { $0.title == reference.title }
        let named = exact.isEmpty ? candidates : exact
        let matching = reference.id.flatMap { byProvider[$0] } ?? []
        let identified = Set(matching.map(\.songIdentifier))
        let byID = named.filter { identified.contains($0.songIdentifier) }
        let song: Song
        if named.count == 1 {
            song = named[0]
        } else if byID.count == 1 {
            song = byID[0]
        } else if named.isEmpty, identified.count == 1, let found = matching.first?.song {
            song = found
        } else {
            guard let type = reference.chartType else { return nil }
            let typed = named.filter { $0.sheets.contains { $0.type == type } }
            guard typed.count == 1 else { return nil }
            song = typed[0]
        }
        let type = matching.first { $0.songIdentifier == song.songIdentifier }?.type ?? reference.chartType
        return (song, type)
    }
}
