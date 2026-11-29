package org.rhythmeta.maimaid.core.data

import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConstantTableRangeTest {
    @Test
    fun `default selection keeps exactly eleven inclusive groups`() {
        val range = ConstantTableRange.adjust(14.0..15.0, 14.0, 15.0)

        assertEquals(14.0..15.0, range)
        assertEquals(11, groupCount(range))
    }

    @Test
    fun `moving lower endpoint too far makes upper endpoint follow`() {
        assertEquals(12.8..13.8, ConstantTableRange.adjust(14.0..15.0, 12.8, 15.0))
    }

    @Test
    fun `moving upper endpoint too far makes lower endpoint follow`() {
        assertEquals(13.6..14.6, ConstantTableRange.adjust(12.0..13.0, 12.0, 14.6))
    }

    @Test
    fun `range clamps at the lowest and highest constants`() {
        assertEquals(1.0..2.0, ConstantTableRange.adjust(2.0..3.0, -1.0, 3.0))
        assertEquals(14.0..15.0, ConstantTableRange.adjust(12.0..13.0, 12.0, 18.0))
    }

    @Test
    fun `equal endpoints remain a single constant and round to tenths`() {
        val range = ConstantTableRange.adjust(14.0..15.0, 13.4000001, 13.4000001)

        assertEquals(13.4..13.4, range)
        assertEquals(1, groupCount(range))
    }

    @Test
    fun `continuous raw slider changes retain the moving endpoint after a follow adjustment`() {
        val lowerMoved = ConstantTableRange.adjust(14.0..15.0, 13.0, 15.0)
        assertEquals(13.0..14.0, lowerMoved)
        assertEquals(
            12.9..13.9,
            ConstantTableRange.adjust(lowerMoved, 12.9, 15.0, previousRequestedRange = 13.0..15.0),
        )
        assertEquals(
            lowerMoved,
            ConstantTableRange.adjust(lowerMoved, 13.0, 15.0, previousRequestedRange = 13.0..15.0),
        )

        val upperMoved = ConstantTableRange.adjust(12.0..13.0, 12.0, 14.0)
        assertEquals(
            13.1..14.1,
            ConstantTableRange.adjust(upperMoved, 12.0, 14.1, previousRequestedRange = 12.0..14.0),
        )
    }

    @Test
    fun `all endpoint combinations stay within eleven inclusive groups`() {
        for (lower in 10..150) {
            for (upper in lower..150) {
                val range = ConstantTableRange.adjust(14.0..15.0, lower / 10.0, upper / 10.0)
                assertTrue(range.start >= 1.0 && range.endInclusive <= 15.0)
                assertTrue(groupCount(range) in 1..ConstantTableRange.MaximumGroupCount)
            }
        }
    }

    @Test
    fun `non finite requests preserve the current selection`() {
        assertEquals(14.0..15.0, ConstantTableRange.adjust(14.0..15.0, Double.NaN, 15.0))
        assertEquals(14.0..15.0, ConstantTableRange.adjust(14.0..15.0, 14.0, Double.POSITIVE_INFINITY))
    }

    private fun groupCount(range: ClosedFloatingPointRange<Double>): Int =
        (range.endInclusive * 10).roundToInt() - (range.start * 10).roundToInt() + 1
}
