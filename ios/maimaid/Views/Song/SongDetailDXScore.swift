import SwiftUI

struct SongDetailDXScore: View {
    let dxScore: Int
    let maxDxScore: Int

    var body: some View {
        VStack(alignment: .trailing) {
            Text(maxDxScore > 0 ? "\(dxScore) / \(maxDxScore)" : "\(dxScore)")
                .font(.subheadline)

            if let progress = DXScoreStars.progress(score: dxScore, maximum: maxDxScore) {
                let current = "\(progress.stars)★ +\(progress.pointsAboveMinimum)"
                let nextStar = progress.pointsToNextStar.map { " · \(progress.stars + 1)★ -\($0)" } ?? ""
                let pointsToMaximum = max(0, maxDxScore - dxScore)
                VStack(alignment: .trailing, spacing: 0) {
                    Text("\(current)\(nextStar)")
                    Text("MAX -\(pointsToMaximum)")
                }
                .font(.caption)
                .foregroundStyle(.secondary)
            }
        }
        .monospacedDigit()
        .lineLimit(1)
        .minimumScaleFactor(0.75)
    }
}
