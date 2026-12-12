import SwiftUI

struct DXStarFilterSection: View {
    @Binding var selection: Set<Int>

    var body: some View {
        Section("bestTable.stats.stars") {
            FlowLayout {
                ForEach(DXScoreStars.levels, id: \.self) { stars in
                    FilterChip(
                        title: "\(stars)★",
                        isSelected: selection.contains(stars),
                        color: Color(hex: ThemeUtils.dxStarBadgeHex(stars, highContrastOnLight: true))
                    ) {
                        toggle(stars)
                    }
                    .accessibilityAddTraits(selection.contains(stars) ? .isSelected : [])
                }
            }
        }
    }

    private func toggle(_ stars: Int) {
        if selection.contains(stars) {
            selection.remove(stars)
        } else {
            selection.insert(stars)
        }
    }
}
