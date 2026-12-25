import SwiftUI

struct ChartFullscreenStats: View {
    let scene: ChartSceneGraph
    let controller: ChartPlaybackController
    let layout: ChartFullscreenLayout
    let showNoEx: Bool

    var body: some View {
        let position = controller.positionMs
        let counts = scene.progress.at(position)
        let total = scene.progress.total
        let times = scene.prepared.breakNoExCompletionTimes
        let gutter = (layout.width - layout.side) / 2
        HStack {
            VStack(alignment: .leading) {
                Text(verbatim: "FiNALE Rate\n\(counts.finale(total))")
                Text(verbatim: "DELUXE Rate\n\(counts.deluxe(total))")
            }
            .font(.headline)
            .frame(width: max(0, gutter - layout.leading), alignment: .leading)
            Spacer(minLength: 0)
            Grid(alignment: .leading, verticalSpacing: 0) {
                row("TAP", ChartTimelineColors.tap.color, counts.tap, total.tap)
                row("HOLD", ChartTimelineColors.hold.color, counts.hold, total.hold)
                row("SLIDE", ChartTimelineColors.slide.color, counts.slide, total.slide)
                row("TOUCH", ChartTimelineColors.touch.color, counts.touch, total.touch)
                row("BREAK", ChartTimelineColors.breakNote.color, counts.breaks, total.breaks)
                if showNoEx {
                    row(String(localized: "chart.preview.hud.breakNoEx"), ChartTimelineColors.breakNote.color,
                        scene.prepared.countCompleted(times, position), times.count)
                }
                row("TOTAL", .white, counts.all, total.all)
            }
            .font(.body)
            .frame(width: max(0, gutter - layout.trailing), alignment: .trailing)
        }
        .bold()
        .monospacedDigit()
        .foregroundStyle(.white)
        .minimumScaleFactor(0.45)
        .lineLimit(2)
        .padding(.leading, layout.leading)
        .padding(.trailing, layout.trailing)
        .allowsHitTesting(false)
    }

    private func row(_ label: String, _ color: Color, _ count: Int, _ total: Int) -> some View {
        GridRow {
            Text(verbatim: label).foregroundStyle(color)
            Text(verbatim: "\(count) / \(total)")
        }
        .lineLimit(1)
        .accessibilityElement(children: .combine)
    }
}
