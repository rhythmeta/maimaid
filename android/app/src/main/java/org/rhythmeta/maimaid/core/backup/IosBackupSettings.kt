package org.rhythmeta.maimaid.core.backup

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.rhythmeta.backup.proto.BackupProtocol.Setting

/** iOS v1 snapshots wrap native preferences in binary plists before protobuf encoding. */
internal object IosBackupSettings {
    private const val iosPrefix = "ios.maimaid."
    const val androidPrefix = "android.maimaid."
    private const val legacyFitted = "ios.maimaid.useFitDiff"
    private const val constantMode = "android.maimaid.best50_constant_mode"

    private val preferences = mapOf(
        "songs.sortOption" to "catalog_sort_option",
        "songs.sortAscending" to "catalog_sort_ascending",
        "songs.gridColumns" to "catalog_grid_columns",
        "filter.hideDeletedSongs" to "catalog_hide_unavailable_songs",
        "filter.showOnlyPlayableSongs" to "catalog_show_playable_songs_only",
        "collections.sortOption" to "collections_sort_option",
        "collections.sortAscending" to "collections_sort_ascending",
        "collections.gridColumns" to "collections_grid_columns",
        "scoreQuery.displayMode" to "score_query_display_mode",
        "scoreQuery.gridColumns" to "score_query_grid_columns",
        "scoreQuery.sortMode" to "score_query_sort_mode",
        "scoreQuery.sortAscending" to "score_query_sort_ascending",
        "scoreQuery.filterSettings" to "score_query_filter_settings",
        "scoreQuery.summaryTab" to "score_query_summary_tab",
        "best50.constantMode" to "best50_constant_mode",
        "best50.filters" to "best50_filter_settings",
        "best50.theoretical" to "best50_theoretical",
        "constantTable.settings" to "constant_table_settings",
        "plateProgress.group" to "plate_progress_group",
        "plateProgress.difficulty" to "plate_progress_difficulty",
        "plateProgress.type" to "plate_progress_type",
        "plateProgress.sortByProgress" to "plate_progress_sort_by_progress",
        "plateProgress.remainingOnly" to "plate_progress_remaining_only",
    )
    private val catalogOrder = mapOf(
        "sort.default" to "DefaultOrder", "sort.versionDate" to "VersionAndDate", "sort.difficulty" to "Difficulty",
    )
    private val enumValues = mapOf(
        "songs.sortOption" to catalogOrder,
        "collections.sortOption" to catalogOrder,
        "scoreQuery.displayMode" to mapOf("grid" to "Grid", "list" to "List"),
        "scoreQuery.sortMode" to mapOf("rating" to "Rating", "achievement" to "Achievement", "level" to "Level"),
        "best50.constantMode" to mapOf("server" to "Server", "fitted" to "Fitted", "version" to "Version"),
        "plateProgress.type" to mapOf("极牌" to "Kiwami", "将牌" to "Sho", "神牌" to "Shin", "舞舞牌" to "Maimai"),
    )
    private val filterKeys = mapOf(
        "selectedDXStars" to "selectedDxStars", "selectedFC" to "selectedFc", "selectedFS" to "selectedFs",
    )

    fun isPortable(setting: Setting): Boolean = setting.key == legacyFitted ||
        (setting.key.startsWith(iosPrefix) && setting.key.removePrefix(iosPrefix) in preferences)

    fun importSettings(settings: List<Setting>, kinds: Map<String, String>): List<Setting> {
        val local = settings.filter { it.key.startsWith(androidPrefix) }
        val imported = settings.asSequence()
            .filter { it.key.startsWith(iosPrefix) }
            .mapNotNull { item -> runCatching { convert(item, kinds) }.getOrNull() }
            .associateByTo(mutableMapOf()) { it.key }
        val fitted = settings.firstOrNull { it.key == legacyFitted && it.kind == "bytes" }
        val currentMode = imported[constantMode]?.stringValue ?: "Server"
        if (fitted != null && currentMode == "Server" &&
            runCatching { IosPreferencePlist(fitted.bytesValue).bool() }.getOrDefault(false)
        ) {
            imported[constantMode] = Setting.newBuilder().setKey(constantMode).setKind("string").setStringValue("Fitted").build()
        }
        // Legacy backups can contain both a local setting and a copy carried over from iOS.
        local.forEach { imported[it.key] = it }
        return imported.values.toList()
    }

    private fun convert(item: Setting, kinds: Map<String, String>): Setting? {
        val iosKey = item.key.removePrefix(iosPrefix)
        val localKey = preferences[iosKey] ?: return null
        val kind = kinds.getValue(localKey)
        require(item.kind == "bytes")
        val plist = IosPreferencePlist(item.bytesValue)
        val value = Setting.newBuilder().setKey(androidPrefix + localKey).setKind(kind)
        when (kind) {
            "int" -> value.integerValue = plist.int().also { require(it in Int.MIN_VALUE..Int.MAX_VALUE) }
            "bool" -> value.boolValue = plist.bool()
            "string" -> value.stringValue = when (iosKey) {
                "scoreQuery.filterSettings", "best50.filters" -> {
                    val fields = Json.parseToJsonElement(plist.data()) as? JsonObject ?: return null
                    JsonObject(fields.mapKeys { (key, _) -> filterKeys[key] ?: key }).toString()
                }
                "constantTable.settings" -> plist.data()
                "plateProgress.group", "plateProgress.difficulty" -> plist.string()
                else -> enumValues.getValue(iosKey)[plist.string()] ?: return null
            }
        }
        return value.build()
    }
}
