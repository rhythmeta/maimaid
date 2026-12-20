package org.rhythmeta.maimaid.core.data

import java.util.Locale
import kotlin.math.floor
import org.rhythmeta.maimaid.core.database.ScoreEntity
import org.rhythmeta.maimaid.core.database.SheetEntity
import org.rhythmeta.maimaid.core.database.SongEntity

data class ConstantTableEntry(
    val id: String,
    val songIdentifier: String,
    val songTitle: String,
    val imageName: String,
    val difficulty: String,
    val type: String,
    val level: Double,
    val rank: String?,
    val fc: String?,
    val fs: String?,
    val category: String? = null,
    val version: String? = null,
    val isFavorite: Boolean = false,
    val achievement: Double? = null,
    val isUtage: Boolean = false,
    val utageKind: String? = null,
    /** Whether this exact sheet is playable on the profile's active server. */
    val isPlayableOnActiveServer: Boolean = true,
    /** False only when no sheet of the song is playable on any server (a removed song). */
    val isAvailableAnywhere: Boolean = true,
)

data class ConstantTableSection(
    val levelLabel: String,
    val entries: List<ConstantTableEntry>,
)

data class ConstantTableResponse(
    val entries: List<ConstantTableEntry> = emptyList(),
    val userName: String? = null,
    val server: String = "jp",
    val version: String? = null,
) {
    fun sections(
        minLevel: Double,
        maxLevel: Double,
        includeScores: Boolean = false,
        utageOnly: Boolean = false,
    ): List<ConstantTableSection> = ConstantTableCalculator.sections(entries, minLevel, maxLevel, includeScores, utageOnly)
}

object ConstantTableCalculator {
    fun build(
        songs: List<SongEntity>,
        sheets: List<SheetEntity>,
        scores: List<ScoreEntity>,
        userName: String? = null,
        server: String = "jp",
        version: String? = null,
    ): ConstantTableResponse {
        val songsById = songs.associateBy(SongEntity::songIdentifier)
        val availableSongIds = sheets.asSequence()
            .filter { !it.isRemoved && (it.regionJp || it.regionIntl || it.regionCn) }
            .map(SheetEntity::songIdentifier)
            .toSet()
        val scoresBySheet = scores.associateBy(ScoreEntity::sheetKey)
        val entries = sheets.mapNotNull { sheet ->
            val song = songsById[sheet.songIdentifier] ?: return@mapNotNull null
            val isUtage = sheet.type.contains("utage", ignoreCase = true) || isUtage(song)
            val metadata = ServerChartPolicy.metadata(sheet, server)
            // Read the raw override before metadata fills missing numbers from display/base levels.
            val regionalInternalLevel = when (server.lowercase(Locale.ROOT)) {
                "cn" -> sheet.cnInternalLevelValue ?: sheet.cnInternalLevel?.toDoubleOrNull()
                "intl", "us", "usa" -> sheet.intlInternalLevelValue ?: sheet.intlInternalLevel?.toDoubleOrNull()
                else -> null
            }
            val level = regionalInternalLevel
                ?: metadata.internalLevelValue
                ?: metadata.internalLevel?.toDoubleOrNull()
                ?: metadata.levelValue
                ?: metadata.level.toDoubleOrNull()
                ?: return@mapNotNull null
            if (!level.isFinite() || level <= 0.0) return@mapNotNull null
            val score = scoresBySheet[sheet.sheetKey]
            ConstantTableEntry(
                id = sheet.sheetKey,
                songIdentifier = song.songIdentifier,
                songTitle = song.title,
                imageName = song.imageName,
                difficulty = sheet.difficulty,
                type = sheet.type,
                level = level,
                rank = score?.let { ScoreRules.calculateRank(it.achievement) },
                fc = score?.fc,
                fs = score?.fs,
                category = song.category,
                version = song.version,
                isFavorite = song.isFavorite,
                achievement = score?.achievement,
                isUtage = isUtage,
                utageKind = sheet.difficulty.trim().trim('[', ']', '【', '】', '［', '］')
                    .takeIf { isUtage && it.isNotBlank() && it.lowercase(Locale.ROOT) !in RegularDifficulties },
                isPlayableOnActiveServer = ServerChartPolicy.isPlayable(sheet, server),
                isAvailableAnywhere = sheet.songIdentifier in availableSongIds,
            )
        }.sortedWith(entryComparator)
        return ConstantTableResponse(
            entries = entries,
            userName = userName?.trim()?.takeIf(String::isNotEmpty),
            server = server,
            version = version,
        )
    }

    fun sections(
        entries: List<ConstantTableEntry>,
        minLevel: Double,
        maxLevel: Double,
        includeScores: Boolean = false,
        utageOnly: Boolean = false,
    ): List<ConstantTableSection> = entries
        .filter { it.isUtage == utageOnly }
        .filter { utageOnly || it.level >= minLevel - LevelPrecisionTolerance && it.level <= maxLevel + LevelPrecisionTolerance }
        .groupBy { constantKey(it.level) }
        .map { (level, group) ->
            ConstantTableSection(level, group.sortedWith(if (includeScores) scoreComparator else entryComparator))
        }
        .sortedByDescending { it.levelLabel.toDoubleOrNull() ?: 0.0 }

    private fun constantKey(level: Double): String = String.format(
        Locale.ROOT,
        "%.1f",
        floor(level * 10.0 + LevelPrecisionTolerance) / 10.0,
    )

    private fun isUtage(song: SongEntity): Boolean =
        song.category.contains("utage", ignoreCase = true) || song.category.contains("宴")

    private val entryComparator = compareBy(
        { it.songTitle.lowercase(Locale.ROOT) },
        { -difficultyOrder(it.difficulty) },
        { it.type.lowercase(Locale.ROOT) },
        ConstantTableEntry::id,
    )

    private val scoreComparator = compareByDescending<ConstantTableEntry> { it.achievement }
        .then(entryComparator)

    internal const val LevelPrecisionTolerance = 0.0000001
    private val RegularDifficulties = setOf("basic", "advanced", "expert", "master", "remaster", "utage")

    private fun difficultyOrder(difficulty: String): Int = when (difficulty.lowercase()) {
        "basic" -> 0
        "advanced" -> 1
        "expert" -> 2
        "master" -> 3
        "remaster" -> 4
        else -> -1
    }
}
