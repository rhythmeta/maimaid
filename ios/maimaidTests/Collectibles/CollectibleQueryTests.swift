import Foundation
import Testing
@testable import maimaid

struct CollectibleQueryTests {
    private let sample = [
        Collectible(kind: .title, id: 101, name: "ＭＡＩ", rare: .gold),
        Collectible(kind: .title, id: 1, name: "mai", rare: .silver),
        Collectible(kind: .icon, id: 1, name: "", image: "icon/1.png"),
        Collectible(kind: .plate, id: 1, name: "plate", image: "plate/1.webp"),
        Collectible(kind: .frame, id: 1, name: "missing"),
        Collectible(kind: .partner, id: 1, name: "partner", image: "partner/1.webp"),
        Collectible(kind: .chara, id: 101, name: "でらっくま", image: "chara/101.webp")
    ]

    @Test func searchCombinesWidthRarityCategoryAndExactID() async throws {
        var query = CollectibleQuery(text: " mai ", rarity: .gold)
        #expect(await query.filter(sample) == [sample[0]])
        query.rarity = .rainbow
        #expect(await query.filter(sample).isEmpty)
        query.kind = .chara
        #expect(query.rarity == nil)
        query.text = "っく"
        #expect(await query.filter(sample) == [sample[6]])
        query = CollectibleQuery(text: "１")
        #expect(await query.filter(sample).map(\.id) == [1, 101])
        query = CollectibleQuery(kind: .icon, text: "000001")
        #expect(await query.filter(sample) == [sample[2]])
        let data = try JSONEncoder().encode(query)
        #expect(try JSONDecoder().decode(CollectibleQuery.self, from: data) == query)
    }

    @Test func blankNameIsSearchableBySpaceAndPlaceholder() async {
        let items = sample + [Collectible(kind: .title, id: 258147, name: "　", rare: .gold)]
        for text in [" ", "　", "空白称号", "blank"] {
            #expect(await CollectibleQuery(text: text).filter(items).map(\.id) == [258147])
        }
    }

    @Test func numericAndNormalizedNameOrder() async {
        let icons = [
            Collectible(kind: .icon, id: 2, name: "Ｚoo"), Collectible(kind: .icon, id: 10, name: "apple"),
            Collectible(kind: .icon, id: 8, name: "APPLE"), Collectible(kind: .icon, id: 4, name: "")
        ]
        var query = CollectibleQuery(kind: .icon)
        #expect(await query.filter(icons).map(\.id) == [10, 8, 4, 2])
        query.ascending = true
        #expect(await query.filter(icons).map(\.id) == [2, 4, 8, 10])
        query.sort = .name
        #expect(await query.filter(icons).map(\.id) == [8, 10, 2, 4])
        query.ascending = false
        #expect(await query.filter(icons).map(\.id) == [2, 10, 8, 4])
    }

    @Test func validateBeforeReplacingLocalCatalog() throws {
        func validate(_ items: [Collectible], version: Int = 1, revision: String = "sample") throws {
            try CollectibleIndex(schemaVersion: version, revision: revision, items: items).validate()
        }
        try validate(sample + [Collectible(kind: .title, id: 258147, name: "　", rare: .gold)])
        #expect(throws: CocoaError.self) { try validate(sample, version: 2) }
        #expect(throws: CocoaError.self) { try validate(sample, revision: " ") }
        #expect(throws: CocoaError.self) { try validate(Array(sample.dropLast())) }
        #expect(throws: CocoaError.self) { try validate(sample + [sample[0]]) }
        #expect(throws: CocoaError.self) { try validate(sample + [.init(kind: .title, id: 22, name: "missing")]) }
        #expect(throws: CocoaError.self) {
            try validate(sample + [.init(kind: .icon, id: 12, name: "bad", image: "../12.png")])
        }
    }
}
