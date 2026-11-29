import SwiftUI

struct BestTableLevelRangeFilter: View {
    @Binding var minimum: Double
    @Binding var maximum: Double
    let isActive: Bool

    var body: some View {
        VStack {
            HStack {
                Text("filter.levelRange")
                    .foregroundStyle(.secondary)
                Spacer()
                let minimumLabel = minimum.formatted(.number.precision(.fractionLength(1)))
                let maximumLabel = maximum.formatted(.number.precision(.fractionLength(1)))
                Text("\(minimumLabel) - \(maximumLabel)")
                    .monospacedDigit()
                    .bold()
                    .foregroundStyle(isActive ? AnyShapeStyle(.tint) : AnyShapeStyle(.secondary))
            }

            RangeSlider(
                minValue: $minimum, maxValue: $maximum, range: 1...15, step: 0.1, isActive: isActive
            )
            .disabled(!isActive)
            .padding(.horizontal)
        }
    }
}
