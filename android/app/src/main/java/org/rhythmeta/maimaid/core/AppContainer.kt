package org.rhythmeta.maimaid.core

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.json.Json
import org.rhythmeta.maimaid.BuildConfig
import org.rhythmeta.maimaid.R
import org.rhythmeta.maimaid.core.data.AppPreferencesRepository
import org.rhythmeta.maimaid.core.data.BackendSessionManager
import org.rhythmeta.maimaid.core.data.BackendTokenStore
import org.rhythmeta.maimaid.core.data.Best50Repository
import org.rhythmeta.maimaid.core.data.CatalogRepository
import org.rhythmeta.maimaid.core.data.ChimeCredentialStore
import org.rhythmeta.maimaid.core.data.ChimeGetUserDataClient
import org.rhythmeta.maimaid.core.data.CatalogSyncStateStore
import org.rhythmeta.maimaid.core.data.ChartFitStore
import org.rhythmeta.maimaid.core.data.CoverImageStore
import org.rhythmeta.maimaid.core.data.ConstantTableRepository
import org.rhythmeta.maimaid.core.data.CollectibleImageStore
import org.rhythmeta.maimaid.core.data.CommunityAliasService
import org.rhythmeta.maimaid.core.data.CollectionSharingService
import org.rhythmeta.maimaid.core.data.DanRepository
import org.rhythmeta.maimaid.core.data.DanStore
import org.rhythmeta.maimaid.core.data.PlateProgressRepository
import org.rhythmeta.maimaid.core.data.OtogameImportService
import org.rhythmeta.maimaid.core.data.OtogameSessionStore
import org.rhythmeta.maimaid.core.data.PresetAvatarRepository
import org.rhythmeta.maimaid.core.data.PresetAvatarImageStore
import org.rhythmeta.maimaid.core.data.ProfileAvatarStore
import org.rhythmeta.maimaid.core.data.ProfileCredentialStore
import org.rhythmeta.maimaid.core.data.ProfileRepository
import org.rhythmeta.maimaid.core.data.RecommendationRepository
import org.rhythmeta.maimaid.core.data.ScoreRepository
import org.rhythmeta.maimaid.core.data.ScoreQueryRepository
import org.rhythmeta.maimaid.core.data.ScoreSyncService
import org.rhythmeta.maimaid.core.data.SgwcmaidBindingStore
import org.rhythmeta.maimaid.core.data.SgwcmaidKeychipCatalogLoader
import org.rhythmeta.maimaid.core.data.SgwcmaidKeychipStore
import org.rhythmeta.maimaid.core.data.SongCollectionRepository
import org.rhythmeta.maimaid.core.database.MaimaidDatabase
import org.rhythmeta.maimaid.core.ml.OnnxSessionFactory
import org.rhythmeta.maimaid.core.ml.RemoteModelStore
import org.rhythmeta.maimaid.core.network.BackendApiClient
import org.rhythmeta.maimaid.core.network.StaticBundleClient
import org.rhythmeta.maimaid.core.sync.CatalogAssetSyncService
import org.rhythmeta.maimaid.core.sync.CatalogAssetSyncer
import org.rhythmeta.maimaid.widget.WidgetUpdateCoordinator

class AppContainer(context: Context) {
    val applicationContext: Context = context.applicationContext
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    val database: MaimaidDatabase = Room.databaseBuilder(
        applicationContext,
        MaimaidDatabase::class.java,
        "maimaid.db",
    ).addMigrations(
        MaimaidDatabase.Migration1To2,
        MaimaidDatabase.Migration2To3,
        MaimaidDatabase.Migration3To4,
        MaimaidDatabase.Migration4To5,
        MaimaidDatabase.Migration5To6,
        MaimaidDatabase.Migration6To7,
        MaimaidDatabase.Migration7To8,
        MaimaidDatabase.Migration8To9,
        MaimaidDatabase.Migration9To10,
        MaimaidDatabase.Migration10To11,
        MaimaidDatabase.Migration11To12,
        MaimaidDatabase.Migration12To13,
    )
        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .build()

    val widgetUpdateCoordinator = WidgetUpdateCoordinator(applicationContext)

