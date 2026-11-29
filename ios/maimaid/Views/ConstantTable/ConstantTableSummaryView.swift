import SwiftUI

struct ConstantTableSummaryView: View {
    let chartCount: Int
    let sectionCount: Int
    let isLoading: Bool

    var body: some View {
        HStack {
            Text("scoreQuery.export.regularOnly")
            Spacer()
            if isLoading {
                ProgressView().controlSize(.small)
            } else {
                Text(
                    "\(chartCount.formatted()) \(String(localized: "scoreQuery.export.charts")) · "
                        + "\(sectionCount.formatted()) \(String(localized: "scoreQuery.export.sections"))"
                )
                .monospacedDigit()
            }
        }
        .font(.footnote)
        .foregroundStyle(.secondary)
    }
}
