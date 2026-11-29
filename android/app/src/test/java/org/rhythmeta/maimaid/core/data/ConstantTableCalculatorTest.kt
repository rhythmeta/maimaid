package org.rhythmeta.maimaid.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.rhythmeta.maimaid.core.database.ScoreEntity
import org.rhythmeta.maimaid.core.database.SheetEntity
import org.rhythmeta.maimaid.core.database.SongEntity

class ConstantTableCalculatorTest {
    @Test
    fun `build excludes utage and prefers internal level`() {
        val normal = song("normal", "Song")
        val utage = song("utage", "宴", "宴会場")
        val normalSheet = sheet("normal", 13.0, 13.4)
        val utageSheet = sheet("utage", 14.0, 14.9, type = "utage")
        val result = ConstantTableCalculator.build(
            songs = listOf(normal, utage),
            sheets = listOf(normalSheet, utageSheet),
            scores = listOf(score(normalSheet)),
        )

        assertEquals(1, result.entries.size)
        assertEquals(13.4, result.entries.single().level, 0.0)
        assertEquals("SSS+", result.entries.single().rank)
        assertEquals(100.5, result.entries.single().achievement ?: 0.0, 0.0)
    }

    @Test
    fun `cn build uses cn constant and excludes charts unavailable in cn`() {
        val cnSong = song("cn", "CN Song")
        val jpOnlySong = song("jp", "JP Song")
        val cnSheet = sheet("cn", 13.0, 13.9).copy(
            cnLevelValue = 13.8,
            regionCn = true,
        )
        val jpOnlySheet = sheet("jp", 13.0, 13.9).copy(regionCn = false)

        val result = ConstantTableCalculator.build(
            songs = listOf(cnSong, jpOnlySong),
            sheets = listOf(cnSheet, jpOnlySheet),
            scores = emptyList(),
            server = "cn",
        )

        assertEquals(listOf("cn"), result.entries.map(ConstantTableEntry::songIdentifier))
        assertEquals(13.8, result.entries.single().level, 0.0)
    }

    @Test
    fun `range includes both decimal endpoints and groups constants descending`() {
        val entries = listOf(
            entry("a", "A", 15.0),
            entry("b", "B", 14.9),
            entry("d", "D", 14.0),
            entry("c", "C", 13.9),
        )

        assertEquals(
            listOf("15.0", "14.9", "14.0"),
            ConstantTableResponse(entries).sections(14.0, 15.0).map { it.levelLabel },
        )
    }

    @Test
    fun `single decimal constant excludes adjacent constants`() {
        val entries = listOf(
            entry("a", "A", 14.4),
            entry("b", "B", 14.5),
            entry("c", "C", 14.6),
        )

        assertEquals(
            listOf("b"),
            ConstantTableCalculator.sections(entries, 14.5, 14.5).single().entries.map { it.id },
        )
        assertEquals(emptyList<ConstantTableSection>(), ConstantTableCalculator.sections(entries, 13.0, 13.9))
    }

    @Test
    fun `decimal range handles floating point endpoint representation`() {
        val entries = listOf(
            entry("a", "A", 14.3 - 0.0000000001),
            entry("b", "B", 14.4 + 0.0000000001),
            entry("c", "C", 14.5),
        )

        val sections = ConstantTableCalculator.sections(entries, 14.3, 14.4)
        assertEquals(listOf("14.4", "14.3"), sections.map { it.levelLabel })
        assertEquals(listOf("b", "a"), sections.flatMap { it.entries }.map { it.id })
    }

    @Test
    fun `entries sort by title then higher difficulty`() {
        val entries = listOf(
            entry("b", "Same", 14.5, "master"),
            entry("a", "Same", 14.5, "remaster"),
            entry("c", "Alpha", 14.5, "expert"),
        )

        assertEquals(listOf("c", "a", "b"), ConstantTableCalculator.sections(entries, 14.0, 14.9).single().entries.map { it.id })
        assertNull(ConstantTableCalculator.build(emptyList(), emptyList(), emptyList()).userName)
    }

    @Test
    fun `scores sort by achievement with unplayed last and stable title difficulty ties`() {
        val entries = listOf(
            entry("unplayed", "AAA", 14.5),
            entry("zero", "Zero", 14.5).copy(achievement = 0.0),
            entry("high", "Zeta", 14.5).copy(achievement = 100.5),
            entry("tie-master", "Same", 14.5, "master").copy(achievement = 100.0),
            entry("tie-remaster", "Same", 14.5, "remaster").copy(achievement = 100.0),
            entry("tie-title", "Alpha", 14.5).copy(achievement = 100.0),
        )

        val scoreSections = ConstantTableCalculator.sections(entries, 14.5, 14.5, includeScores = true)
        assertEquals(
            listOf("high", "tie-title", "tie-remaster", "tie-master", "zero", "unplayed"),
            scoreSections.single().entries.map { it.id },
        )
        assertEquals(
            listOf("unplayed", "tie-title", "tie-remaster", "tie-master", "zero", "high"),
            ConstantTableCalculator.sections(entries, 14.5, 14.5).single().entries.map { it.id },
        )
    }

    private fun song(id: String, title: String, category: String = "maimai") = SongEntity(
        songIdentifier = id,
        category = category,
        title = title,
        artist = "",
        imageName = "$id.png",
        version = null,
        releaseDate = null,
        sortOrder = 0,
        bpm = null,
        isNew = false,
        isLocked = false,
        comment = null,
    )

    private fun sheet(
        songId: String,
        level: Double,
        internal: Double?,
        type: String = "dx",
    ) = SheetEntity(
        "$songId-$type-master", songId, type, "master", null, level.toString(), level,
        internal?.toString(), internal, null, null, null, null, null, null, null,
        regionJp = true,
        regionIntl = true,
        regionUsa = true,
        regionCn = true,
    )

    private fun score(sheet: SheetEntity) = ScoreEntity(
        "profile", sheet.sheetKey, 100.5, ScoreRules.calculateRank(100.5), 0, null, null, 0,
    )

    private fun entry(id: String, title: String, level: Double, difficulty: String = "master") =
        ConstantTableEntry(id, id, title, "$id.png", difficulty, "dx", level, null, null, null)
}
