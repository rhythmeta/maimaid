import SwiftUI

struct ConstantTableSummaryView: View {
    @Binding var utageOnly: Bool

    var body: some View {
        Toggle(isOn: $utageOnly) {
            Text(utageOnly
                 ? .ConstantTablePage.constantTableUtageOnly
                 : .ConstantTablePage.constantTableRegularOnly)
        }
    }
}
