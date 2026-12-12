import SwiftUI

struct CollectibleCard: View {
    let item: Collectible

    var body: some View {
        VStack(alignment: .leading) {
            if item.kind == .title {
                TitleRibbon(item: item)
            } else {
                CollectibleImageView(item: item, allowsActions: false)
                Text(item.displayName)
                    .font(.subheadline)
                    .lineLimit(1)
            }
            Text(verbatim: "ID \(item.id)")
                .font(.caption.monospacedDigit())
                .foregroundStyle(.secondary)
        }
        .padding(10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(.secondarySystemGroupedBackground), in: .rect(cornerRadius: 16))
        .accessibilityElement(children: .combine)
    }
}
