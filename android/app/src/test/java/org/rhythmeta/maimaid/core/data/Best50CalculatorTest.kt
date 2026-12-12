package org.rhythmeta.maimaid.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.rhythmeta.maimaid.core.database.Best50Row
import org.rhythmeta.maimaid.core.database.GameVersionEntity
import org.rhythmeta.maimaid.core.database.SheetEntity
import org.rhythmeta.maimaid.core.database.SongEntity

class Best50CalculatorTest {
    @Test
    fun `achievement and dx percentage break ties before both group cutoffs`() {
        val capacities = listOf("old" to 35, "new" to 15)
        val rows = capacities.flatMap { (group, capacity) ->
            val candidates = listOf(
                row().copy(sheetKey = "$group-lower-dx", achievement = 100.0001, dxScore = 3_000, maxDxScore = 6_000),
                row().copy(sheetKey = "$group-lower-achievement", achievement = 100.0),
            ) + List(capacity - 2) { index ->
                row().copy(sheetKey = "$group-filler-$index", achievement = 100.0002)
            } + listOf(
                row().copy(sheetKey = "$group-higher-dx", achievement = 100.0001, dxScore = 900, maxDxScore = 1_000),
                row().copy(sheetKey = "$group-higher-achievement", achievement = 100.0002, dxScore = 0),
            )
            candidates.map { candidate ->
                candidate.copy(
                    songIdentifier = candidate.sheetKey,
                    songVersion = if (group == "old") "DX" else "CiRCLE",
                    sheetVersion = if (group == "old") "DX" else "CiRCLE",
                )
            }
        }
        val result = calculateBest50(
            rows = rows,
            versions = listOf(
                GameVersionEntity("DX", "DX", null, 0),
                GameVersionEntity("UNiVERSE", "UNiVERSE", null, 1),
                GameVersionEntity("CiRCLE", "CiRCLE", null, 2),
            ),
            songs = rows.map { row -> song().copy(songIdentifier = row.songIdentifier, version = row.songVersion) },
            sheets = rows.map { row ->
                sheet().copy(sheetKey = row.sheetKey, songIdentifier = row.songIdentifier, version = row.sheetVersion)
            },
            server = "jp",
            b35Count = 35,
            b15Count = 15,
            versionOverride = "CiRCLE",
        )

        capacities.forEach { (group, capacity) ->
            val selected = if (group == "old") result.b35 else result.b15
            val expected = List(capacity - 2) { "$group-filler-$it" } +
                listOf("$group-higher-achievement", "$group-higher-dx")
            assertEquals(expected, selected.map { it.sheetKey })
            assertEquals(1, selected.map { it.rating }.distinct().size)
        }
        assertEquals((result.b35 + result.b15).sumOf { it.rating }, result.total)
    }

    @Test
    fun `filters refill both groups from all candidates before sorting and taking capacities`() {
        val capacities = listOf("old" to 35, "new" to 15)
        val rows = capacities.flatMap { (group, capacity) ->
            val excluded = List(capacity) { index ->
                row().copy(sheetKey = "$group-excluded-$index", difficulty = "expert", achievement = 101.0)
            }
            val matching = listOf(
                row().copy(sheetKey = "$group-lower-dx", achievement = 100.0001, dxScore = 3_000, maxDxScore = 3_050),
                row().copy(sheetKey = "$group-lower-achievement", achievement = 100.0),
            ) + List(capacity - 2) { index ->
                row().copy(sheetKey = "$group-filler-$index", achievement = 100.0002)
            } + listOf(
                row().copy(sheetKey = "$group-higher-dx", achievement = 100.0001, dxScore = 990, maxDxScore = 1_000),
                row().copy(sheetKey = "$group-higher-achievement", achievement = 100.0002, dxScore = 2_910),
            )
            (excluded + matching).map { candidate ->
                candidate.copy(
                    songIdentifier = candidate.sheetKey,
                    songVersion = if (group == "old") "DX" else "CiRCLE",
                    sheetVersion = if (group == "old") "DX" else "CiRCLE",
                    fc = "app",
                    fs = "fsdp",
                )
            }
        }
        val filters = Best50FilterSettings(
            selectedDifficulties = setOf("master"),
            selectedCategories = setOf("maimai"),
            selectedTypes = setOf("dx"),
            selectedRanks = setOf("SSS"),
            selectedDxStars = setOf(5, 6),
            selectedFc = setOf("AP+"),
            selectedFs = setOf("FDX+"),
        )

        val result = calculateRows(rows, filters = filters)

        capacities.forEach { (group, capacity) ->
            val selected = if (group == "old") result.b35 else result.b15
            val expected = List(capacity - 2) { "$group-filler-$it" } +
                listOf("$group-higher-achievement", "$group-higher-dx")
            assertEquals(expected, selected.map { it.sheetKey })
            assertEquals(1, selected.map { it.rating }.distinct().size)
        }
        assertEquals((result.b35 + result.b15).sumOf { it.rating }, result.total)
    }

