import SwiftUI

struct RangeSliderThumb: View {
    let label: LocalizedStringResource
    let value: Double
    let onAdjust: (AccessibilityAdjustmentDirection) -> Void

    var body: some View {
        Circle()
            .fill(.white)
            .frame(width: 24, height: 24)
            .shadow(radius: 2, y: 1)
            .frame(width: 44, height: 44)
            .contentShape(.rect)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(label))
            .accessibilityValue(value.formatted(.number.precision(.fractionLength(1))))
            .accessibilityAdjustableAction(onAdjust)
    }
}
