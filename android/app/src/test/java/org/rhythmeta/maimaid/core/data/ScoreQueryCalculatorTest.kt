package org.rhythmeta.maimaid.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rhythmeta.maimaid.core.database.ScoreEntity
import org.rhythmeta.maimaid.core.database.SheetEntity
import org.rhythmeta.maimaid.core.database.SongAliasEntity
import org.rhythmeta.maimaid.core.database.SongEntity

class ScoreQueryCalculatorTest {
    @Test
    fun `build excludes utage and calculates rating`() {
        val normal = song("normal", "Normal")
        val utage = song("utage", "宴", category = "Utage")
        val normalSheet = sheet("normal", 13.4)
        val utageSheet = sheet("utage", 14.0, type = "utage")

        val response = ScoreQueryCalculator.build(
            songs = listOf(normal, utage),
            sheets = listOf(normalSheet, utageSheet),
            scores = listOf(score(normalSheet, 100.5), score(utageSheet, 101.0)),
            aliases = emptyList(),
        )

        assertEquals(1, response.entries.size)
        assertEquals(RatingUtils.calculate(13.4, 100.5), response.entries.single().rating)
    }

    @Test
    fun `build derives max dx score for star badges`() {
        val sheet = sheet("song", 13.0).copy(total = 100)
        val response = ScoreQueryCalculator.build(
            songs = listOf(song("song", "Song")),
            sheets = listOf(sheet),
            scores = listOf(score(sheet, 100.5, dxScore = 285)),
            aliases = emptyList(),
        )

        val entry = response.entries.single()
        assertEquals(300, entry.maxDxScore)
        assertEquals(285, entry.dxScore)
        assertEquals(4, ScoreRules.dxStars(entry.dxScore, entry.maxDxScore))
    }

    @Test
    fun `cn build uses cn constant and excludes charts unavailable in cn`() {
        val cnSong = song("cn", "CN Song")
        val jpOnlySong = song("jp", "JP Song")
        val cnSheet = sheet("cn", 13.9).copy(cnLevelValue = 13.8, regionCn = true)
        val jpOnlySheet = sheet("jp", 13.9).copy(regionCn = false)

        val response = ScoreQueryCalculator.build(
            songs = listOf(cnSong, jpOnlySong),
            sheets = listOf(cnSheet, jpOnlySheet),
            scores = listOf(score(cnSheet, 100.0), score(jpOnlySheet, 100.0)),
            aliases = emptyList(),
            server = "cn",
        )

        assertEquals(listOf("cn"), response.entries.map(ScoreQueryEntry::songIdentifier))
        assertEquals(13.8, response.entries.single().level, 0.0)
        assertEquals(RatingUtils.calculate(13.8, 100.0), response.entries.single().rating)
    }

    @Test
    fun `search matches title artist and aliases`() {
        val song = song("id", "World's end", artist = "xi")
        val sheet = sheet("id", 13.0)
        val response = ScoreQueryCalculator.build(
            songs = listOf(song),
            sheets = listOf(sheet),
            scores = listOf(score(sheet, 100.0)),
            aliases = listOf(SongAliasEntity("id", "世界终结")),
        )

        listOf("WORLD", "XI", "世界终结").forEach { query ->
            assertEquals(1, filter(response, search = query).size)
        }
    }

    @Test
    fun `search preserves browsing order and leaves the browsing result intact`() {
        val entries = listOf(
            entry(sheetKey = "first", title = "World's end", rating = 100),
            entry(sheetKey = "other", title = "Other", rating = 300),
            entry(sheetKey = "last", title = "World of music", rating = 200),
        )

        assertEquals(
            listOf("first", "last"),
            ScoreQueryCalculator.search(entries, "  ＷＯＲＬＤ  ").map(ScoreQueryEntry::sheetKey),
        )
        assertEquals(listOf("first", "other", "last"), entries.map(ScoreQueryEntry::sheetKey))
        assertEquals(entries, ScoreQueryCalculator.search(entries, "  "))
    }

    @Test
    fun `combined filters require every selected category`() {
        val first = entry(rank = "SSS+", difficulty = "master", fc = "app", fs = "fsdp")
        val second = entry(rank = "SSS", difficulty = "expert", fc = "fc", fs = "fs")
        val settings = ScoreQueryFilterSettings(
            selectedDifficulties = setOf("master"),
            selectedRanks = setOf("SSS+"),
            selectedFc = setOf("AP+"),
            selectedFs = setOf("FDX+"),
        )

        val result = ScoreQueryCalculator.filterAndSort(
            entries = listOf(first, second),
            searchText = "",
            settings = settings,
            sortMode = ScoreQuerySortMode.Rating,
            ascending = false,
        )

        assertEquals(listOf(first), result)
    }

