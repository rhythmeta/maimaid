import SwiftUI

struct ChartFullscreenButton: View {
    let expanded: Bool
    let action: () -> Void

    var body: some View {
        let title: LocalizedStringKey = expanded ? "chart.preview.exitFullscreen" : "chart.preview.fullscreen"
        Button(action: action) {
            Label(title,
                  systemImage: expanded ? "arrow.down.right.and.arrow.up.left" : "arrow.up.left.and.arrow.down.right")
                .labelStyle(.iconOnly)
                .font(.title3.bold())
                .foregroundStyle(.white)
                .frame(minWidth: 44, minHeight: 44)
                .background(.black.opacity(0.4), in: .circle)
                .contentShape(.circle)
        }
        .buttonStyle(.plain)
    }
}
