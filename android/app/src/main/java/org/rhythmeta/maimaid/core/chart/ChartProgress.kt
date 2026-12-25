package org.rhythmeta.maimaid.core.chart

/** Auto-play credits holds at release and each slide path at its own end. */
internal class ChartProgress(notes: List<ChartNote>) {
    data class Counts(
        val tap: Int = 0,
        val hold: Int = 0,
        val slide: Int = 0,
        val touch: Int = 0,
        val breaks: Int = 0,
    ) {
        val all get() = tap + hold + slide + touch + breaks
        private val points get() = (tap + touch + 2 * hold + 3 * slide + 5 * breaks) * 500L

        // Integer percentages in hundredths (FiNALE) and ten-thousandths (DX).
        fun finale(total: Counts): Long =
            (points + 100L * breaks) * 10_000 / total.points.coerceAtLeast(1)

        fun deluxe(total: Counts): Long {
            val base = total.points.coerceAtLeast(1)
            val count = total.breaks.coerceAtLeast(1)
            return (points * 1_000_000 * count + breaks * 10_000L * base) / (base * count)
        }
    }

    private enum class Kind { TAP, HOLD, SLIDE, TOUCH, BREAK }

    private val times: DoubleArray
    private val snapshots: List<Counts>
    val total get() = snapshots.last()

    init {
        val events = mutableListOf<Pair<Double, Kind>>()
        for (note in notes) {
            val time = note.timingMs
            when (note) {
                is TapNote -> events.add(time to if (note.isBreak) Kind.BREAK else Kind.TAP)
                is HoldEndNote -> events.add(time to if (note.isBreakHold) Kind.BREAK else Kind.HOLD)
                is TouchNote -> events.add(time to Kind.TOUCH)
                is TouchHoldEndNote -> events.add(time to Kind.HOLD)
                is HoldStartNote, is TouchHoldStartNote -> Unit
                is SlideNote -> {
                    if (!note.isHeadless) events.add(time to if (note.isStartBreak) Kind.BREAK else Kind.TAP)
                    repeat(note.allSlideSegments.size.coerceAtLeast(1)) { i ->
                        val end = time + note.allDelayMs.getOrElse(i) { note.delayMs } +
                            note.allDurationMs.getOrElse(i) { note.durationMs }
                        events.add(end to if (note.allSlideBreaks.getOrNull(i) == true) Kind.BREAK else Kind.SLIDE)
                    }
                }
            }
        }
        events.sortBy { it.first }
        times = DoubleArray(events.size) { events[it].first }
        snapshots = events.runningFold(Counts()) { counts, (_, kind) ->
            with(counts) {
                when (kind) {
                    Kind.TAP -> copy(tap = tap + 1)
                    Kind.HOLD -> copy(hold = hold + 1)
                    Kind.SLIDE -> copy(slide = slide + 1)
                    Kind.TOUCH -> copy(touch = touch + 1)
                    Kind.BREAK -> copy(breaks = breaks + 1)
                }
            }
        }
    }

    /** Upper bound includes every simultaneous hit, even after a backwards seek. */
    fun at(positionMs: Double): Counts {
        var low = 0
        var high = times.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (times[mid] <= positionMs) low = mid + 1 else high = mid
        }
        return snapshots[low]
    }
}
