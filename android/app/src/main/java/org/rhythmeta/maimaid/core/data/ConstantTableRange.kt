package org.rhythmeta.maimaid.core.data

import kotlin.math.abs
import kotlin.math.roundToInt

object ConstantTableRange {
    const val MaximumGroupCount = 11
    private const val MaximumSpanTenths = MaximumGroupCount - 1

    /** Keeps the dragged endpoint and moves the other endpoint when the selection grows too wide. */
    fun adjust(
        currentRange: ClosedFloatingPointRange<Double>,
        minLevel: Double,
        maxLevel: Double,
        previousRequestedRange: ClosedFloatingPointRange<Double> = currentRange,
    ): ClosedFloatingPointRange<Double> {
        if (!minLevel.isFinite() || !maxLevel.isFinite()) return currentRange
        val first = minLevel.toTenths()
        val second = maxLevel.toTenths()
        var lower = minOf(first, second)
        var upper = maxOf(first, second)
        if (upper - lower > MaximumSpanTenths) {
            val lowerChange = lower - previousRequestedRange.start.toTenths()
            val upperChange = upper - previousRequestedRange.endInclusive.toTenths()
            // Some sliders repeat the same raw callback while retaining their own drag state.
            if (lowerChange == 0 && upperChange == 0) return currentRange
            if (abs(lowerChange) >= abs(upperChange)) {
                upper = lower + MaximumSpanTenths
            } else {
                lower = upper - MaximumSpanTenths
            }
        }
        return lower / 10.0..upper / 10.0
    }

    private fun Double.toTenths(): Int = (coerceIn(1.0, 15.0) * 10.0).roundToInt()
}
