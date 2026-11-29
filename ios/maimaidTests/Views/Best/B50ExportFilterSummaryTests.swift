import CoreGraphics
import Foundation
import Testing
@testable import maimaid

@MainActor
struct B50ExportFilterSummaryTests {
    @Test("A narrowed constant range follows difficulty and shows both inclusive endpoints")
    func activeConstantRange() throws {
        let layout = try #require(summary(BestTableFilterSettings(
            selectedDifficulties: ["master"], minLevel: 13.7, maxLevel: 14
        )))

        #expect(valueText(layout, group: "level") == "13.7 – 14.0")
        #expect(layout.texts.filter { $0.size == 9.5 }.map(\.text) == [
            labels.filterGroupLabels["difficulty"], labels.filterGroupLabels["level"]
        ].compactMap { $0 })
        verifyBounds(layout)
    }

    @Test("Dormant and full ranges do not add an export annotation")
    func inactiveConstantRanges() throws {
        let dormant = BestTableFilterSettings(minLevel: 13.7, maxLevel: 14)
        #expect(summary(dormant) == nil)
        let defaultRange = try #require(summary(BestTableFilterSettings(selectedDifficulties: ["master"])))
        #expect(defaultRange.texts.contains { $0.text == labels.filterGroupLabels["level"] } == false)
        let theoretical = try #require(summary(BestTableFilterSettings(
            selectedDifficulties: ["master"], minLevel: 13.7, maxLevel: 14
        ), theoretical: true))
        #expect(theoretical.texts.map(\.text) == [labels.theoreticalTitle, labels.versionConstant])
    }

    @Test("Unfiltered default exports retain their original header")
    func defaultSettings() {
        #expect(summary() == nil)
    }

    @Test("Nondefault constants add only a compact configuration row", arguments: [
        Best50ConstantMode.fitted, .version
    ])
    func changedConstants(mode: Best50ConstantMode) throws {
        let layout = try #require(summary(mode: mode))
        let modeLabel = mode == .fitted ? labels.fittedConstant : labels.versionConstant

        #expect(layout.texts.map(\.text) == [labels.configurationTitle, modeLabel])
        #expect(layout.top == 228)
        #expect(layout.backgroundBottom == 267)
        #expect(layout.texts.map(\.baseline) == [251, 251])
    }

    @Test("Theoretical exports ignore saved filters and force version constants")
    func theoreticalSettings() throws {
        let filters = BestTableFilterSettings(selectedDifficulties: ["basic"], selectedFC: ["AP+"])
        let layout = try #require(summary(filters, theoretical: true, mode: .fitted))

        #expect(layout.texts.map(\.text) == [labels.theoreticalTitle, labels.versionConstant])
        #expect(layout.backgroundBottom == 267)
    }

    @Test("Every filter group has the shared order and compact spacing")
    func groupOrderAndSpacing() throws {
        let filters = BestTableFilterSettings(
            selectedDifficulties: ["basic"], selectedCategories: ["GENRE"], selectedTypes: ["dx"],
            selectedRanks: ["SSS+"], selectedDXStars: [5], selectedFC: ["AP+"], selectedFS: ["FDX+"]
        )
        let layout = try #require(summary(filters))
        let groups = layout.texts.filter { $0.size == 9.5 }

        #expect(groups.map(\.text) == groupKeys.map { labels.filterGroupLabels[$0] ?? $0 })
        #expect(groups.allSatisfy { $0.baseline == 276 && $0.tone == .secondary })
        #expect(layout.backgroundBottom == 292)
        let firstLabel = try #require(groups.first)
        let firstValue = try #require(values(layout, group: "difficulty").first)
        #expect(firstValue.x == firstLabel.x + Self.measure(firstLabel.text, 9.5, 500) + 8)
        verifyBounds(layout)
    }

    @Test("Aliases and selection order normalize to canonical colored values")
    func canonicalValues() throws {
        let filters = BestTableFilterSettings(
            selectedDifficulties: ["re:MASTER", " BASIC ", "advanced", "EXPERT", "MASTER", "remaster"],
            selectedCategories: [" 乙 ", "甲", "乙", "", " "],
            selectedTypes: ["standard", "STD", " DX "],
            selectedRanks: [" ss+ ", "SSS+", "sss", "S"],
            selectedDXStars: [5, 0, 3],
            selectedFC: ["AP+", "app", "ap", "fc+", "FCP", "FC"],
            selectedFS: ["fsdp", "fdx+", "fsd", "fsp", "fs", "s", "sync"]
        )
        let layout = try #require(summary(filters))

        #expect(valueText(layout, group: "difficulty") == "Basic / Advanced / Expert / Master / Re:Master")
        #expect(valueText(layout, group: "genre") == "乙 / 甲")
        #expect(valueText(layout, group: "type") == "DX / STD")
        #expect(valueText(layout, group: "rank") == "SSS+ / SSS / SS+ / S")
        #expect(valueText(layout, group: "stars") == "0 ★ / 3 ★ / 5 ★")
        #expect(valueText(layout, group: "fc") == "AP+ / AP / FC+ / FC")
        #expect(valueText(layout, group: "fs") == "FDX+ / FDX / FS+ / FS / SYNC")
        #expect(values(layout, group: "difficulty").map(\.tone) == [.basic, .advanced, .expert, .master, .remaster])
        #expect(values(layout, group: "fc").map(\.tone) == [.ap, .ap, .fc, .fc])
        #expect(values(layout, group: "fs").map(\.tone) == [.fdx, .fdx, .fs, .fs, .fs])
        verifyBounds(layout)
    }

    @Test("Dense chart and result criteria separate before values are squeezed")
    func denseGroupsSeparate() throws {
        let filters = BestTableFilterSettings(
            selectedDifficulties: ["basic"], selectedCategories: ["GENRE"], selectedTypes: ["dx"],
            selectedRanks: ["SSS+"], selectedDXStars: [5], selectedFC: ["AP+"], selectedFS: ["FDX+"]
        )
        let wideMeasure: (String, CGFloat, Int) -> CGFloat = { text, size, weight in
            if size == 9.5 { return 50 }
            if size == 11 && ["Basic", "GENRE", "DX"].contains(text) { return 200 }
            if size == 11 && ["SSS+", "5 ★", "AP+", "FDX+"].contains(text) { return 150 }
            return Self.measure(text, size, weight)
        }
        let layout = try #require(B50ExportFilterSummary.layout(
            filters: filters, theoretical: false, constantMode: .server, labels: labels, measure: wideMeasure
        ))

        #expect(layout.texts.filter { $0.size == 9.5 }.map(\.baseline) == [276, 276, 276, 298, 298, 298, 298])
        #expect(layout.backgroundBottom == 314)
        verifyBounds(layout, measure: wideMeasure)
    }

    @Test("Long category values wrap without dropping CJK characters or emoji graphemes", arguments: [
        "中文分类与动画音乐", "日本語のゲーム音楽カテゴリ", "e\u{301}👩‍💻"
    ])
    func longCategoryWrapping(unit: String) throws {
        let category = String(repeating: unit, count: 120)
        let layout = try #require(summary(BestTableFilterSettings(selectedCategories: [category])))
        let fragments = values(layout, group: "genre")

        #expect(fragments.map(\.text).joined() == category)
        #expect(Set(fragments.map(\.baseline)).count > 1)
        let characters = Set(category.map(String.init))
        #expect(fragments.allSatisfy { fragment in fragment.text.allSatisfy { characters.contains(String($0)) } })
        #expect(layout.backgroundBottom == layout.texts.map(\.baseline).max().map { $0 + 16 })
        verifyBounds(layout)
    }

    @Test("An unusually wide grapheme scales whole instead of overflowing")
    func wideGrapheme() throws {
        let category = "e\u{301}"
        let wideMeasure: (String, CGFloat, Int) -> CGFloat = { text, size, weight in
            text == category ? size * 200 : Self.measure(text, size, weight)
        }
        let layout = try #require(B50ExportFilterSummary.layout(
            filters: BestTableFilterSettings(selectedCategories: [category]), theoretical: false,
            constantMode: .server, labels: labels, measure: wideMeasure
        ))
        let fragment = try #require(values(layout, group: "genre").first)

        #expect(fragment.text == category)
        #expect(fragment.size < 11)
        verifyBounds(layout, measure: wideMeasure)
    }

    @Test("Summary labels are translated with the requested export locale", arguments: [
        ("en", "Filtered scores", "Difficulty"), ("zh-Hans", "筛选成绩", "难度"),
        ("zh-Hant", "篩選成績", "難度"), ("ja", "絞り込み結果", "難易度")
    ])
    func localizedLabels(locale: String, title: String, difficulty: String) {
        let labels = B50ExportLabels(
            userName: "Player", version: "PRiSM PLUS", constantMode: .server,
            server: "cn", locale: Locale(identifier: locale)
        )

        #expect(labels.filterTitle == title)
        #expect(labels.filterGroupLabels["difficulty"] == difficulty)
    }

    private func summary(
        _ filters: BestTableFilterSettings = BestTableFilterSettings(),
        theoretical: Bool = false, mode: Best50ConstantMode = .server
    ) -> B50ExportFilterLayout? {
        B50ExportFilterSummary.layout(
            filters: filters, theoretical: theoretical, constantMode: mode, labels: labels, measure: Self.measure
        )
    }

    private func values(_ layout: B50ExportFilterLayout, group: String) -> [B50ExportFilterText] {
        guard let start = layout.texts.firstIndex(where: {
            $0.size == 9.5 && $0.text == labels.filterGroupLabels[group]
        }) else { return [] }
        return Array(layout.texts.dropFirst(start + 1).prefix { $0.size != 9.5 })
    }

    private func valueText(_ layout: B50ExportFilterLayout, group: String) -> String {
        values(layout, group: group).map(\.text).joined()
    }

    private func verifyBounds(
        _ layout: B50ExportFilterLayout,
        measure: (String, CGFloat, Int) -> CGFloat = B50ExportFilterSummaryTests.measure,
        sourceLocation: SourceLocation = #_sourceLocation
    ) {
        for text in layout.texts {
            #expect(text.x >= 58, sourceLocation: sourceLocation)
            #expect(text.x + measure(text.text, text.size, text.weight) <= 1402.01, sourceLocation: sourceLocation)
            #expect(text.size.isFinite && text.size > 0, sourceLocation: sourceLocation)
            #expect(text.baseline + 16 <= layout.backgroundBottom, sourceLocation: sourceLocation)
        }
    }

    nonisolated private static func measure(_ text: String, _ size: CGFloat, _ weight: Int) -> CGFloat {
        text.unicodeScalars.reduce(0) { width, scalar in
            if scalar.properties.generalCategory == .nonspacingMark || scalar.value == 0x200d { return width }
            return width + (scalar.value > 0xff ? size : size * 0.6)
        }
    }

    private let groupKeys = ["difficulty", "genre", "type", "rank", "stars", "fc", "fs"]
    private let labels = B50ExportLabels(
        userName: "Player", version: "PRiSM PLUS", constantMode: .server,
        server: "cn", locale: Locale(identifier: "en")
    )
}
