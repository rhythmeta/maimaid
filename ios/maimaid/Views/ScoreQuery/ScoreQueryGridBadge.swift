import SwiftUI

struct ScoreQueryGridBadge: View {
    let entry: ScoreQueryView.ScoreEntry
    let compact: Bool
    let cellSize: CGFloat
    let cornerRadius: CGFloat

    @Environment(\.colorScheme) private var colorScheme
    @ScaledMetric(relativeTo: .caption2) private var compactFontSize: CGFloat = 7
    @ScaledMetric(relativeTo: .caption2) private var regularFontSize: CGFloat = 9

    var body: some View {
        let rankTint = RatingUtils.colorForRank(entry.rank)
        let rankText = RatingUtils.colorForRank(entry.rank, highContrastOnLight: colorScheme == .light)
        let surface = Color(white: colorScheme == .dark ? 0.15 : 0.96)
        let leadingInset: CGFloat = 5
        let labelWidth = max(0, cellSize - leadingInset - cornerRadius)

        FlowLayout(spacing: compact ? 3 : 5, rowSpacing: 2, alignsTrailing: true) {
            Group {
                Text(verbatim: entry.rank)
                    .foregroundStyle(rankText)

                if let fc = ThemeUtils.canonicalFC(entry.fc) {
                    Text(verbatim: ThemeUtils.normalizeFC(fc))
                        .foregroundStyle(ThemeUtils.fcColor(fc))
                }

                if let fs = entry.fs, !fs.isEmpty {
                    Text(verbatim: ThemeUtils.normalizeFS(fs))
                        .foregroundStyle(ThemeUtils.fsColor(fs))
                }

                if let playCount = entry.playCount {
                    Text(verbatim: "PC: \(playCount)")
                        .foregroundStyle(.teal)
                }
            }
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .frame(maxWidth: labelWidth)
        }
        .font(.system(size: compact ? compactFontSize : regularFontSize, design: .rounded).bold())
        .padding(.leading, leadingInset)
        .padding(.trailing, cornerRadius)
        .padding(.top, 2)
        .padding(.bottom, 3)
        .background(
            surface.mix(with: rankTint, by: 0.13, in: .device),
            in: .rect(topLeadingRadius: 5)
        )
        .accessibilityElement(children: .combine)
    }
}
