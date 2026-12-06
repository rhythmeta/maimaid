import SwiftUI

struct SongDetailScoreBadges: View {
    let dxScore: Int
    let maxDxScore: Int
    let fc: String?
    let fs: String?
    /// Cabinet-reported chart play count. Nil means the source never reported
    /// it (Diving Fish, LXNS, or the SGWCMAID rival quick import), so no badge
    /// is shown instead of a fabricated "PC: 0".
    var playCount: Int?
    var font: Font = .caption.bold()
    var rank: String?

    @ScaledMetric(relativeTo: .caption) private var textHeight: CGFloat = 16

    var body: some View {
        let stars = DXScoreStars.count(score: dxScore, maximum: maxDxScore)
        FlowLayout(spacing: 4) {
            if let rank, !rank.isEmpty {
                ScoreRankBadge(rank: rank, font: font, textHeight: textHeight)
            }
            if stars > 0 {
                ScoreTintBadge(text: "\(stars) ★", tint: .orange, font: font, textHeight: textHeight)
            }
            if let fc, !fc.isEmpty {
                ScoreTintBadge(
                    text: ThemeUtils.normalizeFC(fc), tint: ThemeUtils.fcColor(fc), font: font, textHeight: textHeight
                )
            }
            if let fs, !fs.isEmpty {
                ScoreTintBadge(
                    text: ThemeUtils.normalizeFS(fs), tint: ThemeUtils.fsColor(fs), font: font, textHeight: textHeight
                )
            }
            if let playCount {
                ScoreTintBadge(text: "PC: \(playCount)", tint: .teal, font: font, textHeight: textHeight)
            }
        }
    }
}
