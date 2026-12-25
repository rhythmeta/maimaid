import Foundation

/// Prefix counts at judgment times. Seeking backwards costs the same as seeking forwards.
nonisolated struct ChartProgress {
    private let times: [Double]
    private let snapshots: [ChartProgressCounts]
    let total: ChartProgressCounts

    init(notes: [ChartNote]) {
        typealias Counter = WritableKeyPath<ChartProgressCounts, Int>
        var events: [(time: Double, counter: Counter)] = []
        for note in notes {
            let time = note.timingMs
            switch note.kind {
            case .tap:
                events.append((time, note.isBreak ? \.breaks : \.tap))
            case .holdEnd:
                events.append((time, note.isBreakHold ? \.breaks : \.hold))
            case .touchHoldEnd:
                events.append((time, \.hold))
            case .touch:
                events.append((time, \.touch))
            case .holdStart, .touchHoldStart:
                break
            case .slide:
                if !note.isHeadless {
                    events.append((time, note.isStartBreak ? \.breaks : \.tap))
                }
                for index in 0..<max(1, note.allSlideSegments.count) {
                    let delay = note.allDelayMs.indices.contains(index) ? note.allDelayMs[index] : note.delayMs
                    let duration = note.allDurationMs.indices.contains(index)
                        ? note.allDurationMs[index] : note.durationMs
                    let isBreak = note.allSlideBreaks.indices.contains(index) && note.allSlideBreaks[index]
                    events.append((time + delay + duration, isBreak ? \.breaks : \.slide))
                }
            }
        }
        events.sort { $0.time < $1.time }
        times = events.map(\.time)
        var counts = ChartProgressCounts()
        var values = [counts]
        for event in events {
            counts[keyPath: event.counter] += 1
            values.append(counts)
        }
        snapshots = values
        total = counts
    }

    func at(_ position: Double) -> ChartProgressCounts {
        snapshots[PreparedChart.completedCount(times, position)]
    }
}
