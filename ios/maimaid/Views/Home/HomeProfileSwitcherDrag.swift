import CoreGraphics
import Foundation
import Observation

@MainActor
@Observable
final class HomeProfileSwitcherDrag {
    enum Destination: Equatable {
        case source
        case option(UUID)
        case outside
    }

    nonisolated static let coordinateSpace = "homeProfileSwitcher"
    nonisolated static let optionsCoordinateSpace = "homeProfileSwitcherOptions"

    var sourceFrame: CGRect = .zero { didSet { updateHighlight() } }
    var optionsFrame: CGRect = .zero { didSet { updateHighlight() } }
    private(set) var highlightedID: UUID?

    private var location: CGPoint?
    private var optionFrames: [UUID: CGRect] = [:]

    func setLocation(_ location: CGPoint?) {
        self.location = location
        updateHighlight()
    }

    func setOptionFrame(_ frame: CGRect?, for id: UUID) {
        optionFrames[id] = frame
        updateHighlight()
    }

    func flightOffset(for id: UUID) -> CGSize? {
        guard let frame = optionFrames[id], !frame.isEmpty, !sourceFrame.isEmpty else { return nil }
        return CGSize(width: frame.minX - sourceFrame.minX, height: frame.minY - sourceFrame.minY)
    }

    func destination(at point: CGPoint) -> Destination {
        if sourceFrame.contains(point) { return .source }
        guard optionsFrame.contains(point) else { return .outside }

        // Later rows draw above earlier ones when they overlap during the reveal.
        let target = optionFrames.lazy.filter { $0.value.contains(point) }
            .max { $0.value.midY < $1.value.midY }
        return target.map { .option($0.key) } ?? .outside
    }

    func reset() {
        setLocation(nil)
        optionsFrame = .zero
        optionFrames.removeAll()
    }

    private func updateHighlight() {
        let target: UUID?
        if let location, case .option(let id) = destination(at: location) {
            target = id
        } else {
            target = nil
        }
        if target != highlightedID { highlightedID = target }
    }
}