    val appPreferencesRepository = AppPreferencesRepository(applicationContext)
    private val applicationScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate,
    )
    val appUpdateRepository = org.rhythmeta.maimaid.core.update.AppUpdateRepository(
        remote = org.rhythmeta.maimaid.core.update.AppUpdateClient(BuildConfig.UPDATE_URL, json),
        store = org.rhythmeta.maimaid.core.update.AppUpdateStateStore(applicationContext, json),
        downloader = org.rhythmeta.maimaid.core.update.AndroidAppUpdateDownloader(applicationContext),
        verifier = org.rhythmeta.maimaid.core.update.AndroidAppUpdateVerifier(applicationContext),
        scope = applicationScope,
        updateUrl = BuildConfig.UPDATE_URL,
        packageName = applicationContext.packageName,
        installedCode = BuildConfig.VERSION_CODE.toLong(),
        installedSha = BuildConfig.GIT_SHA,
        supportedAbis = android.os.Build.SUPPORTED_ABIS.toList(),
        sdk = android.os.Build.VERSION.SDK_INT,
        installedIsDebug = BuildConfig.DEBUG,
    )
    val remoteModelStore by lazy {
        RemoteModelStore(
            context = applicationContext,
            baseUrl = BuildConfig.MODEL_ASSETS_URL,
            json = json,
        )
    }
    val onnxSessionFactory by lazy { OnnxSessionFactory(remoteModelStore) }
    val coverImageStore = CoverImageStore(applicationContext)
    val collectibleImageStore = CollectibleImageStore(applicationContext)
    val collectibleImageStoreFetcherFactory = CollectibleImageStore.Factory(collectibleImageStore)
    val presetAvatarImageStore = PresetAvatarImageStore(applicationContext)
    /** Static bundle and optional chart preview asset client. */
    val staticBundleClient = StaticBundleClient(BuildConfig.STATIC_ASSETS_URL, json)
    private val catalogSyncStateStore = CatalogSyncStateStore(applicationContext)
    val profileAvatarStore = ProfileAvatarStore(applicationContext)
    val profileCredentialStore = ProfileCredentialStore(applicationContext)
    val chimeCredentialStore by lazy { ChimeCredentialStore(applicationContext) }
    internal val sgwcmaidKeychipStore by lazy { SgwcmaidKeychipStore(applicationContext) }
    private val sgwcmaidBindingStore = SgwcmaidBindingStore(applicationContext, json)
    internal val sgwcmaidKeychipCatalog by lazy { SgwcmaidKeychipCatalogLoader.load(applicationContext) }
    private val chartFitStore = ChartFitStore(applicationContext, json)
    val backendApiClient = BackendApiClient(BuildConfig.BACKEND_URL, json)
    val backendSessionManager = BackendSessionManager(
        authBaseUrl = BuildConfig.BACKEND_AUTH_URL,
        apiClient = backendApiClient,
        tokenStore = BackendTokenStore(applicationContext, json),
    )
    val cloudBackupService = org.rhythmeta.maimaid.core.backup.CloudBackupService(
        applicationContext, database, appPreferencesRepository, profileAvatarStore, backendSessionManager,
        sgwcmaidBindingStore,
    )
    init {
        // Finish or roll back interrupted replacement before exposing repositories to UI.
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { cloudBackupService.recover() }
    }

    val thirdPartyImportService by lazy {
        org.rhythmeta.maimaid.core.data.ThirdPartyImportService(
            database, profileCredentialStore, json,
            ChimeGetUserDataClient(json, chimeCredentialStore, sgwcmaidKeychipCatalog, sgwcmaidKeychipStore),
            sgwcmaidBindingStore,
        )
    }

    /**
     * International-server import. The places catalog is injected at build time; without
     * it the service still reports its configuration state so the screen can explain why
     * the feature is unavailable.
     */
    /** Reads the public exit address so the import screen can show it. */
    val egressIpService by lazy { org.rhythmeta.maimaid.core.data.EgressIpService(json) }

    val sdgaImportService by lazy {
        org.rhythmeta.maimaid.core.data.SdgaImportService(
            config = org.rhythmeta.maimaid.core.data.SdgaBuildConfig.load(applicationContext),
            catalog = org.rhythmeta.maimaid.core.data.SdgaPlacesCatalogLoader.load(applicationContext),
            store = org.rhythmeta.maimaid.core.data.SdgaPlaceStore(applicationContext),
            importer = thirdPartyImportService,
            credentialStore = org.rhythmeta.maimaid.core.data.SdgaCredentialStore(applicationContext, json),
            json = json,
        )
    }

    val communityAliasService = CommunityAliasService(
        apiClient = backendApiClient,
        sessionManager = backendSessionManager,
        catalogDao = database.catalogDao(),
        json = json,
    )

    val profileRepository = ProfileRepository(
        profileDao = database.profileDao(),
        defaultProfileName = applicationContext.getString(R.string.default_profile_name),
        onProfileChanged = widgetUpdateCoordinator::requestUpdate,
    )

    val collectibleRepository = org.rhythmeta.maimaid.core.data.CollectibleRepository(
        database.collectibleDao(), staticBundleClient,
    )
    val presetAvatarRepository = PresetAvatarRepository(
        client = staticBundleClient,
        database = database,
        avatarDao = database.presetAvatarDao(),
        imageStore = presetAvatarImageStore,
        collectibles = collectibleImageStore,
    )

    val scoreRepository = ScoreRepository(
        database = database,
        profileRepository = profileRepository,
    )
    val songCollectionRepository = SongCollectionRepository(database.songCollectionDao())
    val collectionSharingService = CollectionSharingService()

    val catalogRepository = CatalogRepository(
        database = database,
        client = staticBundleClient,
        syncStateStore = catalogSyncStateStore,
        collectibleRepository = collectibleRepository,
        chartFitStore = chartFitStore,
        danStore = DanStore(applicationContext, json),
    )

    suspend fun startAssetSyncIfNeeded() {
        if (!catalogRepository.isImageAssetsSyncPending()) return
        // A background start is rejected by the platform on Android 12+; the pending marker keeps the
        // run recoverable on the next foreground launch instead of crashing.
        runCatching { CatalogAssetSyncService.start(applicationContext) }
    }

    val catalogAssetSyncer = CatalogAssetSyncer(
        database = database,
        client = staticBundleClient,
        coverImageStore = coverImageStore,
        syncStateStore = catalogSyncStateStore,
    )

    val best50Repository = Best50Repository(
        database = database,
        profileRepository = profileRepository,
        catalogRepository = catalogRepository,
    )

    // The home screen and the widget observer use the same profile-scoped standard rating.
    val standardBest50 = best50Repository.observeBest50(b35CountOverride = 35, b15CountOverride = 15)
        .stateIn(applicationScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)
        .filterNotNull()

    val recommendationRepository = RecommendationRepository(
        catalogRepository = catalogRepository,
        scoreRepository = scoreRepository,
        profileRepository = profileRepository,
    )

    val scoreQueryRepository = ScoreQueryRepository(
        catalogRepository = catalogRepository,
        scoreRepository = scoreRepository,
        communityAliasService = communityAliasService,
        profileRepository = profileRepository,
    )

    val constantTableRepository = ConstantTableRepository(
        catalogRepository = catalogRepository,
        scoreRepository = scoreRepository,
        profileRepository = profileRepository,
    )

    val plateProgressRepository = PlateProgressRepository(
        catalogRepository = catalogRepository,
        scoreRepository = scoreRepository,
        profileRepository = profileRepository,
    )

    val danRepository = DanRepository(
        catalogRepository = catalogRepository,
        scoreRepository = scoreRepository,
    )

    val scoreSyncService by lazy {
        ScoreSyncService(
            database = database,
            preferences = appPreferencesRepository,
            credentials = profileCredentialStore,
            backendSessionManager = backendSessionManager,
            thirdPartyImportService = thirdPartyImportService,
            json = json,
        )
    }

    val otogameSessionStore by lazy { OtogameSessionStore() }

    val otogameImportService by lazy {
        OtogameImportService(
            database = database,
            json = json,
        )
    }

}
