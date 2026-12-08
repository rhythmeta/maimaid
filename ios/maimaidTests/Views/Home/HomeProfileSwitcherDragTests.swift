import CoreGraphics
import Foundation
import Testing

@testable import maimaid

@MainActor
struct HomeProfileSwitcherDragTests {
    @Test func releaseDistinguishesSourceOptionsAndOutside() {
        let drag = HomeProfileSwitcherDrag()
        let option = UUID()
        drag.sourceFrame = CGRect(x: 16, y: 20, width: 360, height: 92)
        drag.optionsFrame = CGRect(x: 16, y: 120, width: 360, height: 128)
        drag.setOptionFrame(CGRect(x: 16, y: 120, width: 360, height: 60), for: option)
        drag.setOptionFrame(CGRect(x: 16, y: 188, width: 360, height: 60), for: UUID())

        drag.setLocation(CGPoint(x: 180, y: 150))
        #expect(drag.highlightedID == option)
        #expect(drag.destination(at: CGPoint(x: 180, y: 150)) == .option(option))

        drag.setLocation(CGPoint(x: 180, y: 60))
        #expect(drag.highlightedID == nil)
        #expect(drag.destination(at: CGPoint(x: 180, y: 60)) == .source)
        #expect(drag.destination(at: CGPoint(x: 180, y: 116)) == .outside)
        #expect(drag.destination(at: CGPoint(x: 180, y: 184)) == .outside)
        #expect(drag.destination(at: CGPoint(x: 180, y: 260)) == .outside)
    }

    @Test func highlightTracksMovingRowsAndIgnoresClippedAreas() {
        let drag = HomeProfileSwitcherDrag()
        let option = UUID()
        let point = CGPoint(x: 180, y: 145)
        drag.optionsFrame = CGRect(x: 16, y: 120, width: 360, height: 128)
        drag.setLocation(point)
        #expect(drag.highlightedID == nil)

        drag.setOptionFrame(CGRect(x: 16, y: 90, width: 360, height: 60), for: option)
        #expect(drag.highlightedID == option)
        #expect(drag.destination(at: CGPoint(x: 180, y: 115)) == .outside)

        drag.setOptionFrame(nil, for: option)
        #expect(drag.highlightedID == nil)
        #expect(drag.destination(at: point) == .outside)
    }

    @Test func flightStartsAtTheVisibleOptionRelativeToTheSource() {
        let drag = HomeProfileSwitcherDrag()
        let option = UUID()
        drag.sourceFrame = CGRect(x: 16, y: 20, width: 360, height: 92)
        drag.optionsFrame = CGRect(x: 16, y: 120, width: 360, height: 128)

        drag.setOptionFrame(CGRect(x: 20, y: 134, width: 352, height: 58), for: option)
        #expect(drag.destination(at: CGPoint(x: 180, y: 150)) == .option(option))
        #expect(drag.flightOffset(for: option) == CGSize(width: 4, height: 114))

        drag.setOptionFrame(CGRect(x: 16, y: 188, width: 360, height: 60), for: option)
        #expect(drag.flightOffset(for: option) == CGSize(width: 0, height: 168))
    }
}
