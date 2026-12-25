package org.rhythmeta.maimaid.core.chart

import org.junit.Assert.assertEquals
import org.junit.Test

class ChartProgressTest {
    private fun notes(body: String) = SimaiParser.parse("&title=test\n&inote_5=(120){4}$body\n", 5).notes

    @Test
    fun seekingAcrossSimultaneousReleasesIsReversible() {
        val notes = notes("1h[4:1],2/3b,A1,A2h[4:1],,")
        val progress = ChartProgress(notes)
        val release = notes.filterIsInstance<HoldEndNote>().single().timingMs
        assertEquals(ChartProgress.Counts(tap = 1, hold = 2, touch = 1, breaks = 1), progress.total)
        assertEquals(ChartProgress.Counts(tap = 1, hold = 1, breaks = 1), progress.at(release))
        assertEquals(0, progress.at(release - 1).all)
    }

    @Test
    fun slideHeadAndPathsFinishSeparately() {
        val notes = notes("1-3[4:1]*-5[4:2],,,,")
        val progress = ChartProgress(notes)
        val head = notes.filterIsInstance<SlideNote>().first().timingMs
        assertEquals(ChartProgress.Counts(tap = 1), progress.at(head))
        assertEquals(ChartProgress.Counts(tap = 1, slide = 2), progress.total)
        assertEquals(progress.total, progress.at(Double.MAX_VALUE))
    }

    @Test
    fun ratesIncludeBreakBonusesAndTruncateAtDisplayPrecision() {
        val total = ChartProgress.Counts(tap = 1, breaks = 1)
        assertEquals(10_333L, total.finale(total))
        assertEquals(1_010_000L, total.deluxe(total))
        assertEquals(166_666L, ChartProgress.Counts(tap = 1).deluxe(total))
        val empty = ChartProgress.Counts()
        assertEquals(0L, empty.finale(empty))
        assertEquals(0L, empty.deluxe(empty))
    }
}
