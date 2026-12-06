import SwiftData
import SwiftUI

/// Best 表里的一个排名分区：新曲（B15）或旧曲（B35）。
/// 独立成视图，避免分区内的分支、骨架屏与导航包装都挤在 `BestTableView.body` 里。
struct BestTableRankSection: View {
    let title: String
    let entries: [RatingUtils.RatingEntry]
    let capacity: Int
    let skeletonLimit: Int
    let isLoading: Bool
    let isFirstLoad: Bool
    let song: (String) -> Song?

    var body: some View {
        Section(title) {
            if isLoading && isFirstLoad {
                ForEach(0..<min(skeletonLimit, capacity), id: \.self) { _ in
                    RatingRowSkeletonView()
                        .listRowSeparator(.hidden)
                }
            } else if entries.isEmpty {
                Text("bestTable.empty")
                    .foregroundStyle(.secondary)
            } else {
                ForEach(entries) { entry in
                    SongDetailLink(
                        song: song(entry.songIdentifier),
                        preferredType: entry.type
                    ) {
                        ScoreEntryRow(entry: .init(
                            songTitle: entry.songTitle,
                            imageName: entry.imageName ?? "",
                            achievement: entry.achievement,
                            rating: entry.rating,
                            level: entry.level,
                            difficulty: entry.diff,
                            type: entry.type,
                            dxScore: entry.dxScore,
                            maxDxScore: entry.maxDxScore,
                            fc: entry.fc,
                            fs: entry.fs,
                            playCount: entry.playCount
                        ))
                    }
                }
            }
        }
    }
}
