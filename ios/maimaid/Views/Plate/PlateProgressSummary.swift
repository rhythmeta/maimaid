import SwiftUI

struct PlateProgressSummary: View {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.colorScheme) private var colorScheme
    @State private var collectibles = CollectibleStore.shared

    let selection: PlateProgressSnapshot.Selection
    let completed: Int
    let total: Int

    private var title: String {
        let prefix = PlateCollectibleMatcher.platePrefix(for: selection.group)
        return String(localized: "plate.progress.title \(prefix) \(selection.plate.shortName)")
    }

    private var subtitle: String {
        let difficulty = PlateProgressSnapshot.Selection.difficultyLabel(selection.difficulty)
        return "\(selection.group.displayName) · \(difficulty) · \(selection.plate.localizedName)"
    }

    var body: some View {
        let progress = total > 0 ? Double(completed) / Double(total) : 0
        let accent = Color(hex: selection.plate.color)
        let layout = dynamicTypeSize.isAccessibilitySize ? AnyLayout(VStackLayout(alignment: .leading))
            : AnyLayout(HStackLayout(alignment: .top))

        VStack(alignment: .leading, spacing: 14) {
            layout {
                VStack(alignment: .leading) {
                    Text(title)
                        .font(.title3.bold())
                    Text(subtitle)
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading)

                Text(progress, format: .percent.precision(.fractionLength(0)).rounded(rule: .down))
                    .font(.headline.monospacedDigit().bold())
                    .foregroundStyle(accent)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(accent.opacity(0.12), in: .capsule)
                    .fixedSize()
            }

            if let item = PlateCollectibleMatcher.match(
                group: selection.group, plate: selection.plate, items: collectibles.items
            ), let image = item.image, !image.isEmpty {
                NavigationLink(value: item) {
                    CollectibleImageView(item: item)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text(item.name))
            }

            ProgressView(value: progress)
                .tint(accent)

            layout {
                PlateProgressMetric(title: "plate.summary.completed", value: completed, tint: accent)
                PlateProgressMetric(title: "plate.summary.remaining", value: max(total - completed, 0))
                PlateProgressMetric(title: "plate.summary.total", value: total)
            }
        }
        .padding()
        .background(
            colorScheme == .dark ? AnyShapeStyle(.background.secondary) : AnyShapeStyle(.background),
            in: .rect(cornerRadius: 20)
        )
        .task { await collectibles.load() }
    }
}
