import SwiftUI

enum HomeDestination: Hashable {
    case best, random, recommendations, scoreQuery, constantTable, plates, dan, aliases, collections, collectibles
}

extension View {
    func homeDestinations() -> some View {
        self
            .navigationDestination(for: HomeDestination.self) { destination in
                switch destination {
                case .best: BestTableView()
                case .random: RandomSongView()
                case .recommendations: RecommendationListView()
                case .scoreQuery: ScoreQueryView()
                case .constantTable: ConstantTableExportView()
                case .plates: PlateProgressView()
                case .dan: DanListView()
                case .aliases: CommunityAliasVotingBoardView()
                case .collections: SongCollectionsView()
                case .collectibles: CollectibleBrowserView()
                }
            }
            .navigationDestination(for: Collectible.self) { item in
                CollectibleDetailView(item: item)
            }
            .navigationDestination(for: CollectibleSong.self) { song in
                UnlistedSongView(song: song)
            }
    }
}
