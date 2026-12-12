import SwiftUI

struct CollectibleBrowserView: View {
    private struct Request: Equatable {
        let query: CollectibleQuery
        let revision: String?
    }

    @State private var store = CollectibleStore.shared
    @State private var query: CollectibleQuery = {
        guard let data = UserDefaults.standard.data(forKey: AppStorageKeys.collectibleQuery),
              let saved = try? JSONDecoder().decode(CollectibleQuery.self, from: data) else { return .init() }
        return saved
    }()
    @State private var results: [Collectible]?
    @State private var position = ScrollPosition(edge: .top)

    private var minimumWidth: CGFloat {
        switch query.kind {
        case .title, .plate, .frame: 280
        default: 100
        }
    }

    var body: some View {
        let request = Request(query: query, revision: store.revision)
        ScrollView {
            VStack(alignment: .leading) {
                if query.kind == .title {
                    Picker("collectible_rarity", selection: $query.rarity) {
                        Text("collectible_all").tag(nil as CollectibleRarity?)
                        ForEach(CollectibleRarity.allCases, id: \.self) { tier in
                            Text(tier.label).tag(tier)
                        }
                    }
                    .pickerStyle(.segmented)
                }
                if store.failed {
                    HStack {
                        Text("collectible_error")
                        Spacer()
                        Button("chart.preview.retry") { Task { await store.refresh() } }
                    }
                }
                if let results, !results.isEmpty {
                    Text("collectible_count \(results.count)")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: minimumWidth))]) {
                        ForEach(results, id: \.key) { item in
                            NavigationLink(value: item) { CollectibleCard(item: item) }
                                .buttonStyle(.plain)
                        }
                    }
                } else if store.isLoading || results == nil {
                    ProgressView("collectible_loading").frame(maxWidth: .infinity)
                } else if !store.failed {
                    ContentUnavailableView("collectible_empty", systemImage: "magnifyingglass")
                }
            }
            .padding()
        }
        .scrollPosition($position)
        .scrollDismissesKeyboard(.interactively)
        .background(Color(.systemGroupedBackground))
        .navigationTitle("home_collectibles")
        .searchable(text: $query.text, prompt: "collectible_search")
        .toolbar { CollectibleToolbar(query: $query) }
        .refreshable { await store.refresh() }
        .task { await store.load() }
        .task(id: request) {
            let matches = await request.query.filter(store.items)
            guard !Task.isCancelled else { return }
            results = matches
        }
        .onChange(of: query) {
            position.scrollTo(edge: .top)
            UserDefaults.standard.set(try? JSONEncoder().encode(query), forKey: AppStorageKeys.collectibleQuery)
        }
    }
}
