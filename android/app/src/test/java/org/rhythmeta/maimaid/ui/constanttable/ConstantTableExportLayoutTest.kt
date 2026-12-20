package org.rhythmeta.maimaid.ui.constanttable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConstantTableExportLayoutTest {
    @Test
    fun packsWholeGroupsWithoutOverlappingDenseRows() {
        for (scores in listOf(false, true)) {
            val frames = ConstantTableExportLayout.sectionFrames(listOf(1, 2, 13, 12, 1), scores)
            val height = if (scores) 193f else 157f
            assertEquals(listOf(0f, 254f, 0f, 0f, 0f), frames.map { it.x })
            assertEquals(0f, frames[1].y)
            assertEquals(height, frames[2].y)
            assertEquals(height + (if (scores) 358f else 286f), frames[3].y)
            assertEquals(frames[3].bottom, frames[4].y)
            assertTrue(frames.all { it.x + it.width <= 1372f })
        }
    }

    @Test
    fun packs91ChartsIn44GroupsInto14Rows() {
        val counts = listOf(
            1, 1, 1, 2, 2, 1, 3, 2, 2, 2, 1, 1, 3, 3, 2, 1, 1, 2, 2, 1, 1, 1,
            2, 2, 3, 1, 1, 1, 1, 3, 2, 5, 2, 1, 2, 1, 4, 1, 4, 2, 8, 6, 1, 2,
        )
        val frames = ConstantTableExportLayout.sectionFrames(counts, false)
        assertEquals(44, frames.size)
        assertEquals(14 * 157f, frames.last().bottom)
    }
}
