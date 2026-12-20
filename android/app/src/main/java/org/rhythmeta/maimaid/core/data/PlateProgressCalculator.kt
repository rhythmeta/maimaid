package org.rhythmeta.maimaid.core.data

import java.util.Locale
import org.rhythmeta.maimaid.core.database.GameVersionEntity
import org.rhythmeta.maimaid.core.database.ScoreEntity
import org.rhythmeta.maimaid.core.database.SheetEntity
import org.rhythmeta.maimaid.core.database.SongEntity

enum class PlateType {
    Kiwami,
    Sho,
    Shin,
    Maimai,
    ;

    fun isAchieved(score: ScoreEntity?): Boolean = when (this) {
        Kiwami -> ScoreRules.canonicalFc(score?.fc) in setOf("fc", "fcp", "ap", "app")
        Sho -> (score?.achievement ?: 0.0) >= 100.0
        Shin -> ScoreRules.canonicalFc(score?.fc) in setOf("ap", "app")
        Maimai -> ScoreRules.canonicalFs(score?.fs) in setOf("fsd", "fsdp")
    }
}

data class VersionPlateGroup(
    val name: String,
    val platePrefix: String,
    val versions: List<String>,
    val isOldFrame: Boolean,
    val hasSho: Boolean,
    val includeReMasterByDefault: Boolean,
) {
    val id: String get() = if (name == "舞代") "old-frame" else "$platePrefix:${versions.firstOrNull().orEmpty()}"
    val displayName: String get() = if (name == platePrefix || name == "舞代") name else platePrefix

    fun supportedDifficulty(difficulty: String): String =
        if (difficulty == "remaster" && !includeReMasterByDefault) "master" else difficulty

    fun supportedPlate(plateType: PlateType): PlateType =
        if (plateType == PlateType.Sho && !hasSho) PlateType.Kiwami else plateType
}

data class PlateChartEntry(
    val song: SongEntity,
    val sheet: SheetEntity,
    val score: ScoreEntity?,
    val achieved: Boolean,
)

data class PlateLevelSection(
    val level: String,
    val charts: List<PlateChartEntry>,
) {
    val completedCount: Int get() = charts.count(PlateChartEntry::achieved)
}

data class PlateProgressResponse(
    val groups: List<VersionPlateGroup> = emptyList(),
    val selectedGroup: VersionPlateGroup? = null,
    val difficulty: String = "master",
    val plateType: PlateType = PlateType.Sho,
    val sections: List<PlateLevelSection> = emptyList(),
    val chronologicalGroups: List<VersionPlateGroup> = groups,
) {
    val newestFirstGroups: List<VersionPlateGroup>
        get() {
            val ordered = chronologicalGroups.reversed().toMutableList()
            // Keep the aggregate at the DX/classic boundary without changing the default selection.
            if (ordered.lastOrNull()?.id == "old-frame") {
                val boundary = ordered.indexOfFirst(VersionPlateGroup::isOldFrame)
                val aggregate = ordered.removeAt(ordered.lastIndex)
                ordered.add(boundary, aggregate)
            }
            return ordered
        }

    val totalCount: Int get() = sections.sumOf { it.charts.size }
    val completedCount: Int get() = sections.sumOf(PlateLevelSection::completedCount)
    val remainingCount: Int get() = (totalCount - completedCount).coerceAtLeast(0)
    val progress: Float get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount
}

object PlateProgressCalculator {
    val difficulties = listOf("basic", "advanced", "expert", "master", "remaster")

