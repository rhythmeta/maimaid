import CoreGraphics
import Testing
@testable import maimaid

@MainActor
struct ConstantTableExportLayoutTests {
    @Test("Sparse groups share rows and dense groups keep their own rows", arguments: [false, true])
    func packedSections(scores: Bool) {
        let frames = ConstantTableExportLayout.sectionFrames(counts: [1, 2, 13, 12, 1], includesScores: scores)
        let height: CGFloat = scores ? 193 : 157
        #expect(frames.map(\.minX) == [0, 254, 0, 0, 0])
        #expect(frames[1].minY == 0)
        #expect(frames[2].minY == height)
        #expect(frames[3].minY == height + (scores ? 358 : 286))
        #expect(frames[4].minY == frames[3].maxY)
        #expect(frames.allSatisfy { $0.maxX <= 1372 })
    }

    @Test("Sparse exports fit 91 charts across 44 groups in 14 rows")
    func sparsePoster() {
        let counts = [1, 1, 1, 2, 2, 1, 3, 2, 2, 2, 1, 1, 3, 3, 2, 1, 1, 2, 2, 1, 1, 1,
                      2, 2, 3, 1, 1, 1, 1, 3, 2, 5, 2, 1, 2, 1, 4, 1, 4, 2, 8, 6, 1, 2]
        let frames = ConstantTableExportLayout.sectionFrames(counts: counts, includesScores: false)
        #expect(frames.count == 44)
        let bottom = frames.last?.maxY ?? 0
        #expect(bottom == 2198)
    }
}
