import SwiftUI

struct CollectibleDetailView: View {
    let item: Collectible
    @Environment(\.locale) private var locale
    @State private var store = CollectibleStore.shared
    @State private var toast = DetailToast()

    var body: some View {
        let entry = store.items.first { $0.kind == item.kind && $0.id == item.id } ?? item
        let translation = entry.translation(for: locale)
        let characters = entry.relatedCharacters(in: store.items)
        let songs = entry.relatedSongs
        // Show the actual original name; bracket a whitespace-only
        // name so it stays visible instead of the blank placeholder.
        let originalName = !entry.name.isEmpty && entry.name.allSatisfy(\.isWhitespace)
            ? "「\(entry.name)」" : entry.displayName
        List {
            VStack {
                if entry.kind == .title {
                    Button {
                        toast.copy(entry.name, label: String(localized: "collectible_title"))
                    } label: {
                        TitleRibbon(item: entry)
                    }
                    .accessibilityHint("collectible_copy")
                } else {
                    CollectibleImageView(item: entry)
                        .frame(maxWidth: entry.kind == .plate || entry.kind == .frame ? .infinity : 220)
                    Button(entry.displayName) {
                        toast.copy(entry.name.isEmpty ? entry.displayName : entry.name,
                                   label: String(localized: "collectible_sort_name"))
                    }
                    .font(.title3.bold())
                    .accessibilityHint("collectible_copy")
                }
                Button {
                    toast.copy(String(entry.id), label: String(localized: "collectible_sort_id"))
                } label: {
                    Text(verbatim: "ID \(entry.id)").monospacedDigit().foregroundStyle(.secondary)
                }
                .accessibilityHint("collectible_copy")
            }
            .buttonStyle(.plain)
            .frame(maxWidth: .infinity)
            .listRowBackground(Color.clear)

            if entry.kind == .title || entry.kind == .icon {
                CollectibleProfileButton(item: entry)
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
            }
            if entry.kind == .title {
                CollectibleInfoSection(title: "collectible_original", value: originalName,
                                       translation: translation?.name, original: entry.name)
            }
            if !entry.descriptionText().isEmpty {
                CollectibleInfoSection(title: "collectible_description", value: entry.descriptionText(),
                                       translation: entry.descriptionText(translation))
            }
            if let condition = entry.condition, !condition.allSatisfy(\.isWhitespace) {
                CollectibleInfoSection(title: "collectible_condition", value: condition,
                                       translation: translation?.condition)
            }
            ForEach([CollectibleKind.partner, .chara], id: \.self) { kind in
                let matches = characters.filter { $0.kind == kind }
                if !matches.isEmpty {
                    Section {
                        ForEach(matches, id: \.key) { match in
                            NavigationLink(value: match) {
                                HStack {
                                    CollectibleImageView(item: match, allowsActions: false).frame(width: 56)
                                    VStack(alignment: .leading) {
                                        Text(match.displayName)
                                        Text(verbatim: "ID \(match.id)").font(.caption).foregroundStyle(.secondary)
                                    }
                                }
                            }
                        }
                    } header: {
                        Text(kind == .partner ? "collectible_partners" : "collectible_companions")
                    }
                }
            }
            if !songs.isEmpty { CollectibleSongsSection(references: songs) }
        }
        .navigationTitle("collectible_detail")
        .navigationBarTitleDisplayMode(.inline)
        .modifier(DetailToastModifier(toast: toast))
    }
}
