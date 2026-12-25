import Foundation

nonisolated struct ChartProgressCounts: Equatable {
    var tap = 0
    var hold = 0
    var slide = 0
    var touch = 0
    var breaks = 0
    var all: Int { tap + hold + slide + touch + breaks }
    private var points: Int { (tap + touch + 2 * hold + 3 * slide + 5 * breaks) * 500 }

    // Truncate once, after adding the critical BREAK bonus.
    func finale(_ total: Self) -> String {
        Self.rate((points + 100 * breaks) * 10_000 / max(total.points, 1), precision: 2)
    }

    func deluxe(_ total: Self) -> String {
        let base = max(total.points, 1)
        let count = max(total.breaks, 1)
        let scaled = (points * 1_000_000 * count + breaks * 10_000 * base) / (base * count)
        return Self.rate(scaled, precision: 4)
    }

    private static func rate(_ value: Int, precision: Int) -> String {
        guard value > 0 else { return "0%" }
        let digits = String(value)
        let padded = String(repeating: "0", count: max(0, precision + 1 - digits.count)) + digits
        return "\(padded.dropLast(precision)).\(padded.suffix(precision))%"
    }
}
