import SwiftUI

struct ScoreRankBadge: View {
    let rank: String
    var font: Font = .caption.bold()
    var textHeight: CGFloat?

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        ScoreTintBadge(
            text: rank,
            tint: RatingUtils.colorForRank(rank),
            font: font,
            textColor: RatingUtils.colorForRank(rank, highContrastOnLight: colorScheme == .light),
            textHeight: textHeight
        )
    }
}