    @Test
    fun `constant range refills both full capacities from candidates below the unfiltered cutoff`() {
        val capacities = listOf("old" to 35, "new" to 15)
        val rows = capacities.flatMap { (group, capacity) ->
            val excluded = List(capacity) { index ->
                row().copy(sheetKey = "$group-excluded-$index", internalLevelValue = 15.0)
            }
            val matching = List(capacity + 1) { index ->
                row().copy(
                    sheetKey = "$group-match-$index",
                    internalLevelValue = if (index % 2 == 0) 13.7 else 14.4,
                )
            }
            (excluded + matching).map { candidate ->
                candidate.copy(
                    songIdentifier = candidate.sheetKey,
                    songVersion = if (group == "old") "DX" else "CiRCLE",
                    sheetVersion = if (group == "old") "DX" else "CiRCLE",
                )
            }
        }
        val filters = Best50FilterSettings(
            selectedDifficulties = setOf("master"), minLevel = 13.7, maxLevel = 14.4,
        )

        val unfiltered = calculateRows(rows)
        val filtered = calculateRows(rows, filters = filters)

        capacities.forEach { (group, capacity) ->
            val original = if (group == "old") unfiltered.b35 else unfiltered.b15
            val selected = if (group == "old") filtered.b35 else filtered.b15
            assertEquals(capacity, selected.size)
            assertTrue(original.all { it.sheetKey.startsWith("$group-excluded-") })
            assertTrue(selected.all { it.sheetKey.startsWith("$group-match-") })
            assertTrue(selected.all { it.level in 13.7..14.4 })
        }
        assertEquals((filtered.b35 + filtered.b15).sumOf { it.rating }, filtered.total)
    }

    @Test
    fun `constant range checks the resolved constant without rounding fitted values`() {
        val filters = Best50FilterSettings(
            selectedDifficulties = setOf("master"), minLevel = 13.7, maxLevel = 14.4,
        )
        val historicalSheet = sheet().copy(multiverInternalLevelValue = mapOf("CiRCLE" to 13.7))
        val results = Best50ConstantMode.entries.associateWith { mode ->
            calculate(
                server = "jp", sheet = historicalSheet, constantMode = mode,
                chartFit = chartFit(14.49), filters = filters,
            )
        }

        assertEquals(13.9, results.getValue(Best50ConstantMode.Server).b15.single().level, 0.0)
        assertEquals(13.7, results.getValue(Best50ConstantMode.Version).b15.single().level, 0.0)
        assertTrue(results.getValue(Best50ConstantMode.Fitted).isEmpty)
    }

    @Test
    fun `changing and clearing filters always selects from the original candidates`() {
        val rows = listOf(
            row().copy(sheetKey = "expert", difficulty = "expert", achievement = 100.5),
            row().copy(sheetKey = "master", achievement = 100.0),
        )

        val original = calculateRows(rows, b15Count = 1)
        val master = calculateRows(rows, filters = Best50FilterSettings(selectedDifficulties = setOf("master")), b15Count = 1)
        val expert = calculateRows(rows, filters = Best50FilterSettings(selectedDifficulties = setOf("expert")), b15Count = 1)
        val cleared = calculateRows(rows, filters = Best50FilterSettings(), b15Count = 1)

        assertEquals(listOf("expert"), original.b15.map { it.sheetKey })
        assertEquals(listOf("master"), master.b15.map { it.sheetKey })
        assertEquals(original, expert)
        assertEquals(original, cleared)
    }

    @Test
    fun `no matching candidates returns an empty state with the selected version`() {
        val result = calculate(
            server = "jp",
            sheet = sheet(),
            filters = Best50FilterSettings(selectedDifficulties = setOf("basic")),
        )

        assertEquals(0, result.total)
        assertTrue(result.b35.isEmpty())
        assertTrue(result.b15.isEmpty())
        assertTrue(result.isEmpty)
        assertEquals("CiRCLE", result.latestVersion)
    }

