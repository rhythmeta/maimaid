import SwiftData
import SwiftUI

/// Best 表列表内容：汇总卡与两个排名分区。
/// 拆成独立视图，让 `BestTableView.body` 只保留导航、工具栏与生命周期修饰符。
struct BestTableListView: View {
    let summary: BestTableSummaryData
    let newEntries: [RatingUtils.RatingEntry]
    let oldEntries: [RatingUtils.RatingEntry]
    let newCapacity: Int
    let oldCapacity: Int
    let isLoading: Bool
    let isFirstLoad: Bool
    let song: (String) -> Song?

    var body: some View {
        List {
            Section {
                BestTableSummaryCard(data: summary)
                    .listRowInsets(EdgeInsets(top: 8, leading: 0, bottom: 8, trailing: 0))
                    .listRowBackground(Color.clear)
                    .listRowSeparator(.hidden)
            }

            BestTableRankSection(
                title: String(localized: "bestTable.section.new \(newCapacity)"),
                entries: newEntries,
                capacity: newCapacity,
                skeletonLimit: 5,
                isLoading: isLoading,
                isFirstLoad: isFirstLoad,
                song: song
            )

            BestTableRankSection(
                title: String(localized: "bestTable.section.old \(oldCapacity)"),
                entries: oldEntries,
                capacity: oldCapacity,
                skeletonLimit: 8,
                isLoading: isLoading,
                isFirstLoad: isFirstLoad,
                song: song
            )
        }
    }
}
