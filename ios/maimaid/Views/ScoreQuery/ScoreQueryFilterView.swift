import SwiftUI

struct ScoreQueryFilterView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme
    @Binding var settings: ScoreQueryFilterSettings

    let categories: [String]
    let versions: [String]

    private let difficulties = [
        (value: "basic", label: "Basic"),
        (value: "advanced", label: "Advanced"),
        (value: "expert", label: "Expert"),
        (value: "master", label: "Master"),
        (value: "remaster", label: "Re:Master")
    ]
    private let types = [
        (value: "dx", label: "DX"),
        (value: "std", label: "STD")
    ]
    private let ranks = ["SSS+", "SSS", "SS+", "SS", "S+", "S", "AAA", "AA", "A", "BBB", "BB", "B", "C", "D"]
    private let fcOptions = ["AP+", "AP", "FC+", "FC"]
    private let fsOptions = ["FDX+", "FDX", "FS+", "FS"]

    var body: some View {
        NavigationStack {
            Form {
                // 难度与定数区间同一个 section：区间挂在难度上，没选难度时禁用。
                Section {
                    FlowLayout(spacing: 10) {
                        ForEach(difficulties, id: \.value) { difficulty in
                            FilterChip(
                                title: difficulty.label,
                                isSelected: settings.selectedDifficulties.contains(difficulty.value),
                                color: ThemeUtils.colorForDifficulty(difficulty.value, nil, colorScheme)
                            ) {
                                toggle(difficulty.value, in: &settings.selectedDifficulties)
                            }
                        }
                    }

                    LevelRangeFilter(
                        minimum: $settings.minLevel,
                        maximum: $settings.maxLevel,
                        isActive: !settings.selectedDifficulties.isEmpty,
                        isEnabled: !settings.selectedDifficulties.isEmpty
                    )
                } header: {
                    Text("filter.difficulty")
                } footer: {
                    Text("filter.levelRange.hint")
                }

                Section("filter.category") {
                    FlowLayout(spacing: 10) {
                        ForEach(categories, id: \.self) { category in
                            FilterChip(
                                title: category,
                                isSelected: settings.selectedCategories.contains(category),
                                color: .blue
                            ) {
                                toggle(category, in: &settings.selectedCategories)
                            }
                        }
                    }
                }

                Section("filter.version") {
                    FlowLayout(spacing: 10) {
                        ForEach(versions, id: \.self) { version in
                            FilterChip(
                                title: version,
                                isSelected: settings.selectedVersions.contains(version),
                                color: .blue
                            ) {
                                toggle(version, in: &settings.selectedVersions)
                            }
                        }
                    }
                }

                Section("filter.type") {
                    FlowLayout(spacing: 10) {
                        ForEach(types, id: \.value) { type in
                            FilterChip(
                                title: type.label,
                                isSelected: settings.selectedTypes.contains(type.value),
                                color: type.value == "dx" ? .orange : .blue
                            ) {
                                toggle(type.value, in: &settings.selectedTypes)
                            }
                        }
                    }
                }

                Section("scoreQuery.badge.rank") {
                    FlowLayout(spacing: 10) {
                        ForEach(ranks, id: \.self) { rank in
                            FilterChip(
                                title: rank,
                                isSelected: settings.selectedRanks.contains(rank),
                                color: RatingUtils.colorForRank(rank)
                            ) {
                                toggle(rank, in: &settings.selectedRanks)
                            }
                        }
                    }
                }

                DXStarFilterSection(selection: $settings.selectedDXStars)

                Section("scoreQuery.badge.fc") {
                    FlowLayout(spacing: 10) {
                        ForEach(fcOptions, id: \.self) { fc in
                            FilterChip(
                                title: fc,
                                isSelected: settings.selectedFC.contains(fc),
                                color: ThemeUtils.fcColor(fc)
                            ) {
                                toggle(fc, in: &settings.selectedFC)
                            }
                        }
                    }
                }

                Section("scoreQuery.badge.fs") {
                    FlowLayout(spacing: 10) {
                        ForEach(fsOptions, id: \.self) { fs in
                            FilterChip(
                                title: fs,
                                isSelected: settings.selectedFS.contains(fs),
                                color: ThemeUtils.fsColor(fs)
                            ) {
                                toggle(fs, in: &settings.selectedFS)
                            }
                        }
                    }
                }
            }
            .navigationTitle("filter.title")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        withAnimation(.spring(response: 0.3)) {
                            settings = ScoreQueryFilterSettings()
                        }
                    } label: {
                        Image(systemName: "arrow.counterclockwise")
                    }
                    .accessibilityLabel(Text("filter.reset"))
                    .disabled(settings.isEmpty)
                }

                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        dismiss()
                    } label: {
                        Image(systemName: "checkmark")
                            .fontWeight(.semibold)
                    }
                    .accessibilityLabel(Text("filter.done"))
                }
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }

    private func toggle(_ value: String, in selection: inout Set<String>) {
        if selection.contains(value) {
            selection.remove(value)
        } else {
            selection.insert(value)
        }
    }
}