    @Test
    fun `filtered candidates respect custom and zero capacities independently`() {
        val rows = listOf("DX", "CiRCLE").flatMap { version ->
            List(5) { index ->
                row().copy(
                    sheetKey = "$version-$index",
                    songIdentifier = "$version-$index",
                    songVersion = version,
                    sheetVersion = version,
                )
            }
        }
        val filters = Best50FilterSettings(selectedDifficulties = setOf("master"))

        val custom = calculateRows(rows, filters = filters, b35Count = 2, b15Count = 1)
        val zero = calculateRows(rows, filters = filters, b35Count = 0, b15Count = 0)

        assertEquals(listOf("DX-0", "DX-1"), custom.b35.map { it.sheetKey })
        assertEquals(listOf("CiRCLE-0"), custom.b15.map { it.sheetKey })
        assertEquals(custom.b35.sumOf { it.rating } + custom.b15.sumOf { it.rating }, custom.total)
        assertTrue(zero.isEmpty)
        assertEquals(0, zero.total)
    }

    @Test
    fun `active filters preserve historical cn availability and version constant rules`() {
        val historicalSheet = sheet().copy(
            regionCn = false,
            multiverInternalLevelValue = mapOf("CiRCLE" to 13.7),
        )
        val filters = Best50FilterSettings(selectedDifficulties = setOf("master"))

        val historical = calculate(
            server = "cn",
            sheet = historicalSheet,
            constantMode = Best50ConstantMode.Version,
            filters = filters,
        )
        val current = calculate(
            server = "cn",
            sheet = historicalSheet,
            versionOverride = null,
            filters = filters,
        )

        assertEquals(13.7, historical.b15.single().level, 0.0001)
        assertTrue(historical.b35.isEmpty())
        assertTrue(current.isEmpty)
    }

    @Test
    fun `active filters preserve each constant mode`() {
        val filters = Best50FilterSettings(selectedDifficulties = setOf("master"))
        val expectedLevels = mapOf(
            Best50ConstantMode.Server to 13.9,
            Best50ConstantMode.Fitted to 14.2,
            Best50ConstantMode.Version to 13.7,
        )

        expectedLevels.forEach { (mode, level) ->
            val result = calculate(
                server = "jp",
                sheet = sheet().copy(multiverInternalLevelValue = mapOf("CiRCLE" to 13.7)),
                constantMode = mode,
                chartFit = chartFit(14.2),
                filters = filters,
            )

            assertEquals(level, result.b15.single().level, 0.0001)
            assertEquals(RatingUtils.calculate(level, 100.0), result.total)
        }
    }

    @Test
    fun `remaster bucket classification still sees base charts excluded by filters`() {
        val result = calculateRows(
            rows = listOf(
                row().copy(sheetKey = "base", difficulty = "expert", songVersion = "DX", sheetVersion = "DX"),
                row().copy(sheetKey = "remaster", difficulty = "remaster"),
            ),
            filters = Best50FilterSettings(selectedDifficulties = setOf("remaster")),
        )

        assertEquals(listOf("remaster"), result.b35.map { it.sheetKey })
        assertTrue(result.b15.isEmpty())
    }

    @Test
    fun `remaster added in previous version stays old when base charts are older`() {
        val base = sheet().copy(
            sheetKey = "song-dx-master",
            difficulty = "master",
            version = "Splash+",
        )
        val remaster = sheet().copy(
            sheetKey = "song-dx-remaster",
            difficulty = "remaster",
            version = "CiRCLE",
        )
        val result = calculateBest50(
            rows = listOf(row(), row().copy(sheetKey = "song-dx-remaster", difficulty = "remaster", sheetVersion = "CiRCLE")),
            versions = listOf(
                GameVersionEntity("Splash+", "Splash+", null, 0),
                GameVersionEntity("CiRCLE", "CiRCLE", null, 1),
                GameVersionEntity("CiRCLE+", "CiRCLE+", null, 2),
            ),
            songs = listOf(song().copy(version = "Splash+")),
            sheets = listOf(base, remaster),
            server = "jp",
            b35Count = 35,
            b15Count = 15,
            versionOverride = "CiRCLE+",
        )

        assertEquals(setOf("song-dx-remaster", "song-dx-master"), result.b35.map { it.sheetKey }.toSet())
        assertTrue(result.b15.isEmpty())
    }

