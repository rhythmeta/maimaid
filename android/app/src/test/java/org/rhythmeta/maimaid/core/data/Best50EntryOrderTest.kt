package org.rhythmeta.maimaid.core.data

import org.junit.Assert.assertEquals
import org.junit.Test

class Best50EntryOrderTest {
    @Test
    fun `rating takes precedence over achievement and dx percentage`() {
        val lowerRating = entry("lower", rating = 299, achievement = 101.0)
        val higherRating = entry("higher", rating = 300, achievement = 97.0, dxScore = 0)

        assertEquals(listOf(higherRating, lowerRating), listOf(lowerRating, higherRating).sortedWith(Best50EntryOrder))
    }

    @Test
    fun `achievement takes precedence over dx percentage when ratings tie`() {
        val lowerAchievement = entry("lower", achievement = 100.0)
        val higherAchievement = entry("higher", achievement = 100.0001, dxScore = 0)

        assertEquals(
            listOf(higherAchievement, lowerAchievement),
            listOf(lowerAchievement, higherAchievement).sortedWith(Best50EntryOrder),
        )
    }

    @Test
    fun `equal rating and achievement compare dx percentages rather than raw scores`() {
        val higherRawScore = entry("higher-raw", dxScore = 3_000, maxDxScore = 6_000)
        val higherPercentage = entry("higher-percentage", dxScore = 900, maxDxScore = 1_000)

        assertEquals(
            listOf(higherPercentage, higherRawScore),
            listOf(higherRawScore, higherPercentage).sortedWith(Best50EntryOrder),
        )
    }

    @Test
    fun `unrecorded and invalid dx data have zero effective percentage`() {
        val missing = listOf(
            entry("zero-score", dxScore = 0),
            entry("negative-score", dxScore = -1),
            entry("zero-maximum", maxDxScore = 0),
            entry("negative-maximum", maxDxScore = -1),
            entry("both-negative", dxScore = -1, maxDxScore = -1),
        )
        val recorded = entry("recorded", dxScore = 1, maxDxScore = Int.MAX_VALUE)

        assertEquals(listOf(recorded) + missing, (missing + recorded).sortedWith(Best50EntryOrder))
    }

    @Test
    fun `equal percentages with different maximums preserve input order`() {
        val first = entry("z-first", dxScore = 2_700, maxDxScore = 3_000)
        val second = entry("a-second", dxScore = 900, maxDxScore = 1_000)

        assertEquals(0, Best50EntryOrder.compare(first, second))
        assertEquals(listOf(first, second), listOf(first, second).sortedWith(Best50EntryOrder))
        assertEquals(listOf(second, first), listOf(second, first).sortedWith(Best50EntryOrder))
    }

    @Test
    fun `large dx scores do not overflow when calculating percentages`() {
        val lowerPercentage = entry("lower", dxScore = 2_000_000_000, maxDxScore = Int.MAX_VALUE)
        val higherPercentage = entry("higher", dxScore = Int.MAX_VALUE, maxDxScore = Int.MAX_VALUE)

        assertEquals(
            listOf(higherPercentage, lowerPercentage),
            listOf(lowerPercentage, higherPercentage).sortedWith(Best50EntryOrder),
        )
    }

    private fun entry(
        key: String,
        rating: Int = 300,
        achievement: Double = 100.0,
        dxScore: Int = 3_000,
        maxDxScore: Int = 3_000,
    ) = RatingUtils.Entry(
        sheetKey = key,
        songIdentifier = key,
        songId = 1,
        title = key,
        imageName = "",
        achievement = achievement,
        rating = rating,
        level = 13.9,
        difficulty = "master",
        type = "dx",
        dxScore = dxScore,
        maxDxScore = maxDxScore,
        fc = null,
        fs = null,
        isNew = false,
    )
}
