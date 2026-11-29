import SwiftUI

struct ConstantTablePreviewView: View {
    let sections: [ConstantTableSection]
    let includesScores: Bool
    let songMap: [String: Song]

    var body: some View {
        ForEach(sections.enumerated(), id: \.element.id) { index, section in
            ConstantTablePreviewSection(
                section: section,
                index: index,
                includesScores: includesScores,
                songMap: songMap
            )
            .listRowInsets(EdgeInsets())
            .listRowSeparator(.hidden)
            .listRowBackground(Color.clear)
            .padding(.bottom)
        }
    }
}