    @Test
    fun `uses the active server constant and availability`() {
        val jp = calculate(server = "jp", sheet = sheet())
        val cn = calculate(server = "cn", sheet = sheet())
        val unavailableCn = calculate(
            server = "cn",
            sheet = sheet().copy(regionCn = false),
            versionOverride = null,
        )

        assertEquals(13.9, jp.b15.single().level, 0.0001)
        assertEquals(13.8, cn.b15.single().level, 0.0001)
        assertTrue(unavailableCn.isEmpty)
    }

    @Test
    fun `manual version selection treats cn charts as playable and uses normal version rules`() {
        val result = calculate(
            server = "cn",
            sheet = sheet().copy(regionCn = false),
        )

        assertEquals(1, result.b15.size)
        assertTrue(result.b35.isEmpty())
    }

    @Test
    fun `fitted mode uses chart fit constant and stores it in the entry`() {
        val result = calculate(
            server = "jp",
            sheet = sheet(),
            constantMode = Best50ConstantMode.Fitted,
            chartFit = chartFit(14.2),
        )

        assertEquals(14.2, result.b15.single().level, 0.0001)
        assertEquals(RatingUtils.calculate(14.2, 100.0), result.b15.single().rating)
    }

    @Test
    fun `version mode uses the selected version constant`() {
        val result = calculate(
            server = "jp",
            sheet = sheet().copy(multiverInternalLevelValue = mapOf("CiRCLE" to 13.7)),
            constantMode = Best50ConstantMode.Version,
        )

        assertEquals(13.7, result.b15.single().level, 0.0001)
        assertEquals(RatingUtils.calculate(13.7, 100.0), result.b15.single().rating)
    }

    @Test
    fun `selected mode falls back to the server constant when data is unavailable`() {
        val fitted = calculate(
            server = "cn",
            sheet = sheet(),
            constantMode = Best50ConstantMode.Fitted,
        )
        val version = calculate(
            server = "cn",
            sheet = sheet(),
            constantMode = Best50ConstantMode.Version,
        )

        assertEquals(13.8, fitted.b15.single().level, 0.0001)
        assertEquals(13.8, version.b15.single().level, 0.0001)
    }

    @Test
    fun `cn synced song enters b15 instead of b35`() {
        val syncedSheet = sheet().copy(version = "MAGiCAL", providerSongId = 12_025)
        val result = calculateBest50(
            rows = listOf(row().copy(songVersion = "MAGiCAL", sheetVersion = "MAGiCAL", songId = 12_025)),
            versions = listOf(
                GameVersionEntity("PRiSM PLUS", "PRiSM+", null, 0),
                GameVersionEntity("CiRCLE", "CiRCLE", null, 1),
                GameVersionEntity("MAGiCAL", "MAGiCAL", null, 2),
            ),
            songs = listOf(
                song().copy(version = "MAGiCAL"),
                // The CN current version resolves to CiRCLE: the CN song is
                // playable, its upcoming-version sibling is not.
                song().copy(songIdentifier = "circle-cn", version = "CiRCLE"),
                song().copy(songIdentifier = "circle-upcoming", version = "CiRCLE", releaseDate = "2099-01-01"),
            ),
            sheets = listOf(
                syncedSheet,
                sheet().copy(sheetKey = "circle-cn-dx-master", songIdentifier = "circle-cn", version = "CiRCLE"),
                sheet().copy(
                    sheetKey = "circle-upcoming-dx-master",
                    songIdentifier = "circle-upcoming",
                    version = "CiRCLE",
                    regionCn = false,
                ),
            ),
            server = "cn",
            b35Count = 35,
            b15Count = 15,
            versionOverride = null,
        )

        assertEquals(listOf("song-dx-master"), result.b15.map { it.sheetKey })
        assertTrue(result.b35.isEmpty())
    }

    @Test
    fun `cn preview song outside the synced list stays in b35`() {
        val result = calculateBest50(
            rows = listOf(row().copy(songVersion = "MAGiCAL", sheetVersion = "MAGiCAL", songId = 12_345)),
            versions = listOf(
                GameVersionEntity("PRiSM PLUS", "PRiSM+", null, 0),
                GameVersionEntity("CiRCLE", "CiRCLE", null, 1),
                GameVersionEntity("MAGiCAL", "MAGiCAL", null, 2),
            ),
            songs = listOf(
                song().copy(version = "MAGiCAL"),
                song().copy(songIdentifier = "circle-cn", version = "CiRCLE"),
                song().copy(songIdentifier = "circle-upcoming", version = "CiRCLE", releaseDate = "2099-01-01"),
            ),
            sheets = listOf(
                sheet().copy(version = "MAGiCAL", providerSongId = 12_345),
                sheet().copy(sheetKey = "circle-cn-dx-master", songIdentifier = "circle-cn", version = "CiRCLE"),
                sheet().copy(
                    sheetKey = "circle-upcoming-dx-master",
                    songIdentifier = "circle-upcoming",
                    version = "CiRCLE",
                    regionCn = false,
                ),
            ),
            server = "cn",
            b35Count = 35,
            b15Count = 15,
            versionOverride = null,
        )

        assertEquals(listOf("song-dx-master"), result.b35.map { it.sheetKey })
        assertTrue(result.b15.isEmpty())
    }

