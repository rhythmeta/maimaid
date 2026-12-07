package org.rhythmeta.maimaid.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.rhythmeta.maimaid.core.AppContainer
import org.rhythmeta.maimaid.core.data.CatalogSortOption
import org.rhythmeta.maimaid.core.data.CatalogSyncStatus
import org.rhythmeta.maimaid.core.sync.CatalogAssetSyncService
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import org.rhythmeta.maimaid.ui.theme.ColorMode
import org.rhythmeta.maimaid.ui.theme.DefaultAppThemeSettings

class MainViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val mutableInitialCatalogState = MutableStateFlow(InitialCatalogState.Determining)
    val initialCatalogState = mutableInitialCatalogState.asStateFlow()

    val themeSettings = container.appPreferencesRepository.themeSettings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DefaultAppThemeSettings,
    )

    val showScannerBoundingBoxes = container.appPreferencesRepository.showScannerBoundingBoxes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    val thirdPartyScoreSyncEnabled = container.appPreferencesRepository.thirdPartyScoreSyncEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    val catalogSortOption = container.appPreferencesRepository.catalogSortOption.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CatalogSortOption.DefaultOrder,
    )

    val catalogSortAscending = container.appPreferencesRepository.catalogSortAscending.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = true,
    )

    val collectionsSortOption = container.appPreferencesRepository.collectionsSortOption.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CatalogSortOption.DefaultOrder,
    )

    val collectionsSortAscending = container.appPreferencesRepository.collectionsSortAscending.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = true,
    )

    val catalogHideUnavailableSongs = container.appPreferencesRepository.catalogHideUnavailableSongs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    val catalogShowPlayableSongsOnly = container.appPreferencesRepository.catalogShowPlayableSongsOnly.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false,
    )

    private val catalogSummaryState = combine(
        container.catalogRepository.songCount,
        container.catalogRepository.sheetCount,
        container.catalogRepository.featuredSongs,
        container.catalogRepository.syncStatus,
        container.catalogRepository.knownDownloadTotalBytes,
    ) { songCount, sheetCount, featuredSongs, syncStatus, downloadTotalBytes ->
        MainUiState(
            songCount = songCount,
            sheetCount = sheetCount,
            featuredSongs = featuredSongs,
            catalogSyncStatus = syncStatus,
            catalogDownloadTotalBytes = downloadTotalBytes,
        )
    }

    private val catalogState = combine(
        catalogSummaryState,
        container.catalogRepository.songs,
        container.catalogRepository.categories,
        container.communityAliasService.searchableAliases,
    ) { summary, songs, categories, aliases ->
        summary.copy(
            songs = songs,
            songCategories = categories,
            songAliases = aliases,
        )
    }

    private val catalogContentState = combine(
        catalogState,
        container.catalogRepository.sheets,
        container.scoreRepository.observeActiveScores(),
        container.catalogRepository.versions,
    ) { catalogState, sheets, scores, versions ->
        catalogState.copy(
            sheets = sheets,
            scores = scores,
            gameVersions = versions,
        )
    }

    val uiState = combine(
        container.profileRepository.activeProfile.filterNotNull(),
        catalogContentState,
        container.best50Repository.observeBest50(
            b35CountOverride = 35,
            b15CountOverride = 15,
        ),
    ) { activeProfile, catalogState, best50 ->
        catalogState.copy(
            activeProfile = activeProfile,
            isActiveProfileReady = true,
            best50Rating = best50.total.takeIf { best50.profileId == activeProfile.id },
            scores = catalogState.scores.takeIf { it.firstOrNull()?.profileId == activeProfile.id }.orEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState(),
    )

    init {
        viewModelScope.launch {
            container.profileRepository.ensureDefaultProfile()
        }
        viewModelScope.launch {
            if (container.catalogRepository.hasCompletedInitialSync()) {
                mutableInitialCatalogState.value = InitialCatalogState.Ready
                container.catalogRepository.refresh()
            } else {
                mutableInitialCatalogState.value = InitialCatalogState.Required
                // Resolve the whole-download size up front so onboarding can state it before the tap.
                container.catalogRepository.prefetchManifestForDownloadSize()
            }
            startAssetSyncIfNeeded()
        }
        viewModelScope.launch {
            container.backendSessionManager.state
                .map { it.user?.id }
                .distinctUntilChanged()
                .collectLatest { userId ->
                    if (userId == null) {
                        container.communityAliasService.clearMyAliases()
                    } else {
                        runCatching { container.communityAliasService.syncMyAliases() }
                    }
                }
        }
    }

    fun startInitialCatalogSync() {
        if (mutableInitialCatalogState.value != InitialCatalogState.Required) return
        mutableInitialCatalogState.value = InitialCatalogState.Synchronizing
        viewModelScope.launch {
            container.catalogRepository.refresh(force = true)
            if (
                container.catalogRepository.syncStatus.value is CatalogSyncStatus.Ready &&
                container.catalogRepository.hasCompletedInitialSync()
            ) {
                // The catalog is usable as soon as it is imported; covers and preset avatars are
                // warmed in a foreground service and never hold the onboarding gate closed.
                mutableInitialCatalogState.value = InitialCatalogState.Ready
                startAssetSyncIfNeeded()
            } else {
                mutableInitialCatalogState.value = InitialCatalogState.Required
            }
        }
    }

    private suspend fun startAssetSyncIfNeeded() {
        if (!container.catalogRepository.isImageAssetsSyncPending()) return
        // A background start is rejected by the platform on Android 12+; the pending marker keeps the
        // run recoverable on the next foreground launch instead of crashing.
        runCatching { CatalogAssetSyncService.start(container.applicationContext) }
    }

    fun setColorMode(colorMode: ColorMode) {
        viewModelScope.launch {
            container.appPreferencesRepository.setColorMode(colorMode)
        }
    }

    fun setKeyColor(color: Int) {
        viewModelScope.launch {
            container.appPreferencesRepository.setKeyColor(color)
        }
    }

    fun setPaletteStyle(style: PaletteStyle) {
        viewModelScope.launch {
            container.appPreferencesRepository.setPaletteStyle(style)
        }
    }

    fun setColorSpec(spec: ColorSpec.SpecVersion) {
        viewModelScope.launch {
            container.appPreferencesRepository.setColorSpec(spec)
        }
    }

    fun setEnableBlur(enabled: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setEnableBlur(enabled)
        }
    }

    fun setEnableTopBarProgressiveBlur(enabled: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setEnableTopBarProgressiveBlur(enabled)
        }
    }

    fun setEnableFloatingBottomBar(enabled: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setEnableFloatingBottomBar(enabled)
        }
    }

    fun setEnableFloatingBottomBarBlur(enabled: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setEnableFloatingBottomBarBlur(enabled)
        }
    }

    fun setEnablePredictiveBack(enabled: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setEnablePredictiveBack(enabled)
        }
    }

    fun setPageScale(scale: Float) {
        viewModelScope.launch {
            container.appPreferencesRepository.setPageScale(scale)
        }
    }

    fun setWesternFont(font: org.rhythmeta.maimaid.ui.theme.WesternFont) {
        viewModelScope.launch {
            container.appPreferencesRepository.setWesternFont(font)
            container.widgetUpdateCoordinator.requestUpdate()
        }
    }

    fun setCjkFont(font: org.rhythmeta.maimaid.ui.theme.CjkFont) {
        viewModelScope.launch {
            container.appPreferencesRepository.setCjkFont(font)
            container.widgetUpdateCoordinator.requestUpdate()
        }
    }

    fun setShowScannerBoundingBoxes(show: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setShowScannerBoundingBoxes(show)
        }
    }

    fun setThirdPartyScoreSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setThirdPartyScoreSyncEnabled(enabled)
        }
    }

    fun setCollectionsSortOption(option: CatalogSortOption) {
        viewModelScope.launch { container.appPreferencesRepository.setCollectionsSortOption(option) }
    }

    fun setCollectionsSortAscending(ascending: Boolean) {
        viewModelScope.launch { container.appPreferencesRepository.setCollectionsSortAscending(ascending) }
    }

    fun setCatalogSortOption(sortOption: CatalogSortOption) {
        viewModelScope.launch {
            container.appPreferencesRepository.setCatalogSortOption(sortOption)
        }
    }

    fun setCatalogSortAscending(ascending: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setCatalogSortAscending(ascending)
        }
    }

    fun setCatalogHideUnavailableSongs(hide: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setCatalogHideUnavailableSongs(hide)
        }
    }

    fun setCatalogShowPlayableSongsOnly(show: Boolean) {
        viewModelScope.launch {
            container.appPreferencesRepository.setCatalogShowPlayableSongsOnly(show)
        }
    }

    fun setSongFavorite(songIdentifier: String, isFavorite: Boolean) {
        viewModelScope.launch {
            container.catalogRepository.setFavorite(songIdentifier, isFavorite)
        }
    }

    class Factory(
        private val container: AppContainer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(MainViewModel::class.java))
            return MainViewModel(container) as T
        }
    }
}
