package org.rhythmeta.maimaid.ui.best

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rhythmeta.maimaid.core.data.RatingUtils

class Best50ExportDistributionTest {
    @Test
    fun `empty selection has no distribution segments`() {
        val result = Best50ExportDistributionCalculator.calculate(emptyList())

        for (distribution in listOf(result.ranks, result.dxStars)) {
            assertEquals(0, distribution.total)
            assertTrue(distribution.buckets.isEmpty())
        }
    }

    @Test
    fun `rank segments follow all fourteen canonical thresholds in descending order`() {
        val entries = RatingUtils.rankThresholds.map { threshold -> entry(achievement = threshold.threshold) }

        val result = Best50ExportDistributionCalculator.calculate(entries).ranks

        assertEquals(14, result.total)
        assertEquals(
            listOf("SSS+", "SSS", "SS+", "SS", "S+", "S", "AAA", "AA", "A", "BBB", "BB", "B", "C", "D"),
            result.buckets.map(Best50ExportBucket::key),
        )
        result.buckets.forEach { bucket ->
            assertEquals(1, bucket.count)
            assertEquals(1f / 14, bucket.proportion, 0.000001f)
        }
    }

    @Test
    fun `achievement just below a threshold belongs to the preceding rank`() {
        RatingUtils.rankThresholds.zipWithNext().forEach { (lower, upper) ->
            val result = Best50ExportDistributionCalculator.calculate(
                listOf(entry(achievement = upper.threshold - 0.0001)),
            ).ranks

            assertEquals(lower.rank, result.buckets.single().key)
        }
    }

    @Test
    fun `DX star segments use exact score thresholds rather than rounded percentages`() {
        val scores = listOf(1, 8_499, 8_500, 8_999, 9_000, 9_299, 9_300, 9_499, 9_500, 9_699, 9_700, 10_000)

        val result = Best50ExportDistributionCalculator.calculate(
            scores.map { score -> entry(dxScore = score, maxDxScore = 10_000) },
        ).dxStars

        assertEquals((0..6).map(Int::toString), result.buckets.map(Best50ExportBucket::key))
        assertEquals(listOf(2, 2, 2, 2, 2, 1, 1), result.buckets.map(Best50ExportBucket::count))
        assertEquals(12, result.total)
    }

    @Test
    fun `missing and invalid DX data are excluded while recorded zero stars remain`() {
        val entries = listOf(
            entry(dxScore = 0),
            entry(dxScore = -1),
            entry(dxScore = 1, maxDxScore = 0),
            entry(dxScore = 1, maxDxScore = -1),
            entry(dxScore = 1_001, maxDxScore = 1_000),
            entry(dxScore = 1),
        )

        val result = Best50ExportDistributionCalculator.calculate(entries).dxStars

        assertEquals(listOf("0"), result.buckets.map(Best50ExportBucket::key))
        assertEquals(listOf(1), result.buckets.map(Best50ExportBucket::count))
        assertEquals(1, result.total)
        assertEquals(1f, result.buckets.single().proportion, 0f)
    }

    @Test
    fun `selection with no recorded DX scores has an empty star distribution`() {
        val entries = List(3) { entry(dxScore = 0) }

        val result = Best50ExportDistributionCalculator.calculate(entries)

        assertEquals(3, result.ranks.total)
        assertEquals(3, result.ranks.buckets.single().count)
        assertEquals(0, result.dxStars.total)
        assertTrue(result.dxStars.buckets.isEmpty())
    }

    @Test
    fun `ranks include all selected entries while DX star denominator includes recorded scores only`() {
        val newEntries = List(15) { entry(achievement = 100.5, dxScore = 970, isNew = true) }
        val oldEntries = List(35) { index ->
            entry(achievement = 99.0, dxScore = if (index < 10) 900 else 0, isNew = false)
        }

        val result = Best50ExportDistributionCalculator.calculate(newEntries + oldEntries)

        assertEquals(listOf("SSS+", "SS"), result.ranks.buckets.map(Best50ExportBucket::key))
        assertEquals(listOf(15, 35), result.ranks.buckets.map(Best50ExportBucket::count))
        assertEquals(50, result.ranks.total)
        assertEquals(0.3f, result.ranks.buckets.first().proportion, 0.000001f)
        assertEquals(listOf("2", "5"), result.dxStars.buckets.map(Best50ExportBucket::key))
        assertEquals(listOf(10, 15), result.dxStars.buckets.map(Best50ExportBucket::count))
        assertEquals(25, result.dxStars.total)
        assertEquals(0.4f, result.dxStars.buckets.first().proportion, 0.000001f)
        assertEquals(0.6f, result.dxStars.buckets.last().proportion, 0.000001f)
        for (distribution in listOf(result.ranks, result.dxStars)) {
            assertEquals(distribution.total, distribution.buckets.sumOf(Best50ExportBucket::count))
            assertEquals(1f, distribution.buckets.sumOf { it.proportion.toDouble() }.toFloat(), 0.000001f)
        }
    }

    @Test
    fun `single entry fills the bar and absent categories are omitted`() {
        val result = Best50ExportDistributionCalculator.calculate(listOf(entry()))

        for (distribution in listOf(result.ranks, result.dxStars)) {
            val bucket = distribution.buckets.single()
            assertEquals(1, distribution.total)
            assertEquals(1, bucket.count)
            assertEquals(1f, bucket.proportion, 0f)
        }
    }

    private fun entry(
        achievement: Double = 100.0,
        dxScore: Int = 950,
        maxDxScore: Int = 1_000,
        isNew: Boolean = true,
    ) = RatingUtils.Entry(
        sheetKey = "sheet-$achievement-$dxScore-$maxDxScore-$isNew",
        songIdentifier = "song",
        songId = 1,
        title = "Song",
        imageName = "",
        achievement = achievement,
        rating = 300,
        level = 14.0,
        difficulty = "master",
        type = "dx",
        dxScore = dxScore,
        maxDxScore = maxDxScore,
        fc = null,
        fs = null,
        isNew = isNew,
    )
}
