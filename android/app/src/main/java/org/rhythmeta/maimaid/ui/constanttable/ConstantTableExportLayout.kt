package org.rhythmeta.maimaid.ui.constanttable

internal object ConstantTableExportLayout {
    const val WIDTH = 1460
    const val COLUMNS = 12
    const val COLUMN_STRIDE = 104.5f
    const val JACKET_SIZE = 94f

    data class Frame(val x: Float, val y: Float, val width: Float, val height: Float) {
        val bottom get() = y + height
    }

    fun rowHeight(includeScores: Boolean) = if (includeScores) 165f else 129f

    // Keep groups in reading order and reserve the entire row for multi-row groups.
    fun sectionFrames(counts: List<Int>, includeScores: Boolean): List<Frame> {
        val availableWidth = WIDTH - 2 * 44
        var x = 0f
        var y = 0f
        var bottom = 0f
        return counts.map { count ->
            val columnsUsed = count.coerceIn(1, COLUMNS)
            val width = 128f + JACKET_SIZE + (columnsUsed - 1) * COLUMN_STRIDE
            if (x + width > availableWidth) {
                x = 0f
                y = bottom
            }
            val rows = (count.coerceAtLeast(1) + COLUMNS - 1) / COLUMNS
            val frame = Frame(x, y, width, rows * rowHeight(includeScores) + 28f)
            x += width + 32f
            bottom = frame.bottom
            frame
        }
    }
}
