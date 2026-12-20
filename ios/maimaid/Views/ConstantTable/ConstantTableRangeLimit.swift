/// Counts charts at the slider's inclusive boundaries, including non-tenth constants.
struct ConstantTableRangeLimit {
    private let below: [Int]
    private let through: [Int]
    let maximumCharts: Int

    init(levels: [Double], maximumCharts: Int? = nil) {
        let sorted = levels.filter(\.isFinite).sorted()
        var below = [Int](repeating: 0, count: 151)
        var through = below
        let tolerance = ConstantTableCalculator.precisionTolerance
        for tick in 10...150 {
            let level = Double(tick) / 10
            var first = below[tick - 1]
            while first < sorted.count && sorted[first] < level - tolerance { first += 1 }
            var end = first
            while end < sorted.count && sorted[end] <= level + tolerance { end += 1 }
            below[tick] = first
            through[tick] = end
        }
        self.below = below
        self.through = through
        // Eleven consecutive tenths include both endpoints, e.g. 14.0 through 15.0.
        self.maximumCharts = maximumCharts ?? (10...140).map { through[$0 + 10] - below[$0] }.max() ?? 0
    }

    func exceedsLimit(lower: Int, upper: Int) -> Bool {
        through[upper] - below[lower] > maximumCharts
    }
}
