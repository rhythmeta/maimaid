import SwiftUI

struct ChartMiscSettingsPanel: View {
    let settings: ChartPreviewSettings
    let onChange: (ChartPreviewSettings) -> Void
    @State private var expanded = false

    var body: some View {
        let binder = ChartSettingsBinder(settings: settings, onChange: onChange)
        ChartSettingsCard(
            title: String(localized: "chart.preview.settings.misc"),
            systemImage: "slider.horizontal.3",
            isExpanded: $expanded
        ) {
            Toggle("chart.preview.settings.disableFullscreenGestures",
                   isOn: binder.binding(\.disableFullscreenGestures))
        }
    }
}
