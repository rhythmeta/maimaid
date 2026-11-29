import SwiftUI

struct ConstantTableRangeControl: View {
    let title: LocalizedStringResource
    @Binding var value: Double
    let onEditingChanged: (Bool) -> Void

    var body: some View {
        VStack(alignment: .leading) {
            LabeledContent {
                Text(value, format: .number.precision(.fractionLength(1)))
                    .monospacedDigit()
                    .foregroundStyle(.secondary)
            } label: {
                Text(title)
            }
            // The model snaps to tenths; a continuous track avoids dense system step ticks.
            Slider(value: $value, in: 1...15, onEditingChanged: onEditingChanged) {
                Text(title)
            }
            .accessibilityValue(Text(value, format: .number.precision(.fractionLength(1))))
            .accessibilityAdjustableAction { direction in
                switch direction {
                case .increment: value += 0.1
                case .decrement: value -= 0.1
                @unknown default: break
                }
            }
        }
        .padding(.vertical, 4)
    }
}
