package org.rhythmeta.maimaid.ui.song

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rhythmeta.maimaid.core.chart.ChartAudioState

class ChartPreviewPlaybackTest {
    @Test
    fun rhythmLaneUsesTheSpaceAboveTheArcWithoutCrossingIt() {
        val width = fullscreenRhythmWidth(900f, 400f, 400f, 54f)
        assertTrue(width > 250f)
        assertEquals(204f * 204f, (450f - width) * (450f - width) + 146f * 146f, 0.02f)
        assertEquals(246f, fullscreenRhythmWidth(900f, 400f, 400f, 210f), 0.01f)
        assertEquals(450f, fullscreenRhythmWidth(900f, 800f, 540f, 54f), 0.01f)
    }

    @Test
    fun fullscreenRatesStartAtZeroAndDoNotPadTheIntegerPart() {
        assertEquals("0%", rate(0, 2))
        assertEquals("0%", rate(0, 4))
        assertEquals("0.01%", rate(1, 2))
        assertEquals("0.0001%", rate(1, 4))
        assertEquals("7.50%", rate(750, 2))
        assertEquals("101.0000%", rate(1_010_000, 4))
    }

    @Test
    fun horizontalDragUsesRelativeDistanceAndClampsToChartBounds() {
        assertEquals(750.0, stageSeekPosition(500.0, 50f, 200, 1000.0), 0.001)
        assertEquals(250.0, stageSeekPosition(500.0, -50f, 200, 1000.0), 0.001)
        assertEquals(0.0, stageSeekPosition(100.0, -80f, 200, 1000.0), 0.001)
        assertEquals(1000.0, stageSeekPosition(900.0, 80f, 200, 1000.0), 0.001)
    }

    @Test
    fun chartWaitsForTheTrackWhileItDownloadsOrPrepares() {
        assertTrue(previewAudioPending(hasAudio = true, ChartAudioState.Idle))
        assertTrue(previewAudioPending(hasAudio = true, ChartAudioState.Preparing))
    }

    @Test
    fun preparedTrackReleasesTheChart() {
        assertFalse(previewAudioPending(hasAudio = true, ChartAudioState.Ready(120_000)))
    }

    @Test
    fun failedTrackFallsBackToSilentPlaybackInsteadOfWaitingForever() {
        assertFalse(previewAudioPending(hasAudio = true, ChartAudioState.Failed("HTTP 404")))
    }

    @Test
    fun sheetWithoutTrackStartsImmediately() {
        assertFalse(previewAudioPending(hasAudio = false, ChartAudioState.Idle))
        // A stale state from the previously selected sheet must not block a track-less chart.
        assertFalse(previewAudioPending(hasAudio = false, ChartAudioState.Preparing))
        assertFalse(previewAudioPending(hasAudio = false, ChartAudioState.Ready(1)))
    }
}
