import SwiftUI

/// 曲库 / 随机歌曲 / 定数表共用的筛选表单。视觉与 Best 50 设置一致：原生 Form + Section + FilterChip。
struct FilterView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme
    @Binding var settings: FilterSettings

    let allCategories: [String]
    let allVersions: [String]
    var showsDifficultyAndType: Bool = true
    var persistsQuickFilters: Bool = true
    var resetSettings: FilterSettings?

    private let difficulties = [
        (value: "basic", label: "Basic"),
        (value: "advanced", label: "Advanced"),
        (value: "expert", label: "Expert"),
        (value: "master", label: "Master"),
        (value: "remaster", label: "Re:Master")
    ]
    private let allTypes = ["dx", "std", "utage"]

    /// 最新版本在前，和 Best 50 设置的版本菜单一致。
    private var sortedVersions: [String] {
        allVersions.sorted { ThemeUtils.versionSortOrder($0) > ThemeUtils.versionSortOrder($1) }
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("filter.quick") {
                    Toggle("filter.favorites", isOn: $settings.showFavoritesOnly)
                    Toggle("filter.hideDeleted", isOn: $settings.hideDeletedSongs)
                    Toggle("filter.playableOnly", isOn: $settings.showOnlyPlayableSongs)
                }

                if showsDifficultyAndType {
                    Section {
                        FlowLayout(spacing: 10) {
                            ForEach(difficulties, id: \.value) { difficulty in
                                FilterChip(
                                    title: difficulty.label,
                                    isSelected: settings.selectedDifficulties.contains(difficulty.value),
                                    color: ThemeUtils.colorForDifficulty(difficulty.value, nil, colorScheme)
                                ) {
                                    toggleValue(difficulty.value, in: &settings.selectedDifficulties)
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
                }

                Section("filter.category") {
                    FlowLayout(spacing: 10) {
                        ForEach(allCategories, id: \.self) { category in
                            FilterChip(
                                title: category,
                                isSelected: settings.selectedCategories.contains(category),
                                color: .blue
                            ) {
                                toggleValue(category, in: &settings.selectedCategories)
                            }
                        }
                    }
                }

                Section("filter.version") {
                    FlowLayout(spacing: 10) {
                        ForEach(sortedVersions, id: \.self) { version in
                            FilterChip(
                                title: version,
                                isSelected: settings.selectedVersions.contains(version),
                                color: .blue
                            ) {
                                toggleValue(version, in: &settings.selectedVersions)
                            }
                        }
                    }
                }

                if showsDifficultyAndType {
                    Section("filter.type") {
                        FlowLayout(spacing: 10) {
                            ForEach(allTypes, id: \.self) { type in
                                FilterChip(
                                    title: type.uppercased(),
                                    isSelected: settings.selectedTypes.contains(type),
                                    color: type == "dx" ? .orange : .blue
                                ) {
                                    toggleValue(type, in: &settings.selectedTypes)
                                }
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
                            settings = resetSettings ?? FilterSettings()
                        }
                    } label: {
                        Image(systemName: "arrow.counterclockwise")
                    }
                    .accessibilityLabel(Text("filter.reset"))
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
            .onChange(of: settings.hideDeletedSongs) { _, newValue in
                if persistsQuickFilters { UserDefaults.app.hideDeletedSongs = newValue }
            }
            .onChange(of: settings.showOnlyPlayableSongs) { _, newValue in
                if persistsQuickFilters { UserDefaults.app.showOnlyPlayableSongs = newValue }
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
    }

    private func toggleValue(_ value: String, in selection: inout Set<String>) {
        if selection.contains(value) {
            selection.remove(value)
        } else {
            selection.insert(value)
        }
    }
}

// MARK: - Components

struct FilterChip: View {
    let title: String
    let isSelected: Bool
    var color: Color = .blue
    let action: @MainActor () -> Void

    var body: some View {
        Button {
            MainActor.assumeIsolated {
                action()
            }
        } label: {
            Text(title)
                .font(.system(size: 13, weight: .semibold))
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .foregroundStyle(isSelected ? .white : .primary)
                .background(
                    isSelected ? color : Color.primary.opacity(0.06),
                    in: Capsule()
                )
                .overlay(
                    Capsule()
                        .strokeBorder(isSelected ? color.opacity(0.3) : Color.primary.opacity(0.08), lineWidth: 1)
                )
        }
        .buttonStyle(.plain)
        .animation(.spring(response: 0.25), value: isSelected)
    }
}

// Simple FlowLayout for wrapping chips
struct FlowLayout: Layout {
    var spacing: CGFloat = 8
    var rowSpacing: CGFloat? = nil
    var alignsTrailing = false

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = computeRows(subviews: subviews, proposal: proposal)
        if rows.isEmpty { return .zero }

        let totalHeight = rows.reduce(0) { $0 + $1.height } + CGFloat(rows.count - 1) * (rowSpacing ?? spacing)
        let maxWidth = rows.reduce(0) { max($0, $1.width) }

        return CGSize(width: maxWidth, height: totalHeight)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let rows = computeRows(subviews: subviews, proposal: proposal)
        var rowOriginY = bounds.minY

        for row in rows {
            var itemOriginX = alignsTrailing ? bounds.maxX - row.width : bounds.minX
            for index in row.range {
                let size = subviews[index].sizeThatFits(.unspecified)
                subviews[index].place(
                    at: CGPoint(x: itemOriginX, y: rowOriginY),
                    proposal: ProposedViewSize(size)
                )
                itemOriginX += size.width + spacing
            }
            rowOriginY += row.height + (rowSpacing ?? spacing)
        }
    }

    private struct Row {
        var range: Range<Int>
        var width: CGFloat
        var height: CGFloat
    }

    private func computeRows(subviews: Subviews, proposal: ProposedViewSize) -> [Row] {
        var rows: [Row] = []
        let maxWidth = proposal.width ?? .infinity

        var currentX: CGFloat = 0
        var currentRowStart = 0
        var currentRowHeight: CGFloat = 0

        for (index, subview) in subviews.enumerated() {
            let size = subview.sizeThatFits(.unspecified)

            if currentX + size.width > maxWidth && index > currentRowStart {
                rows.append(Row(range: currentRowStart..<index, width: currentX - spacing, height: currentRowHeight))
                currentX = 0
                currentRowStart = index
                currentRowHeight = 0
            }

            currentX += size.width + spacing
            currentRowHeight = max(currentRowHeight, size.height)
        }

        if currentRowStart < subviews.count {
            rows.append(
                Row(range: currentRowStart..<subviews.count, width: currentX - spacing, height: currentRowHeight))
        }

        return rows
    }
}
