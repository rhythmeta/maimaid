import SwiftUI

struct PlateFilterMenu<Value: Hashable, Options: View>: View {
    let title: LocalizedStringKey
    let selection: Binding<Value>
    let selectionLabel: String
    let systemImage: String
    @ViewBuilder let options: Options

    var body: some View {
        Menu {
            Picker(title, selection: selection) {
                options
            }
        } label: {
            VStack(alignment: .leading, spacing: 8) {
                Label(title, systemImage: systemImage)
                    .font(.caption.bold())
                    .foregroundStyle(.secondary)
                    .labelStyle(.titleAndIcon)

                HStack(spacing: 6) {
                    Text(selectionLabel)
                        .font(.subheadline.bold())
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.down")
                        .font(.caption.bold())
                        .foregroundStyle(.tertiary)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 54, alignment: .leading)
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 16))
        }
        .accessibilityLabel(Text(title))
        .accessibilityValue(Text(selectionLabel))
    }
}