    @Test
    fun `sorting follows selected direction and remains stable on ties`() {
        val low = entry(sheetKey = "low", title = "B", rating = 100)
        val highB = entry(sheetKey = "high-b", title = "B", rating = 200)
        val highA = entry(sheetKey = "high-a", title = "A", rating = 200)

        assertEquals(
            listOf("high-a", "high-b", "low"),
            filter(ScoreQueryResponse(listOf(low, highB, highA)), ascending = false)
                .map(ScoreQueryEntry::sheetKey),
        )
        assertEquals(
            listOf("low", "high-a", "high-b"),
            filter(ScoreQueryResponse(listOf(low, highB, highA)), ascending = true)
                .map(ScoreQueryEntry::sheetKey),
        )
    }

    @Test
    fun `stats count unique songs and score badges`() {
        val first = entry(sheetKey = "a", songId = "song", achievement = 100.5, fc = "app", fs = "fsdp")
        val second = entry(sheetKey = "b", songId = "song", achievement = 100.0, fc = "fcp", fs = "fsp")
        val third = entry(sheetKey = "c", songId = "other", achievement = 99.0)
        val stats = ScoreQueryCalculator.build(
            songs = listOf(song("song", "Song"), song("other", "Other")),
            sheets = listOf(sheet("song", 13.0, key = "a"), sheet("song", 12.0, key = "b"), sheet("other", 11.0, key = "c")),
            scores = listOf(
                score(sheet("song", 13.0, key = "a"), first.achievement, first.fc, first.fs),
                score(sheet("song", 12.0, key = "b"), second.achievement, second.fc, second.fs),
                score(sheet("other", 11.0, key = "c"), third.achievement),
            ),
            aliases = emptyList(),
        ).stats

        assertEquals(2, stats.totalPlayed)
        assertEquals(1, stats.sssPlus)
        assertEquals(1, stats.sss)
        assertEquals(1, stats.fcCount)
        assertEquals(1, stats.apCount)
        assertEquals(1, stats.fsCount)
        assertEquals(1, stats.fsdCount)
    }

    @Test
    fun `build carries song category and version into entries`() {
        val chart = sheet("song", 13.0)
        val response = ScoreQueryCalculator.build(
            songs = listOf(song("song", "Song", category = "GAME＆VARIETY", version = "CiRCLE")),
            sheets = listOf(chart),
            scores = listOf(score(chart, 100.0)),
            aliases = emptyList(),
        )

        val entry = response.entries.single()
        assertEquals("GAME＆VARIETY", entry.category)
        assertEquals("CiRCLE", entry.version)
    }

    @Test
    fun `version filter matches selected versions and drops entries without a version`() {
        val current = entry(sheetKey = "current", version = "CiRCLE")
        val legacy = entry(sheetKey = "legacy", version = "maimai")
        val unknown = entry(sheetKey = "unknown", version = null)
        val entries = listOf(current, legacy, unknown)

        assertEquals(
            listOf("current"),
            filter(entries, ScoreQueryFilterSettings(selectedVersions = setOf("CiRCLE")))
                .map(ScoreQueryEntry::sheetKey),
        )
        assertEquals(
            listOf("current", "legacy"),
            filter(entries, ScoreQueryFilterSettings(selectedVersions = setOf("CiRCLE", "maimai")))
                .map(ScoreQueryEntry::sheetKey)
                .sorted(),
        )
        // 未选版本时不筛选，缺少版本信息的条目保留。
        assertEquals(3, filter(entries, ScoreQueryFilterSettings()).size)
    }

    @Test
    fun `category filter matches the song category exactly`() {
        val pop = entry(sheetKey = "pop", category = "POPS＆ANIME")
        val game = entry(sheetKey = "game", category = "GAME＆VARIETY")
        val entries = listOf(pop, game)

        assertEquals(
            listOf("pop"),
            filter(entries, ScoreQueryFilterSettings(selectedCategories = setOf("POPS＆ANIME")))
                .map(ScoreQueryEntry::sheetKey),
        )
        assertEquals(2, filter(entries, ScoreQueryFilterSettings()).size)
    }

    @Test
    fun `type filter normalizes standard to std`() {
        val dx = entry(sheetKey = "dx", type = "dx")
        val standard = entry(sheetKey = "standard", type = "standard")
        val std = entry(sheetKey = "std", type = "STD")
        val entries = listOf(dx, standard, std)

        assertEquals(
            listOf("standard", "std"),
            filter(entries, ScoreQueryFilterSettings(selectedTypes = setOf("std")))
                .map(ScoreQueryEntry::sheetKey),
        )
        assertEquals(
            listOf("dx"),
            filter(entries, ScoreQueryFilterSettings(selectedTypes = setOf("dx")))
                .map(ScoreQueryEntry::sheetKey),
        )
        assertEquals(3, filter(entries, ScoreQueryFilterSettings()).size)
    }

