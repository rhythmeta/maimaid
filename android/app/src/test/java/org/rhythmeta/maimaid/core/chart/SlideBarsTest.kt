package org.rhythmeta.maimaid.core.chart

import org.junit.Assert.assertEquals
import org.junit.Test

class SlideBarsTest {
    @Test
    fun slideTemplatesPreserveReferenceCoordinates() {
        assertEquals(SlideGeometry.stepMap.keys, SlideBars.shapes.keys)
        // Fingerprint all 1,200 original arrows in shape-name and drawing order.
        var fingerprint = 0L
        for ((shape, arrows) in SlideBars.shapes.toSortedMap()) {
            assertEquals(shape, SlideGeometry.stepMap.getValue(shape).last(), arrows.size)
            for (arrow in arrows) {
                for (value in listOf(arrow.x, arrow.y, arrow.r)) {
                    fingerprint = fingerprint * 31 + value.toBits()
                }
            }
        }
        assertEquals(0x809e32c5357e7cdbuL.toLong(), fingerprint)
    }
}
