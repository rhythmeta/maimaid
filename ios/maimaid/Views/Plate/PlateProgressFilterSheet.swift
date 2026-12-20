import SwiftUI

struct PlateProgressFilterSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme

    let groups: [VersionPlateGroup]
    let selection: PlateProgressSnapshot.Selection
    @Binding var remainingOnly: Bool
    @Binding var sortByProgress: Bool
    let canReset: Bool
    let select: (PlateProgressSnapshot.Selection) -> Void
    let reset: () -> Void

    var body: some View {
        NavigationStack {
            Form {
                Section("filter.quick") {
                    Toggle("plate.filter.remainingOnly", isOn: $remainingOnly)
                    Picker("plate.filter.versionSort", selection: $sortByProgress) {
                        Text("plate.filter.progress").tag(true)
                        Text("sort.default").tag(false)
                    }
                    .tint(.secondary)
                }

                Section("plate.menu.version") {
                    FlowLayout(spacing: 10) {
                        ForEach(groups) { group in
                            let selected = group.preferenceID == selection.group.preferenceID
                            FilterChip(title: group.displayName, isSelected: selected) {
                                select(.init(group: group, difficulty: selection.difficulty, plate: selection.plate))
                            }
                            .accessibilityAddTraits(selected ? .isSelected : [])
                        }
                    }
                }

                Section("plate.menu.difficulty") {
                    FlowLayout(spacing: 10) {
                        ForEach(selection.availableDifficulties, id: \.self) { difficulty in
                            let selected = difficulty == selection.difficulty
                            FilterChip(
                                title: PlateProgressSnapshot.Selection.difficultyLabel(difficulty),
                                isSelected: selected,
                                color: ThemeUtils.colorForDifficulty(difficulty, nil, colorScheme)
                            ) {
                                select(.init(group: selection.group, difficulty: difficulty, plate: selection.plate))
                            }
                            .accessibilityAddTraits(selected ? .isSelected : [])
                        }
                    }
                }

                Section("plate.menu.plate") {
                    FlowLayout(spacing: 10) {
                        ForEach(selection.availablePlates) { plate in
                            let selected = plate == selection.plate
                            FilterChip(
                                title: plate.localizedName, isSelected: selected, color: Color(hex: plate.color)
                            ) {
                                select(.init(group: selection.group, difficulty: selection.difficulty, plate: plate))
                            }
                            .accessibilityAddTraits(selected ? .isSelected : [])
                        }
                    }
                }
            }
            .navigationTitle("filter.title")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("filter.reset", systemImage: "arrow.counterclockwise", action: reset)
                        .disabled(!canReset)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("filter.done", systemImage: "checkmark") { dismiss() }
                }
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }
}
