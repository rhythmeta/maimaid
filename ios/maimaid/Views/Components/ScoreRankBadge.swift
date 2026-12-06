import SwiftUI

struct ScoreRankBadge: View {
    let rank: String

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ScoreTintBadge(
            text: rank,
            tint: RatingUtils.colorForRank(rank),
            textColor: RatingUtils.colorForRank(rank, highContrastOnLight: colorScheme == .light)
        )
    }
}
