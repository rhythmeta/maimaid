import SwiftUI

struct ConstantTableFilterSheet: View {
    @Bindable var model: ConstantTableViewModel
    let categories: [String]
    let versions: [String]

    var body: some View {
        FilterView(
            settings: $model.filters, allCategories: categories, allVersions: versions,
            showsDifficultyAndType: false, persistsQuickFilters: false,
            resetSettings: ConstantTableSettings().filterSettings
        )
    }
}
