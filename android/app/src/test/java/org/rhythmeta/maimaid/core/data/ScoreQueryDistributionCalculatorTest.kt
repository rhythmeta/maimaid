package org.rhythmeta.maimaid.core.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ScoreQueryDistributionCalculatorTest {
    @Test
    fun `rank buckets keep the five rank tiers`() {
        val entries = listOf(
            entry(rank = "SSS+"),
            entry(rank = "SSS"),
            entry(rank = "SS+"),
            entry(rank = "SS"),
            entry(rank = "S+"),
            entry(rank = "AAA"),
        )

        val distribution = ScoreQueryDistributionCalculator.build(entries)

        assertEquals(6, distribution.total)
        assertEquals(listOf(1, 1, 1, 1, 2), distribution.counts(ScoreQueryDistributionDimension.Rank))
    }

    @Test
    fun `star buckets run from six stars down to zero`() {
        // 97 / 95 / 93 / 90 / 85 / 10 percent of the max DX score → 5 / 4 / 3 / 2 / 1 / 0 stars.
        val entries = listOf(97, 95, 93, 90, 85, 10).map { dxScore ->
            entry(dxScore = dxScore, maxDxScore = 100)
        }

        val distribution = ScoreQueryDistributionCalculator.build(entries)

        assertEquals(
            listOf(0, 1, 1, 1, 1, 1, 1),
            distribution.counts(ScoreQueryDistributionDimension.DxStar),
        )
    }

    @Test
    fun `combo buckets split ap and fc tiers`() {
        val entries = listOf(
            entry(fc = "app"),
            entry(fc = "ap"),
            entry(fc = "fcp"),
            entry(fc = "fc"),
            entry(fc = null),
            entry(fc = "unknown"),
        )

        val distribution = ScoreQueryDistributionCalculator.build(entries)

        assertEquals(
            listOf(1, 1, 1, 1, 2),
            distribution.counts(ScoreQueryDistributionDimension.Combo),
        )
    }

    @Test
    fun `sync buckets split dx fs and plain sync`() {
        val entries = listOf(
            entry(fs = "fsdp"),
            entry(fs = "fsd"),
            entry(fs = "fsp"),
            entry(fs = "fs"),
            entry(fs = "s"),
            entry(fs = "unknown"),
        )

        val distribution = ScoreQueryDistributionCalculator.build(entries)

        assertEquals(
            listOf(1, 1, 1, 1, 1, 1),
            distribution.counts(ScoreQueryDistributionDimension.Sync),
        )
    }

    @Test
    fun `empty entries yield zeroed buckets`() {
        val distribution = ScoreQueryDistributionCalculator.build(emptyList())

        assertEquals(0, distribution.total)
        ScoreQueryDistributionDimension.entries.forEach { dimension ->
            assertEquals(List(dimension.bucketCount) { 0 }, distribution.counts(dimension))
        }
    }

    private fun entry(
        rank: String = "AAA",
        dxScore: Int = 0,
        maxDxScore: Int = 100,
        fc: String? = null,
        fs: String? = null,
    ) = ScoreQueryEntry(
        sheetKey = "sheet",
        songIdentifier = "song",
        songTitle = "Song",
        artist = "",
        aliases = emptyList(),
        imageName = "",
        difficulty = "master",
        type = "dx",
        level = 13.0,
        achievement = 100.0,
        rank = rank,
        rating = 300,
        fc = fc,
        fs = fs,
        dxScore = dxScore,
        maxDxScore = maxDxScore,
    )
}
