import SwiftUI

struct ConstantTableSettingsView: View {
    @Environment(\.colorScheme) private var colorScheme
    @Bindable var model: ConstantTableViewModel

    private var cardBackground: AnyShapeStyle { constantTableCardBackground(colorScheme) }

    var body: some View {
        @Bindable var preferences = model.preferences
        Section {
            ConstantTableRangeControl(
                title: .ConstantTablePage.constantTableLowerBound,
                value: $model.minimumLevel, onEditingChanged: model.finishRangeChange
            )
            .disabled(preferences.settings.utageOnly)
            .listRowBackground(
                UnevenRoundedRectangle(topLeadingRadius: 24, topTrailingRadius: 24)
                    .fill(cardBackground)
            )
            .listRowSeparator(.hidden, edges: .top)
            ConstantTableRangeControl(
                title: .ConstantTablePage.constantTableUpperBound,
                value: $model.maximumLevel, onEditingChanged: model.finishRangeChange
            )
            .disabled(preferences.settings.utageOnly)
            .listRowBackground(Rectangle().fill(cardBackground))
            Toggle("scoreQuery.export.mode.scores", isOn: $preferences.settings.includeScores)
                .listRowBackground(Rectangle().fill(cardBackground))
            ConstantTableSummaryView(utageOnly: $preferences.settings.utageOnly)
                .listRowBackground(
                    UnevenRoundedRectangle(bottomLeadingRadius: 24, bottomTrailingRadius: 24)
                        .fill(cardBackground)
                )
                .listRowSeparator(.hidden, edges: .bottom)
        } header: {
            Text(.ConstantTablePage.constantTableSettingsTitle)
        }
    }
}

/// Settings rows and table section cards share one surface, so both stay readable in dark mode.
func constantTableCardBackground(_ colorScheme: ColorScheme) -> AnyShapeStyle {
    colorScheme == .dark ? AnyShapeStyle(.background.secondary) : AnyShapeStyle(.background)
}
