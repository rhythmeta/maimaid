import SwiftUI

/// Stage drags use displacement. The separate density strip seeks to an absolute position.
struct ChartStageGestures: ViewModifier {
    let controller: ChartPlaybackController
    let enabled: Bool
    let toggle: () -> Void
    let boost: (Bool) -> Void
    var reveal: () -> Void = {}
    var onSingleTap: () -> Void = {}

    @State private var width: CGFloat = 0
    @State private var origin: Double?
    @State private var vertical = false
    @GestureState private var dragging = false
    @GestureState private var holding = false

    func body(content: Content) -> some View {
        let taps = TapGesture(count: 2).exclusively(before: TapGesture())
            .onEnded { result in
                switch result {
                case .first:
                    reveal()
                    toggle()
                case .second:
                    onSingleTap()
                }
            }
        let hold = LongPressGesture(minimumDuration: 0.35)
            .sequenced(before: DragGesture(minimumDistance: 0))
            .updating($holding) { value, active, _ in
                if case .second(true, _) = value { active = true }
            }
        let drag = DragGesture(minimumDistance: 12)
            .updating($dragging) { _, active, _ in active = true }
            .onChanged(scrub)
            .onEnded { _ in finish() }
        content
            .contentShape(.rect)
            .onGeometryChange(for: CGFloat.self, of: { $0.size.width }, action: { width = $0 })
            .simultaneousGesture(taps, isEnabled: enabled)
            .simultaneousGesture(hold, isEnabled: enabled)
            .simultaneousGesture(drag, isEnabled: enabled)
            .onChange(of: holding) {
                boost(holding && controller.isPlaying && !controller.isScrubbing)
            }
            .onChange(of: dragging) { if !dragging { finish() } }
            .onDisappear {
                finish()
                boost(false)
            }
            .accessibilityElement()
            .accessibilityLabel(Text("chart.preview.title"))
            .accessibilityHint(Text("chart.preview.playback.hint"))
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { if enabled { toggle() } }
    }

    private func scrub(_ value: DragGesture.Value) {
        guard !vertical, !holding, width > 0 else { return }
        if origin == nil {
            guard abs(value.translation.width) > abs(value.translation.height) else {
                vertical = true
                return
            }
            guard !controller.isScrubbing else { return }
            origin = controller.currentPositionMs()
            controller.beginScrub()
            reveal()
        }
        if let origin {
            controller.scrub(to: origin + Double(value.translation.width / width) * controller.durationMs)
        }
    }

    private func finish() {
        vertical = false
        guard origin != nil else { return }
        origin = nil
        controller.endScrub()
    }
}
