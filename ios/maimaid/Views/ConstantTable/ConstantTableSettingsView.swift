import SwiftUI

struct ConstantTableSettingsView: View {
    @Bindable var model: ConstantTableViewModel

    var body: some View {
        @Bindable var preferences = model.preferences
        Section {
            ConstantTableRangeControl(
                title: .ConstantTablePage.constantTableLowerBound,
                value: $model.minimumLevel, onEditingChanged: model.finishRangeChange
            )
            .listRowBackground(
                UnevenRoundedRectangle(topLeadingRadius: 24, topTrailingRadius: 24)
                    .fill(.background)
            )
            .listRowSeparator(.hidden, edges: .top)
            ConstantTableRangeControl(
                title: .ConstantTablePage.constantTableUpperBound,
                value: $model.maximumLevel, onEditingChanged: model.finishRangeChange
            )
            .listRowBackground(Rectangle().fill(.background))
            Toggle("scoreQuery.export.mode.scores", isOn: $preferences.settings.includeScores)
                .listRowBackground(
                    UnevenRoundedRectangle(bottomLeadingRadius: 24, bottomTrailingRadius: 24)
                        .fill(.background)
                )
                .listRowSeparator(.hidden, edges: .bottom)
        } header: {
            Text(.ConstantTablePage.constantTableSettingsTitle)
        } footer: {
            VStack(alignment: .leading) {
                ConstantTableSummaryView(
                    chartCount: model.chartCount, sectionCount: model.sections.count,
                    isLoading: model.isLoading
                )
                if preferences.settings.includeScores {
                    Text(.ConstantTablePage.constantTableScoresDescription)
                }
            }
        }
    }
}
