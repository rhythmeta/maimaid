import SwiftUI

/// 定数区间滑杆。`isActive` 决定高亮（区间是否在生效），`isEnabled` 单独控制是否可拖动：
/// Best 表在没选难度前禁用，成绩查询则一直可拖。
struct LevelRangeFilter: View {
    @Binding var minimum: Double
    @Binding var maximum: Double
    let isActive: Bool
    var isEnabled: Bool = true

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
            .disabled(!isEnabled)
            .padding(.horizontal)
        }
    }
}
