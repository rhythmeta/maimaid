package org.rhythmeta.maimaid.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.rhythmeta.maimaid.core.database.ScoreEntity
import org.rhythmeta.maimaid.core.database.SheetEntity
import org.rhythmeta.maimaid.core.database.SongEntity

class ConstantTableCalculatorTest {
    @Test
    fun `build preserves utage internal constants and modes exclude the other chart kind`() {
        val normal = song("normal", "Song")
        val utage = song("utage", "宴", "宴会場")
        val normalSheet = sheet("normal", 13.0, 13.4)
        val utageSheet = sheet("utage", 14.0, 14.9, type = "utage").copy(difficulty = "[協]")
        val result = ConstantTableCalculator.build(
            songs = listOf(normal, utage),
            sheets = listOf(normalSheet, utageSheet),
            scores = listOf(score(normalSheet)),
        )

        assertEquals(2, result.entries.size)
        val regular = result.sections(13.0, 15.0).single().entries.single()
        assertEquals("normal", regular.songIdentifier)
        assertEquals(13.4, regular.level, 0.0)
        assertEquals("SSS+", regular.rank)
        assertEquals(100.5, regular.achievement ?: 0.0, 0.0)
        val utageEntry = result.sections(13.0, 15.0, utageOnly = true).single().entries.single()
        assertEquals("utage", utageEntry.songIdentifier)
        assertEquals(14.9, utageEntry.level, 0.0)
        assertEquals("協", utageEntry.utageKind)
    }

    @Test
    fun `utage detection supports category or sheet type and marks server availability`() {
        val categoryUtage = song("category", "Category", "宴会場")
        val typedUtage = song("typed", "Typed")
        val unavailable = song("unavailable", "Unavailable", "宴会場")
        val result = ConstantTableCalculator.build(
            songs = listOf(categoryUtage, typedUtage, unavailable),
            sheets = listOf(
                sheet("category", 14.0, 14.8).copy(difficulty = "光", cnInternalLevelValue = 14.3),
                sheet("typed", 14.0, null, "UTAGE").copy(difficulty = "宴", internalLevel = "14.4"),
                sheet("unavailable", 14.0, 14.9, "utage").copy(regionCn = false),
            ),
            scores = emptyList(),
            server = "cn",
        )

        assertEquals(emptyList<ConstantTableSection>(), result.sections(1.0, 15.0))
        val utageEntries = result.sections(1.0, 15.0, utageOnly = true).flatMap(ConstantTableSection::entries)
        assertEquals(listOf("unavailable", "typed", "category"), utageEntries.map(ConstantTableEntry::songIdentifier))
        assertEquals(listOf(14.9, 14.4, 14.3), utageEntries.map(ConstantTableEntry::level))
        assertEquals(listOf(null, "宴", "光"), utageEntries.map(ConstantTableEntry::utageKind))
        assertEquals(listOf(false, true, true), utageEntries.map(ConstantTableEntry::isPlayableOnActiveServer))
        assertEquals(listOf(true, true, true), utageEntries.map(ConstantTableEntry::isAvailableAnywhere))
    }

    @Test
    fun `cn build uses cn constant and marks charts unavailable in cn`() {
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

        assertEquals(setOf("cn", "jp"), result.entries.map(ConstantTableEntry::songIdentifier).toSet())
        val cn = result.entries.first { it.songIdentifier == "cn" }
        val jp = result.entries.first { it.songIdentifier == "jp" }
        assertEquals(13.8, cn.level, 0.0)
        assertEquals(true, cn.isPlayableOnActiveServer)
        assertEquals(false, jp.isPlayableOnActiveServer)
        assertEquals(true, jp.isAvailableAnywhere)
    }

    @Test
    fun `regional internal text takes precedence over display and base numeric constants`() {
        val song = song("utage", "Utage", "宴会場")
        val sheet = sheet("utage", 14.0, 14.6, "utage").copy(
            difficulty = "光",
            cnLevelValue = 10.0,
            cnInternalLevel = "10.8",
            intlInternalLevel = "11.7",
        )

        mapOf("jp" to 14.6, "cn" to 10.8, "intl" to 11.7, "us" to 11.7, "usa" to 11.7)
            .forEach { (server, expected) ->
                val result = ConstantTableCalculator.build(listOf(song), listOf(sheet), emptyList(), server = server)
                assertEquals(server, expected, result.entries.single().level, 0.0)
            }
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
    fun `utage mode ignores the regular range and includes every utage constant`() {
        val entries = listOf(
            entry("regular", "Regular", 14.5),
            entry("low-utage", "Low", 3.0).copy(isUtage = true),
            entry("middle-utage", "Middle", 12.7).copy(isUtage = true),
            entry("high-utage", "High", 14.7).copy(isUtage = true),
        )

        assertEquals(
            listOf("high-utage", "middle-utage", "low-utage"),
            ConstantTableResponse(entries).sections(14.0, 15.0, utageOnly = true)
                .flatMap(ConstantTableSection::entries).map(ConstantTableEntry::id),
        )
        assertEquals(
            listOf("regular"),
            ConstantTableResponse(entries).sections(14.0, 15.0)
                .flatMap(ConstantTableSection::entries).map(ConstantTableEntry::id),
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
