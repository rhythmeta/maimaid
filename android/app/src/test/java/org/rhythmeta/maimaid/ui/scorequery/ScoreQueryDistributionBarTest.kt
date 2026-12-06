package org.rhythmeta.maimaid.ui.scorequery

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class ScoreQueryDistributionBarTest {
    private val epsilon = 0.01f

    @Test
    fun `narrow buckets keep the minimum width and the rest share the remainder`() {
        val widths = distributeSegmentWidths(listOf(500, 3, 0), 100.dp, 8.dp)

        assertEquals(92f, widths[0].value, epsilon)
        assertEquals(8f, widths[1].value, epsilon)
        assertEquals(0f, widths[2].value, epsilon)
    }

    @Test
    fun `wide enough buckets stay proportional`() {
        val widths = distributeSegmentWidths(listOf(30, 70), 100.dp, 8.dp)

        assertEquals(30f, widths[0].value, epsilon)
        assertEquals(70f, widths[1].value, epsilon)
    }

    @Test
    fun `single visible bucket fills the bar`() {
        val widths = distributeSegmentWidths(listOf(0, 12, 0), 100.dp, 8.dp)

        assertEquals(100f, widths[1].value, epsilon)
    }

    @Test
    fun `a too narrow bar degrades the minimum instead of overflowing`() {
        val widths = distributeSegmentWidths(listOf(1, 1, 1), 12.dp, 8.dp)

        assertEquals(4f, widths[0].value, epsilon)
        assertEquals(4f, widths[1].value, epsilon)
        assertEquals(4f, widths[2].value, epsilon)
        assertEquals(12f, widths.sumOf { it.value.toDouble() }.toFloat(), epsilon)
    }

    @Test
    fun `empty counts produce no segments`() {
        val widths = distributeSegmentWidths(listOf(0, 0), 100.dp, 8.dp)

        assertEquals(listOf(0f, 0f), widths.map(Dp::value))
    }
}
