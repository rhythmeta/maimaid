import SwiftUI

struct CollectibleToolbar: ToolbarContent {
    @Binding var query: CollectibleQuery

    var body: some ToolbarContent {
        ToolbarItemGroup(placement: .topBarTrailing) {
            Menu("collectible_category", systemImage: "square.grid.2x2") {
                Picker("collectible_category", selection: $query.kind) {
                    ForEach(CollectibleKind.allCases, id: \.self) { kind in
                        Text(kind.label).tag(kind)
                    }
                }
            }
            Menu("sort.title", systemImage: "arrow.up.arrow.down") {
                Picker("sort.title", selection: $query.sort.animation(.easeInOut)) {
                    Text("collectible_sort_id").tag(CollectibleQuery.Sort.id)
                    Text("collectible_sort_name").tag(CollectibleQuery.Sort.name)
                }
                Divider()
                Button {
                    withAnimation(.easeInOut) { query.ascending.toggle() }
                } label: {
                    Label(query.ascending ? "sort.ascending" : "sort.descending",
                          systemImage: query.ascending ? "arrow.up" : "arrow.down")
                }
            }
        }
    }
}
