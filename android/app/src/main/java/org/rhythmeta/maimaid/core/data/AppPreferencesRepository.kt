package org.rhythmeta.maimaid.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import org.rhythmeta.maimaid.core.backup.IosBackupSettings
import org.rhythmeta.maimaid.ui.theme.CjkFont
import org.rhythmeta.maimaid.ui.theme.WesternFont
import org.rhythmeta.maimaid.ui.theme.AppThemeSettings
import org.rhythmeta.maimaid.ui.theme.ColorMode
import org.rhythmeta.maimaid.ui.theme.DefaultAppThemeSettings
import org.rhythmeta.maimaid.ui.theme.effectiveFor
import org.rhythmeta.maimaid.ui.collectibles.CollectibleQuery

internal val Context.appPreferencesDataStore by preferencesDataStore(
    name = "app_preferences",
    produceMigrations = { listOf(CoverGridPreferencesMigration(it)) },
)

class AppPreferencesRepository(
    context: Context,
    private val dataStore: DataStore<Preferences> = context.appPreferencesDataStore,
) {

    // Legacy keys remain valid so older backups can still be restored.
    private val backupSettingKinds = mapOf(
        "color_mode" to "int",
        "key_color" to "int",
        "color_style" to "string",
        "color_spec" to "string",
        "enable_blur" to "bool",
        "enable_top_bar_progressive_blur" to "bool",
        "enable_floating_bottom_bar" to "bool",
        "enable_floating_bottom_bar_blur" to "bool",
        "enable_predictive_back" to "bool",
        "page_scale" to "int",
        "app_font" to "string",
        "western_font" to "string",
        "cjk_font" to "string",
        "theme_mode" to "string",
        "theme_color_source" to "string",
        "theme_custom_color_argb" to "int",
        "show_scanner_bounding_boxes" to "bool",
        "third_party_score_sync_enabled" to "bool",
        "catalog_sort_option" to "string",
        "catalog_sort_ascending" to "bool",
        "catalog_grid_columns" to "int",
        "collections_sort_option" to "string",
        "collections_sort_ascending" to "bool",
        "collections_grid_columns" to "int",
        "catalog_hide_unavailable_songs" to "bool",
        "catalog_show_playable_songs_only" to "bool",
        "score_query_display_mode" to "string",
        "score_query_grid_columns" to "int",
        "score_query_sort_mode" to "string",
        "score_query_sort_ascending" to "bool",
        "score_query_filter_settings" to "string",
        "score_query_summary_tab" to "int",
        "collectible_query" to "string",
        "best50_constant_mode" to "string",
        "best50_filter_settings" to "string",
        "best50_theoretical" to "bool",
        "constant_table_settings" to "string",
        "plate_progress_group" to "string",
        "plate_progress_difficulty" to "string",
        "plate_progress_type" to "string",
        "plate_progress_sort_by_progress" to "bool",
        "plate_progress_remaining_only" to "bool",
        "chart_audio_offset_ms" to "int",
        "chart_preview_settings" to "string"
    )

    suspend fun exportBackupSettings(): List<org.rhythmeta.backup.proto.BackupProtocol.Setting> =
        dataStore.data.first().asMap().mapNotNull { (key, value) ->
            val kind = backupSettingKinds[key.name] ?: return@mapNotNull null
            org.rhythmeta.backup.proto.BackupProtocol.Setting.newBuilder()
                .setKey(IosBackupSettings.androidPrefix + key.name).setKind(kind).apply {
                    when (kind) {
                        "int" -> integerValue = (value as Int).toLong()
                        "string" -> stringValue = value as String
                        "bool" -> boolValue = value as Boolean
                    }
                }.build()
        }

    suspend fun restoreBackupSettings(settings: List<org.rhythmeta.backup.proto.BackupProtocol.Setting>) {
        val own = IosBackupSettings.importSettings(settings, backupSettingKinds)
        own.forEach { value ->
            val name = value.key.removePrefix(IosBackupSettings.androidPrefix)
            require(backupSettingKinds[name] == value.kind) { "Unsupported personal setting." }
            if (value.kind == "int") require(value.integerValue in Int.MIN_VALUE..Int.MAX_VALUE)
        }
        dataStore.edit { values ->
            for ((name, kind) in backupSettingKinds) when (kind) {
                "int" -> values.remove(intPreferencesKey(name))
                "string" -> values.remove(stringPreferencesKey(name))
                "bool" -> values.remove(booleanPreferencesKey(name))
            }
            for (value in own) {
                val name = value.key.removePrefix(IosBackupSettings.androidPrefix)
                when (value.kind) {
                    "int" -> values[intPreferencesKey(name)] = value.integerValue.toInt()
                    "string" -> values[stringPreferencesKey(name)] = value.stringValue
                    "bool" -> values[booleanPreferencesKey(name)] = value.boolValue
                }
            }
        }
    }

    val themeSettings: Flow<AppThemeSettings> = dataStore.data.map { preferences ->
        val colorMode = ColorMode.fromValue(preferences[ColorModeKey] ?: ColorMode.SYSTEM.value)
        val paletteStyle = preferences[ColorStyleKey]
            // PaletteStyle is no longer an enum, so the stored text is read back through its
            // stable round-trip format and unknown values fall back to the default style.
            ?.let { value -> PaletteStyle.parseOrNull(value) }
            ?: DefaultAppThemeSettings.paletteStyle
        val colorSpec = preferences[ColorSpecKey]
            ?.let { value -> runCatching { ColorSpec.SpecVersion.valueOf(value) }.getOrNull() }
            ?: DefaultAppThemeSettings.colorSpec
        AppThemeSettings(
            colorMode = colorMode,
            keyColor = preferences[KeyColorKey] ?: DefaultAppThemeSettings.keyColor,
            paletteStyle = paletteStyle,
            colorSpec = colorSpec.effectiveFor(paletteStyle),
            enableBlur = preferences[EnableBlurKey] ?: DefaultAppThemeSettings.enableBlur,
            enableTopBarProgressiveBlur = preferences[EnableTopBarProgressiveBlurKey]
                ?: DefaultAppThemeSettings.enableTopBarProgressiveBlur,
            enableFloatingBottomBar = preferences[EnableFloatingBottomBarKey]
                ?: DefaultAppThemeSettings.enableFloatingBottomBar,
            enableFloatingBottomBarBlur = preferences[EnableFloatingBottomBarBlurKey]
                ?: DefaultAppThemeSettings.enableFloatingBottomBarBlur,
            enablePredictiveBack = preferences[EnablePredictiveBackKey]
                ?: DefaultAppThemeSettings.enablePredictiveBack,
            pageScale = ((preferences[PageScaleKey] ?: 100) / 100f).coerceIn(0.8f, 1.1f),
            westernFont = WesternFont.fromValue(preferences[WesternFontKey] ?: legacyFont(preferences[AppFontKey])),
            cjkFont = CjkFont.fromValue(preferences[CjkFontKey]),
        )
    }

    suspend fun setThemeSettings(settings: AppThemeSettings) {
        dataStore.edit { preferences ->
            preferences[ColorModeKey] = settings.colorMode.value
            preferences[KeyColorKey] = settings.keyColor
            preferences[ColorStyleKey] = settings.paletteStyle.toString()
            preferences[ColorSpecKey] = settings.colorSpec.effectiveFor(settings.paletteStyle).name
            preferences[EnableBlurKey] = settings.enableBlur
            preferences[EnableTopBarProgressiveBlurKey] = settings.enableTopBarProgressiveBlur
            preferences[EnableFloatingBottomBarKey] = settings.enableFloatingBottomBar
            preferences[EnableFloatingBottomBarBlurKey] = settings.enableFloatingBottomBarBlur
            preferences[EnablePredictiveBackKey] = settings.enablePredictiveBack
            preferences[PageScaleKey] = (settings.pageScale.coerceIn(0.8f, 1.1f) * 100f).toInt()
            preferences[WesternFontKey] = settings.westernFont.value
            preferences[CjkFontKey] = settings.cjkFont.value
        }
    }

    suspend fun setColorMode(mode: ColorMode) = updateTheme { it.copy(colorMode = mode) }
    suspend fun setKeyColor(color: Int) = updateTheme { it.copy(keyColor = color) }
    suspend fun setPaletteStyle(style: PaletteStyle) = updateTheme { it.copy(paletteStyle = style) }
    suspend fun setColorSpec(spec: ColorSpec.SpecVersion) = updateTheme { it.copy(colorSpec = spec) }
    suspend fun setEnableBlur(enabled: Boolean) = updateTheme { it.copy(enableBlur = enabled) }

    /**
     * The progressive top bar option is only meaningful with the master blur switch on, but the
     * stored value survives that switch so re-enabling blur restores the user's choice.
     */
    suspend fun setEnableTopBarProgressiveBlur(enabled: Boolean) = updateTheme {
        it.copy(enableTopBarProgressiveBlur = enabled)
    }
    suspend fun setEnableFloatingBottomBar(enabled: Boolean) = updateTheme {
        it.copy(
            enableFloatingBottomBar = enabled,
            enableFloatingBottomBarBlur = it.enableFloatingBottomBarBlur && enabled,
        )
    }
    suspend fun setEnableFloatingBottomBarBlur(enabled: Boolean) = updateTheme {
        it.copy(enableFloatingBottomBarBlur = enabled && it.enableFloatingBottomBar)
    }
    suspend fun setEnablePredictiveBack(enabled: Boolean) = updateTheme { it.copy(enablePredictiveBack = enabled) }
    suspend fun setPageScale(scale: Float) = updateTheme { it.copy(pageScale = scale) }

    suspend fun setWesternFont(font: org.rhythmeta.maimaid.ui.theme.WesternFont) =
        updateTheme { it.copy(westernFont = font) }

    suspend fun setCjkFont(font: org.rhythmeta.maimaid.ui.theme.CjkFont) =
        updateTheme { it.copy(cjkFont = font) }

    /** 旧版本的单一字体设置：迁移到西文字体选项。 */
    private fun legacyFont(value: String?): String? = when (value) {
        "sora", "nunito" -> value
        else -> null
    }

    private suspend fun updateTheme(transform: (AppThemeSettings) -> AppThemeSettings) {
        val current = themeSettings.first()
        setThemeSettings(transform(current))
    }

	val showScannerBoundingBoxes: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[ShowScannerBoundingBoxesKey] ?: false
    }

    val thirdPartyScoreSyncEnabled: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[ThirdPartyScoreSyncEnabledKey] ?: false
    }

    val catalogSortOption: Flow<CatalogSortOption> = dataStore.data.map { preferences ->
        preferences[CatalogSortOptionKey]
            ?.let { stored -> CatalogSortOption.entries.firstOrNull { it.name == stored } }
            ?: CatalogSortOption.DefaultOrder
    }

    val catalogSortAscending: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[CatalogSortAscendingKey] ?: true
    }

    val collectionsSortOption: Flow<CatalogSortOption> = dataStore.data.map { preferences ->
        preferences[CollectionsSortOptionKey]
            ?.let { stored -> CatalogSortOption.entries.firstOrNull { it.name == stored } }
            ?: CatalogSortOption.DefaultOrder
    }

    val collectionsSortAscending: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[CollectionsSortAscendingKey] ?: true
    }

    suspend fun setCollectionsSortOption(option: CatalogSortOption) {
        dataStore.edit { it[CollectionsSortOptionKey] = option.name }
    }

    suspend fun setCollectionsSortAscending(ascending: Boolean) {
        dataStore.edit { it[CollectionsSortAscendingKey] = ascending }
    }

    private val preferencesJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Speed / display / audio settings for the chart preview page. */
    val chartPreviewSettings: Flow<org.rhythmeta.maimaid.core.chart.ChartPreviewSettings> =
        dataStore.data.map { preferences ->
            preferences[ChartPreviewSettingsKey]?.let { encoded ->
                runCatching {
                    preferencesJson.decodeFromString<
                        org.rhythmeta.maimaid.core.chart.ChartPreviewSettings,
                        >(encoded)
                }.getOrNull()
            } ?: org.rhythmeta.maimaid.core.chart.ChartPreviewSettings(
                // Migrate the previous standalone music-offset preference.
                musicOffsetMs = preferences[ChartAudioOffsetMsKey] ?: 0,
            )
        }

    suspend fun setChartPreviewSettings(
        settings: org.rhythmeta.maimaid.core.chart.ChartPreviewSettings,
    ) {
        dataStore.edit { preferences ->
            preferences[ChartPreviewSettingsKey] = preferencesJson.encodeToString(settings)
        }
    }

    val catalogHideUnavailableSongs: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[CatalogHideUnavailableSongsKey] ?: false
    }

    val catalogShowPlayableSongsOnly: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[CatalogShowPlayableSongsOnlyKey] ?: false
    }

    val scoreQueryDisplayMode: Flow<ScoreQueryDisplayMode> = dataStore.data.map { preferences ->
        preferences[ScoreQueryDisplayModeKey]
            ?.let { stored -> ScoreQueryDisplayMode.entries.firstOrNull { it.name == stored } }
            ?: ScoreQueryDisplayMode.Grid
    }

    val scoreQuerySortMode: Flow<ScoreQuerySortMode> = dataStore.data.map { preferences ->
        preferences[ScoreQuerySortModeKey]
            ?.let { stored -> ScoreQuerySortMode.entries.firstOrNull { it.name == stored } }
            ?: ScoreQuerySortMode.Rating
    }

    val scoreQuerySortAscending: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[ScoreQuerySortAscendingKey] ?: false
    }

    /** 成绩查询的筛选设置与汇总卡页签：随备份一起走。 */
    val scoreQueryFilterSettings: Flow<ScoreQueryFilterSettings> = dataStore.data.map { preferences ->
        preferences[ScoreQueryFilterSettingsKey]?.let { encoded ->
            runCatching { preferencesJson.decodeFromString<ScoreQueryFilterSettings>(encoded) }.getOrNull()
        } ?: ScoreQueryFilterSettings()
    }

    val scoreQuerySummaryTab: Flow<Int> = dataStore.data.map { preferences ->
        preferences[ScoreQuerySummaryTabKey] ?: 0
    }

    /** Collectible category, search, rarity filter and sort survive navigation and restarts. */
    internal val collectibleQuery: Flow<CollectibleQuery> = dataStore.data.map { preferences ->
        preferences[CollectibleQueryKey]?.let { encoded ->
            runCatching { preferencesJson.decodeFromString<CollectibleQuery>(encoded) }.getOrNull()
        } ?: CollectibleQuery()
    }.distinctUntilChanged()

    val best50ConstantMode: Flow<Best50ConstantMode> = dataStore.data.map { preferences ->
        preferences[Best50ConstantModeKey]
            ?.let { stored -> Best50ConstantMode.entries.firstOrNull { it.name == stored } }
            ?: Best50ConstantMode.Server
    }

    /** Quick filters for the Best 50 table; persisted so they survive navigation and restarts. */
    val best50FilterSettings: Flow<Best50FilterSettings> = dataStore.data.map { preferences ->
        preferences[Best50FilterSettingsKey]?.let { encoded ->
            runCatching { preferencesJson.decodeFromString<Best50FilterSettings>(encoded) }.getOrNull()
        } ?: Best50FilterSettings()
    }

    /** Whether the Best 50 page shows the theoretical maximum list for the selected version. */
    val best50Theoretical: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[Best50TheoreticalKey] ?: false
    }

    /** Constant-table bounds, score display, and filters travel together in backups. */
    val constantTableSettings: Flow<ConstantTableSettings> = dataStore.data.map { preferences ->
        decodeConstantTableSettings(preferences[ConstantTableSettingsKey])
    }

    val plateProgressSelection: Flow<PlateProgressSelection> = dataStore.data.map { preferences ->
        PlateProgressSelection(
            groupId = preferences[PlateProgressGroupKey],
            difficulty = preferences[PlateProgressDifficultyKey]
                ?.takeIf { it in PlateProgressCalculator.difficulties } ?: "master",
            plateType = PlateType.entries.firstOrNull { it.name == preferences[PlateProgressTypeKey] } ?: PlateType.Sho,
        )
    }.distinctUntilChanged()

    val plateProgressSortByProgress: Flow<Boolean> = dataStore.data
        .map { it[PlateProgressSortByProgressKey] ?: true }
        .distinctUntilChanged()

    val plateProgressRemainingOnly: Flow<Boolean> = dataStore.data
        .map { it[PlateProgressRemainingOnlyKey] ?: false }
        .distinctUntilChanged()

    suspend fun setPlateProgressGroup(group: VersionPlateGroup) {
        dataStore.edit {
            it[PlateProgressGroupKey] = group.id
            if (!group.includeReMasterByDefault && it[PlateProgressDifficultyKey] == "remaster") {
                it[PlateProgressDifficultyKey] = "master"
            }
            if (!group.hasSho && (it[PlateProgressTypeKey] ?: PlateType.Sho.name) == PlateType.Sho.name) {
                it[PlateProgressTypeKey] = PlateType.Kiwami.name
            }
        }
    }

    suspend fun setPlateProgressDifficulty(difficulty: String) {
        dataStore.edit { it[PlateProgressDifficultyKey] = difficulty }
    }

    suspend fun setPlateProgressType(plateType: PlateType) {
        dataStore.edit { it[PlateProgressTypeKey] = plateType.name }
    }

    suspend fun setPlateProgressSortByProgress(enabled: Boolean) {
        dataStore.edit { it[PlateProgressSortByProgressKey] = enabled }
    }

    suspend fun setPlateProgressRemainingOnly(remainingOnly: Boolean) {
        dataStore.edit { it[PlateProgressRemainingOnlyKey] = remainingOnly }
    }

    /** Drops the stored version so the calculator falls back to its default group. */
    suspend fun resetPlateProgressFilters() {
        dataStore.edit {
            it.remove(PlateProgressGroupKey)
            it[PlateProgressDifficultyKey] = "master"
            it[PlateProgressTypeKey] = PlateType.Sho.name
            it.remove(PlateProgressSortByProgressKey)
            it[PlateProgressRemainingOnlyKey] = false
        }
    }

    suspend fun setConstantTableSettings(settings: ConstantTableSettings) {
        dataStore.edit { preferences ->
            preferences[ConstantTableSettingsKey] = preferencesJson.encodeToString(settings.normalized())
        }
    }

    suspend fun updateConstantTableSettings(transform: (ConstantTableSettings) -> ConstantTableSettings) {
        dataStore.edit { preferences ->
            val current = decodeConstantTableSettings(preferences[ConstantTableSettingsKey])
            preferences[ConstantTableSettingsKey] = preferencesJson.encodeToString(transform(current).normalized())
        }
    }

    private fun decodeConstantTableSettings(encoded: String?): ConstantTableSettings = encoded?.let {
        runCatching { preferencesJson.decodeFromString<ConstantTableSettings>(it).normalized() }.getOrNull()
    } ?: ConstantTableSettings()

	suspend fun setShowScannerBoundingBoxes(show: Boolean) {
        dataStore.edit { preferences ->
            preferences[ShowScannerBoundingBoxesKey] = show
        }
    }

    suspend fun setThirdPartyScoreSyncEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[ThirdPartyScoreSyncEnabledKey] = enabled
        }
    }

    suspend fun setCatalogSortOption(sortOption: CatalogSortOption) {
        dataStore.edit { preferences ->
            preferences[CatalogSortOptionKey] = sortOption.name
        }
    }

    suspend fun setCatalogSortAscending(ascending: Boolean) {
        dataStore.edit { preferences ->
            preferences[CatalogSortAscendingKey] = ascending
        }
    }

    suspend fun setCatalogHideUnavailableSongs(hide: Boolean) {
        dataStore.edit { preferences ->
            preferences[CatalogHideUnavailableSongsKey] = hide
        }
    }

    suspend fun setCatalogShowPlayableSongsOnly(show: Boolean) {
        dataStore.edit { preferences ->
            preferences[CatalogShowPlayableSongsOnlyKey] = show
        }
    }

    suspend fun setScoreQueryDisplayMode(displayMode: ScoreQueryDisplayMode) {
        dataStore.edit { preferences ->
            preferences[ScoreQueryDisplayModeKey] = displayMode.name
        }
    }

    suspend fun setScoreQuerySortMode(sortMode: ScoreQuerySortMode) {
        dataStore.edit { preferences ->
            preferences[ScoreQuerySortModeKey] = sortMode.name
        }
    }

    suspend fun setScoreQuerySortAscending(ascending: Boolean) {
        dataStore.edit { preferences ->
            preferences[ScoreQuerySortAscendingKey] = ascending
        }
    }

    suspend fun setScoreQueryFilterSettings(settings: ScoreQueryFilterSettings) {
        dataStore.edit { preferences ->
            preferences[ScoreQueryFilterSettingsKey] = preferencesJson.encodeToString(settings)
        }
    }

    suspend fun setScoreQuerySummaryTab(index: Int) {
        dataStore.edit { preferences ->
            preferences[ScoreQuerySummaryTabKey] = index
        }
    }

    internal suspend fun setCollectibleQuery(query: CollectibleQuery) {
        dataStore.edit { preferences ->
            preferences[CollectibleQueryKey] = preferencesJson.encodeToString(query)
        }
    }

    suspend fun setBest50ConstantMode(mode: Best50ConstantMode) {
        dataStore.edit { preferences ->
            preferences[Best50ConstantModeKey] = mode.name
        }
    }

    suspend fun setBest50FilterSettings(settings: Best50FilterSettings) {
        dataStore.edit { preferences ->
            preferences[Best50FilterSettingsKey] = preferencesJson.encodeToString(settings)
        }
    }

    suspend fun setBest50Theoretical(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[Best50TheoreticalKey] = enabled
        }
    }

    private companion object {
        val ColorModeKey = intPreferencesKey("color_mode")
        val KeyColorKey = intPreferencesKey("key_color")
        val ColorStyleKey = stringPreferencesKey("color_style")
        val ColorSpecKey = stringPreferencesKey("color_spec")
        val EnableBlurKey = booleanPreferencesKey("enable_blur")
        val EnableTopBarProgressiveBlurKey = booleanPreferencesKey("enable_top_bar_progressive_blur")
        val EnableFloatingBottomBarKey = booleanPreferencesKey("enable_floating_bottom_bar")
        val EnableFloatingBottomBarBlurKey = booleanPreferencesKey("enable_floating_bottom_bar_blur")
        val EnablePredictiveBackKey = booleanPreferencesKey("enable_predictive_back")
        val PageScaleKey = intPreferencesKey("page_scale")
        val AppFontKey = stringPreferencesKey("app_font")
        val WesternFontKey = stringPreferencesKey("western_font")
        val CjkFontKey = stringPreferencesKey("cjk_font")
        val ShowScannerBoundingBoxesKey = booleanPreferencesKey("show_scanner_bounding_boxes")
        val ThirdPartyScoreSyncEnabledKey = booleanPreferencesKey("third_party_score_sync_enabled")
        val CatalogSortOptionKey = stringPreferencesKey("catalog_sort_option")
        val CatalogSortAscendingKey = booleanPreferencesKey("catalog_sort_ascending")
        val CollectionsSortOptionKey = stringPreferencesKey("collections_sort_option")
        val CollectionsSortAscendingKey = booleanPreferencesKey("collections_sort_ascending")
        val ChartAudioOffsetMsKey = intPreferencesKey("chart_audio_offset_ms")
        val ChartPreviewSettingsKey = stringPreferencesKey("chart_preview_settings")
        val CatalogHideUnavailableSongsKey = booleanPreferencesKey("catalog_hide_unavailable_songs")
        val CatalogShowPlayableSongsOnlyKey = booleanPreferencesKey("catalog_show_playable_songs_only")
        val ScoreQueryDisplayModeKey = stringPreferencesKey("score_query_display_mode")
        val ScoreQuerySortModeKey = stringPreferencesKey("score_query_sort_mode")
        val ScoreQuerySortAscendingKey = booleanPreferencesKey("score_query_sort_ascending")
        val ScoreQueryFilterSettingsKey = stringPreferencesKey("score_query_filter_settings")
        val ScoreQuerySummaryTabKey = intPreferencesKey("score_query_summary_tab")
        val CollectibleQueryKey = stringPreferencesKey("collectible_query")
        val Best50ConstantModeKey = stringPreferencesKey("best50_constant_mode")
        val Best50FilterSettingsKey = stringPreferencesKey("best50_filter_settings")
        val Best50TheoreticalKey = booleanPreferencesKey("best50_theoretical")
        val ConstantTableSettingsKey = stringPreferencesKey("constant_table_settings")
        val PlateProgressGroupKey = stringPreferencesKey("plate_progress_group")
        val PlateProgressDifficultyKey = stringPreferencesKey("plate_progress_difficulty")
        val PlateProgressTypeKey = stringPreferencesKey("plate_progress_type")
        val PlateProgressSortByProgressKey = booleanPreferencesKey("plate_progress_sort_by_progress")
        val PlateProgressRemainingOnlyKey = booleanPreferencesKey("plate_progress_remaining_only")
    }
}