    @Test
    fun `level range filter hangs off the selected difficulty`() {
        val low = entry(sheetKey = "low", level = 11.9)
        val boundary = entry(sheetKey = "boundary", level = 12.0)
        val mid = entry(sheetKey = "mid", level = 12.5)
        val high = entry(sheetKey = "high", level = 14.6)
        val entries = listOf(low, boundary, mid, high)

        // 选了难度后区间才生效，区间两端包含在内。
        assertEquals(
            listOf("boundary", "mid"),
            filter(
                entries,
                ScoreQueryFilterSettings(
                    selectedDifficulties = setOf("master"),
                    minLevel = 12.0,
                    maxLevel = 13.0,
                ),
            ).map(ScoreQueryEntry::sheetKey),
        )
        // 没选难度时区间不参与筛选。
        assertEquals(4, filter(entries, ScoreQueryFilterSettings(minLevel = 12.0, maxLevel = 13.0)).size)
        // 选了难度但区间仍是全量时不额外过滤。
        assertEquals(4, filter(entries, ScoreQueryFilterSettings(selectedDifficulties = setOf("master"))).size)
    }

    @Test
    fun `filter settings count the new selections as active filters`() {
        assertTrue(ScoreQueryFilterSettings().isEmpty)
        assertTrue(ScoreQueryFilterSettings(minLevel = 1.0, maxLevel = 15.0).isEmpty)
        // 区间没挂在难度上时不参与筛选，因此不算激活。
        assertTrue(ScoreQueryFilterSettings(minLevel = 12.0).isEmpty)
        assertFalse(ScoreQueryFilterSettings(selectedDifficulties = setOf("master"), minLevel = 12.0).isEmpty)
        assertFalse(ScoreQueryFilterSettings(selectedDifficulties = setOf("expert"), maxLevel = 14.0).isEmpty)
        assertFalse(ScoreQueryFilterSettings(selectedVersions = setOf("CiRCLE")).isEmpty)
        assertFalse(ScoreQueryFilterSettings(selectedCategories = setOf("maimai")).isEmpty)
        assertFalse(ScoreQueryFilterSettings(selectedTypes = setOf("dx")).isEmpty)
    }

    private fun filter(
        response: ScoreQueryResponse,
        search: String = "",
        ascending: Boolean = false,
    ) = ScoreQueryCalculator.filterAndSort(
        entries = response.entries,
        searchText = search,
        settings = ScoreQueryFilterSettings(),
        sortMode = ScoreQuerySortMode.Rating,
        ascending = ascending,
    )

    private fun filter(
        entries: List<ScoreQueryEntry>,
        settings: ScoreQueryFilterSettings,
    ) = ScoreQueryCalculator.filterAndSort(
        entries = entries,
        searchText = "",
        settings = settings,
        sortMode = ScoreQuerySortMode.Rating,
        ascending = false,
    )

    private fun song(
        id: String,
        title: String,
        artist: String = "",
        category: String = "maimai",
        version: String? = null,
    ) = SongEntity(
        songIdentifier = id,
        category = category,
        title = title,
        artist = artist,
        imageName = "$id.png",
        version = version,
        releaseDate = null,
        sortOrder = 0,
        bpm = null,
        isNew = false,
        isLocked = false,
        comment = null,
    )

    private fun sheet(songId: String, level: Double, type: String = "dx", key: String = "$songId-$type-master") = SheetEntity(
        sheetKey = key,
        songIdentifier = songId,
        type = type,
        difficulty = "master",
        version = null,
        level = level.toString(),
        levelValue = level,
        internalLevel = level.toString(),
        internalLevelValue = level,
        noteDesigner = null,
        tap = null,
        hold = null,
        slide = null,
        touch = null,
        breakCount = null,
        total = null,
        regionJp = true,
        regionIntl = true,
        regionUsa = true,
        regionCn = true,
    )

    private fun score(
        sheet: SheetEntity,
        achievement: Double,
        fc: String? = null,
        fs: String? = null,
        dxScore: Int = 0,
    ) = ScoreEntity(
        profileId = "profile",
        sheetKey = sheet.sheetKey,
        achievement = achievement,
        rank = RatingUtils.rank(achievement),
        dxScore = dxScore,
        fc = fc,
        fs = fs,
        achievedAt = 0,
    )

    private fun entry(
        sheetKey: String = "sheet",
        songId: String = "song",
        title: String = "Song",
        rating: Int = 200,
        achievement: Double = 100.5,
        rank: String = "SSS+",
        difficulty: String = "master",
        fc: String? = null,
        fs: String? = null,
        level: Double = 13.0,
        type: String = "dx",
        category: String = "",
        version: String? = null,
    ) = ScoreQueryEntry(
        sheetKey = sheetKey,
        songIdentifier = songId,
        songTitle = title,
        artist = "",
        aliases = emptyList(),
        imageName = "",
        difficulty = difficulty,
        type = type,
        level = level,
        achievement = achievement,
        rank = rank,
        rating = rating,
        fc = fc,
        fs = fs,
        dxScore = 0,
        category = category,
        version = version,
    )
}