    private fun calculate(
        server: String,
        sheet: SheetEntity,
        constantMode: Best50ConstantMode = Best50ConstantMode.Server,
        chartFit: StaticBundleResponse.ChartFitPayload = StaticBundleResponse.ChartFitPayload(),
        versionOverride: String? = "CiRCLE",
        filters: Best50FilterSettings = Best50FilterSettings(),
    ): Best50State = calculateBest50(
        rows = listOf(row()),
        versions = listOf(GameVersionEntity("CiRCLE", "CiRCLE", null, 0)),
        songs = listOf(song()),
        sheets = listOf(sheet),
        server = server,
        b35Count = 35,
        b15Count = 15,
        versionOverride = versionOverride,
        constantMode = constantMode,
        chartFit = chartFit,
        filters = filters,
    )

    private fun calculateRows(
        rows: List<Best50Row>,
        filters: Best50FilterSettings = Best50FilterSettings(),
        b35Count: Int = 35,
        b15Count: Int = 15,
    ): Best50State = calculateBest50(
        rows = rows,
        versions = listOf(
            GameVersionEntity("DX", "DX", null, 0),
            GameVersionEntity("UNiVERSE", "UNiVERSE", null, 1),
            GameVersionEntity("CiRCLE", "CiRCLE", null, 2),
        ),
        songs = rows.map { row -> song().copy(songIdentifier = row.songIdentifier, version = row.songVersion) },
        sheets = rows.map { row ->
            sheet().copy(
                sheetKey = row.sheetKey,
                songIdentifier = row.songIdentifier,
                version = row.sheetVersion,
                difficulty = row.difficulty,
                type = row.type,
                internalLevelValue = row.internalLevelValue,
            )
        },
        server = "jp",
        b35Count = b35Count,
        b15Count = b15Count,
        versionOverride = "CiRCLE",
        filters = filters,
    )

    private fun chartFit(constant: Double) = StaticBundleResponse.ChartFitPayload(
        charts = mapOf(
            "10001" to listOf(
                StaticBundleResponse.ChartFitStat(diff = "13+", fitDifficulty = constant),
            ),
        ),
    )

    private fun song() = SongEntity(
        songIdentifier = "song",
        category = "maimai",
        title = "Song",
        artist = "",
        imageName = "song.png",
        version = "CiRCLE",
        releaseDate = null,
        sortOrder = 0,
        bpm = null,
        isNew = false,
        isLocked = false,
        comment = null,
    )

    private fun sheet() = SheetEntity(
        sheetKey = "song-dx-master",
        songIdentifier = "song",
        type = "dx",
        difficulty = "master",
        version = "CiRCLE",
        level = "13+",
        levelValue = 13.6,
        internalLevel = "13.9",
        internalLevelValue = 13.9,
        noteDesigner = null,
        tap = null,
        hold = null,
        slide = null,
        touch = null,
        breakCount = null,
        total = 1_000,
        regionJp = true,
        regionIntl = true,
        regionUsa = true,
        regionCn = true,
        cnInternalLevel = "13.8",
        cnInternalLevelValue = 13.8,
        providerSongId = 10_001,
    )

    private fun row() = Best50Row(
        profileId = "profile",
        sheetKey = "song-dx-master",
        achievement = 100.0,
        resultRank = "SSS",
        dxScore = 3_000,
        fc = null,
        fs = null,
        songIdentifier = "song",
        songId = 1,
        title = "Song",
        imageName = "song.png",
        category = "maimai",
        songVersion = "CiRCLE",
        type = "dx",
        difficulty = "master",
        sheetVersion = "CiRCLE",
        internalLevelValue = 13.9,
        maxDxScore = 3_000,
        regionJp = true,
        regionIntl = true,
        regionCn = true,
    )
}