    fun buildGroups(versions: List<GameVersionEntity>): List<VersionPlateGroup> {
        val ordered = versions.sortedBy(GameVersionEntity::sortOrder)
        if (ordered.isEmpty()) return emptyList()
        val dxIndex = ordered.indexOfFirst {
            it.name.contains("でらっくす", ignoreCase = true) || it.name.contains(" DX", ignoreCase = true)
        }.takeIf { it >= 0 } ?: ordered.size
        val greenIndex = ordered.indexOfFirst { it.name.contains("GreeN", ignoreCase = true) }
            .takeIf { it >= 0 } ?: ordered.size
        val groups = ordered
            .fold(mutableListOf<MutableList<GameVersionEntity>>()) { result, version ->
                val current = result.lastOrNull()
                if (current == null || current.first().abbreviation != version.abbreviation) {
                    result.add(mutableListOf(version))
                } else {
                    current.add(version)
                }
                result
            }
            .map { items ->
                val first = items.first()
                val firstIndex = ordered.indexOf(first)
                val isOld = firstIndex < dxIndex
                val isOriginal = firstIndex < greenIndex && isOld
                val cleanName = first.name
                    .replace(Regex("maimai\\s*", RegexOption.IGNORE_CASE), "")
                    .replace("でらっくす", "", ignoreCase = true)
                    .trim()
                    .ifEmpty { "maimai" }
                VersionPlateGroup(
                    name = cleanName,
                    platePrefix = first.abbreviation,
                    versions = items.map(GameVersionEntity::name),
                    isOldFrame = isOld,
                    hasSho = first.abbreviation != "真" && !isOriginal,
                    includeReMasterByDefault = false,
                )
            }
            .toMutableList()
        val oldVersions = groups.filter(VersionPlateGroup::isOldFrame).flatMap(VersionPlateGroup::versions)
        if (oldVersions.isNotEmpty()) {
            groups.add(
                0,
                VersionPlateGroup("舞代", "舞", oldVersions,
	                isOldFrame = true,
	                hasSho = true,
	                includeReMasterByDefault = true
                ),
            )
        }
        return groups
    }

    fun calculate(
        songs: List<SongEntity>,
        sheets: List<SheetEntity>,
        scores: List<ScoreEntity>,
        versions: List<GameVersionEntity>,
        groupId: String?,
        difficulty: String,
        plateType: PlateType,
        server: String = "jp",
    ): PlateProgressResponse {
        val groups = buildGroups(versions)
        val group = groups.firstOrNull { it.id == groupId } ?: groups.firstOrNull()
        if (group == null) return PlateProgressResponse(groups = groups)
        val resolvedDifficulty = group.supportedDifficulty(difficulty)
        val resolvedPlate = group.supportedPlate(plateType)
        val songsById = songs
            .asSequence()
            .filterNot(SongEntity::isRemoved)
            .filterNot { it.category.contains("utage", true) || it.category.contains("宴") }
            .associateBy(SongEntity::songIdentifier)
        val scoresBySheet = scores.associateBy(ScoreEntity::sheetKey)
        val versionProgress = groups.map {
            VersionProgress(it, it.supportedDifficulty(resolvedDifficulty), it.supportedPlate(resolvedPlate))
        }
        val progressByVersion = versionProgress.flatMap { progress ->
            progress.group.versions.map { it to progress }
        }.groupBy({ it.first }, { it.second })
        val eligibleDifficulties = versionProgress.map { it.difficulty.lowercase(Locale.ROOT) }.toSet()
        val charts = buildList {
            for (sheet in sheets) {
                val song = songsById[sheet.songIdentifier] ?: continue
                if (sheet.difficulty.lowercase(Locale.ROOT) !in eligibleDifficulties ||
                    sheet.type.contains("utage", true) || !ServerChartPolicy.isPlayable(sheet, server)
                ) continue
                val version = ServerChartPolicy.metadata(sheet, server).version?.takeIf(String::isNotBlank)
                    ?: song.version ?: continue
                val memberships = progressByVersion[version] ?: continue
                val score = scoresBySheet[sheet.sheetKey]
                for (progress in memberships) {
                    if (!sheet.difficulty.equals(progress.difficulty, true)) continue
                    val achieved = progress.plate.isAchieved(score)
                    progress.total++
                    if (achieved) progress.completed++
                    if (progress.group == group) add(PlateChartEntry(song, sheet, score, achieved))
                }
            }
        }.sortedWith(compareBy({ it.song.sortOrder }, { it.song.title.lowercase(Locale.ROOT) }))
        val sections = charts
            .groupBy { ServerChartPolicy.metadata(it.sheet, server).displayLevel }
            .map { (level, entries) -> PlateLevelSection(level, entries) }
            .sortedByDescending { parseLevel(it.level) }
        val rankedGroups = versionProgress.sortedByDescending(VersionProgress::completion).map(VersionProgress::group)
        return PlateProgressResponse(rankedGroups, group, resolvedDifficulty, resolvedPlate, sections, chronologicalGroups = groups)
    }

    private class VersionProgress(val group: VersionPlateGroup, val difficulty: String, val plate: PlateType) {
        var total = 0
        var completed = 0
        val completion: Double get() = if (total == 0) 0.0 else completed.toDouble() / total
    }

    private fun parseLevel(level: String): Double = level.replace("+", ".7").toDoubleOrNull() ?: 0.0
}
