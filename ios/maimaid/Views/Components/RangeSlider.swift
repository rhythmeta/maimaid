import SwiftUI

struct RangeSlider: View {
    @Binding var minValue: Double
    @Binding var maxValue: Double
    let range: ClosedRange<Double>
    let step: Double
    var isActive: Bool = true
    var onRangeChange: ((Double, Double) -> Void)?
    var onEditingChanged: ((Bool) -> Void)?
    @State private var draggingHandle: RangeSliderHandle?
    @State private var isDragging = false
    @State private var trackWidth: CGFloat = 0

    private var rangeSpan: Double { range.upperBound - range.lowerBound }

    var body: some View {
        ZStack(alignment: .leading) {
            Capsule()
                .fill(Color.primary.opacity(0.1))
                .frame(height: 4)
                .accessibilityHidden(true)

            Capsule()
                .fill(isActive ? Color.blue : Color.gray.opacity(0.5))
                .frame(width: max(position(for: maxValue) - position(for: minValue), 0), height: 4)
                .offset(x: position(for: minValue))
                .accessibilityHidden(true)

            RangeSliderThumb(
                label: .ConstantTablePage.constantTableLowerBound,
                value: minValue,
                onAdjust: { adjust(.minimum, direction: $0) }
            )
            .offset(x: position(for: minValue) - 22)

            RangeSliderThumb(
                label: .ConstantTablePage.constantTableUpperBound,
                value: maxValue,
                onAdjust: { adjust(.maximum, direction: $0) }
            )
            .offset(x: position(for: maxValue) - 22)

            Color.clear
                .contentShape(.rect)
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged(dragChanged)
                        .onEnded { _ in finishEditing() }
                )
                .accessibilityHidden(true)
        }
        .frame(height: 44)
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { trackWidth = $0 }
        .onDisappear(perform: finishEditing)
    }

    /// Divide by decimal ticks so values such as 13.7 match stored chart constants exactly.
    static func snappedValue(_ value: Double, step: Double) -> Double {
        let ticksPerUnit = 1 / step
        return (value * ticksPerUnit).rounded() / ticksPerUnit
    }

    private func position(for value: Double) -> CGFloat {
        guard rangeSpan > 0 else { return 0 }
        return CGFloat((value - range.lowerBound) / rangeSpan) * trackWidth
    }

    private func dragChanged(_ value: DragGesture.Value) {
        guard trackWidth > 0, rangeSpan > 0 else { return }
        let relativeX = Double(value.location.x / trackWidth)
        let newValue = Self.snappedValue(range.lowerBound + relativeX * rangeSpan, step: step)
        let clamped = min(max(range.lowerBound, newValue), range.upperBound)
        if !isDragging {
            isDragging = true
            onEditingChanged?(true)
        }
        if draggingHandle == nil {
            if abs(clamped - minValue) < abs(clamped - maxValue) {
                draggingHandle = .minimum
            } else if abs(clamped - minValue) > abs(clamped - maxValue) {
                draggingHandle = .maximum
            } else if value.translation.width != 0 {
                draggingHandle = value.translation.width < 0 ? .minimum : .maximum
            }
        }
        switch draggingHandle {
        case .minimum: updateRange(minimum: min(clamped, maxValue), maximum: maxValue)
        case .maximum: updateRange(minimum: minValue, maximum: max(clamped, minValue))
        case nil: break
        }
    }

    private func adjust(_ handle: RangeSliderHandle, direction: AccessibilityAdjustmentDirection) {
        let delta: Double
        switch direction {
        case .increment: delta = step
        case .decrement: delta = -step
        @unknown default: return
        }
        onEditingChanged?(true)
        let current = handle == .minimum ? minValue : maxValue
        let value = min(max(Self.snappedValue(current + delta, step: step), range.lowerBound), range.upperBound)
        switch handle {
        case .minimum: updateRange(minimum: min(value, maxValue), maximum: maxValue)
        case .maximum: updateRange(minimum: minValue, maximum: max(value, minValue))
        }
        onEditingChanged?(false)
    }

    private func finishEditing() {
        guard isDragging else { return }
        draggingHandle = nil
        isDragging = false
        onEditingChanged?(false)
    }

    private func updateRange(minimum: Double, maximum: Double) {
        if let onRangeChange {
            onRangeChange(minimum, maximum)
        } else {
            minValue = minimum
            maxValue = maximum
        }
    }
}
