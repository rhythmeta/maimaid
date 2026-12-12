import SwiftUI

struct CollectibleInfoSection: View {
    let title: LocalizedStringResource
    let value: String
    let translation: String?
    var original: String?
    @Environment(DetailToast.self) private var toast

    var body: some View {
        let label = String(localized: title)
        Section {
            Button(value) { toast.copy(original ?? value, label: label) }
                .accessibilityHint("collectible_copy")
            if let translation, !translation.allSatisfy(\.isWhitespace), translation != value {
                Button(translation) { toast.copy(translation, label: label) }
                    .accessibilityHint("collectible_copy")
            }
        } header: {
            Text(title)
        }
        .multilineTextAlignment(.leading)
        .buttonStyle(.plain)
    }
}
