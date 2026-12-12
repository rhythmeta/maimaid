import Testing
@testable import maimaid

@MainActor
struct PlateCollectibleMatcherTests {
    @Test(arguments: [
        (" 熊\n", "熊"),
        ("DX ( 熊 ) (華)", "熊"),
        ("DX () (華)", "華"),
        (" DX ( ) ", "DX ( )"),
        (" DX (熊 ", "DX (熊"),
        ("舞", "舞")
    ])
    func extractsFirstArcadePrefix(raw: String, expected: String) {
        #expect(PlateCollectibleMatcher.platePrefix(for: group(raw)) == expected)
    }

    @Test(arguments: [
        (PlateType.kiwami, "熊極"), (PlateType.sho, "熊将"), (PlateType.shin, "熊神"), (PlateType.maimai, "熊舞舞")
    ])
    func matchesFirstPlateByExactArcadeName(plate: PlateType, name: String) {
        let item = Collectible(kind: .plate, id: 42, name: name, image: "plate/42.webp")
        let items = [
            Collectible(kind: .icon, id: 1, name: name),
            Collectible(kind: .plate, id: 2, name: name + "牌"),
            Collectible(kind: .plate, id: 3, name: "熊极"),
            item,
            Collectible(kind: .plate, id: 43, name: name)
        ]

        let match = PlateCollectibleMatcher.match(group: group("DX (熊)"), plate: plate, items: items)
        #expect(match == item)
    }

    @Test func unpublishedPlateDoesNotUseAnotherGroupOrType() {
        let items = [
            Collectible(kind: .plate, id: 1, name: "華極"),
            Collectible(kind: .plate, id: 2, name: "熊神"),
            Collectible(kind: .title, id: 3, name: "熊極")
        ]
        #expect(PlateCollectibleMatcher.match(group: group("熊"), plate: .kiwami, items: items) == nil)
    }

    private func group(_ prefix: String) -> VersionPlateGroup {
        VersionPlateGroup(
            name: "DX", platePrefix: prefix, versions: ["DX"], isOldFrame: false,
            hasSho: true, includeReMasterByDefault: false
        )
    }
}
