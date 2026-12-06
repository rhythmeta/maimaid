import SwiftUI

struct BestTableDifficultyFilterSection: View {
    @Binding var filters: BestTableFilterSettings
    @Environment(\.colorScheme) private var colorScheme

    private let difficulties = [
        (value: "basic", label: "Basic"),
        (value: "advanced", label: "Advanced"),
        (value: "expert", label: "Expert"),
        (value: "master", label: "Master"),
        (value: "remaster", label: "Re:Master")
    ]

    var body: some View {
        Section {
            FlowLayout(spacing: 10) {
                ForEach(difficulties, id: \.value) { difficulty in
                    FilterChip(
                        title: difficulty.label,
                        isSelected: filters.selectedDifficulties.contains(difficulty.value),
                        color: ThemeUtils.colorForDifficulty(difficulty.value, nil, colorScheme)
                    ) {
                        if filters.selectedDifficulties.contains(difficulty.value) {
                            filters.selectedDifficulties.remove(difficulty.value)
                        } else {
                            filters.selectedDifficulties.insert(difficulty.value)
                        }
                    }
                }
            }
            LevelRangeFilter(
                minimum: $filters.minLevel, maximum: $filters.maxLevel,
                isActive: !filters.selectedDifficulties.isEmpty,
                isEnabled: !filters.selectedDifficulties.isEmpty
            )
        } header: {
            Text("filter.difficulty")
        } footer: {
            Text("filter.levelRange.hint")
        }
    }
}
