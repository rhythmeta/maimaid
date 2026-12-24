import Foundation
import Testing
@testable import maimaid

struct CollectibleDetailTests {
    @Test(arguments: ["zh-CN", "zh-HK", "zh-Hant", "zh-Hans-TW", "en-US", "ja-JP"])
    func translationsFollowLocale(identifier: String) throws {
        let data = Data(#"""
        {"kind":"title","id":1,"name":"夢","genre":"実績","translations":{
          "zh-Hans":{"genre":"实绩"},"zh-Hant":{"genre":"實績"},"en":{"genre":"Achievement"}}}
        """#.utf8)
        let item = try JSONDecoder().decode(Collectible.self, from: data)
        let expected = ["zh-CN": "实绩", "zh-HK": "實績", "zh-Hant": "實績", "zh-Hans-TW": "实绩",
                        "en-US": "Achievement", "ja-JP": "実績"]
        let translation = item.translation(for: Locale(identifier: identifier))
        #expect(item.descriptionText(translation) == expected[identifier])
        if identifier == "ja-JP" { #expect(translation == nil) }
    }

    @Test func descriptionFallbackAndDeduplication() {
        var item = Collectible(kind: .title, id: 1, name: "夢", genre: "ALL", description: "実績")
        #expect(item.descriptionText(.init(genre: "Hidden")) == "実績")
        item.genre = "実績"
        #expect(item.descriptionText() == "実績")
        item.condition = "実績"
        #expect(item.descriptionText().isEmpty)
    }

    @Test func whitespaceTitleUsesItsCatalogName() {
        let title = Collectible(kind: .title, id: 258147, name: "\u{3000}")
        #expect(title.displayName == "\u{3000}")
        #expect(Collectible(kind: .icon, id: 1, name: "\u{3000}").displayName != "\u{3000}")
    }

    @Test func groupedSongsPreserveSlashesAndExplicitIDsWin() async {
        var item = Collectible(kind: .title, id: 2, name: "test",
                               condition: "A/B[でらっくす]/HERA[スタンダード]/MASTER/ALL PERFECT")
        let ref = CollectibleSong(title: "A/B", chartType: "dx")
        #expect(item.relatedSongs == [ref, .init(title: "HERA", chartType: "std")])
        item.songs = [.init(id: 4, title: "Ａ / Ｂ")]
        #expect(item.relatedSongs == item.songs)
        #expect(await ref.linkedItems(in: [item]) == [item])
        #expect(await CollectibleSong(id: 5, title: "A/B").linkedItems(in: [item]).isEmpty)
        item.songs = nil
        item.condition = "MASTER/ALL PERFECT"
        #expect(item.relatedSongs.isEmpty)
    }

    @Test func partnerAndAwakeningMatches() {
        let title = Collectible(kind: .title, id: 1, name: "test", condition: "乙姫とA+Bのキャラクターを15回覚醒")
        let partner = Collectible(kind: .partner, id: 1, name: "乙姫")
        let companion = Collectible(kind: .chara, id: 1, name: "A+B")
        let other = Collectible(kind: .chara, id: 2, name: "乙姫")
        #expect(title.relatedCharacters(in: [partner, companion, other]) == [partner, companion])
    }
}
