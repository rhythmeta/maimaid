package org.rhythmeta.maimaid.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data object BestTable : AppRoute

    @Serializable
    data object Collectibles : AppRoute

    @Serializable
    data class CollectibleDetail(val kind: String, val id: Int) : AppRoute

    @Serializable
    data class UnlistedSong(val title: String, val id: Int?) : AppRoute

    @Serializable
    data object RandomSong : AppRoute

    @Serializable
    data object Recommendations : AppRoute

    @Serializable
    data object ScoreQuery : AppRoute

    @Serializable
    data object ConstantTable : AppRoute

    @Serializable
    data object PlateProgress : AppRoute

    @Serializable
    data object Dan : AppRoute

    @Serializable
    data class DanDetail(val categoryId: String?, val title: String?) : AppRoute

    @Serializable
    data object CommunityAliases : AppRoute

    @Serializable
    data object StaticData : AppRoute

    @Serializable
    data object Profiles : AppRoute

    @Serializable
    data object BackendAuth : AppRoute

    @Serializable
    data object DivingFishImport : AppRoute

    @Serializable
    data object LxnsImport : AppRoute

    @Serializable
    data object SgwcmaidImport : AppRoute

    @Serializable
    data object SdgaImport : AppRoute

    @Serializable
    data object AstroDxImport : AppRoute

    @Serializable
    data object OtogameImport : AppRoute

    @Serializable
    data object OtogameLogin : AppRoute

    @Serializable
    data object Appearance : AppRoute

    @Serializable
    data object About : AppRoute

    @Serializable
    data object SongCollections : AppRoute

    @Serializable
    data class CollectionDetail(val collectionId: String) : AppRoute

    @Serializable
    data class Song(val songId: String, val preferredChartType: String? = null) : AppRoute

    /** Full-page chart preview for one sheet of a song. */
    @Serializable
    data class ChartPreview(val songId: String, val sheetKey: String? = null) : AppRoute

    /** Song detail opened from a song cover and presented with its shared-cover transition. */
    @Serializable
    data class CatalogSong(
        val songId: String,
        val transitionId: String,
        val preferredChartType: String? = null,
    ) : AppRoute
}

fun AppDetail.toRoute(
    songId: String? = null,
    danCategoryId: String? = null,
    danCategoryTitle: String? = null,
    collectionId: String? = null,
    chartSheetKey: String? = null,
    collectible: AppRoute.CollectibleDetail? = null,
    unlisted: AppRoute.UnlistedSong? = null,
): AppRoute = when (this) {
    AppDetail.BestTable -> AppRoute.BestTable
    AppDetail.Collectibles -> AppRoute.Collectibles
    AppDetail.CollectibleDetail -> requireNotNull(collectible)
    AppDetail.UnlistedSong -> requireNotNull(unlisted)
    AppDetail.RandomSong -> AppRoute.RandomSong
    AppDetail.Recommendations -> AppRoute.Recommendations
    AppDetail.ScoreQuery -> AppRoute.ScoreQuery
    AppDetail.ConstantTable -> AppRoute.ConstantTable
    AppDetail.PlateProgress -> AppRoute.PlateProgress
    AppDetail.Dan -> AppRoute.Dan
    AppDetail.DanDetail -> AppRoute.DanDetail(danCategoryId, danCategoryTitle)
    AppDetail.CommunityAliases -> AppRoute.CommunityAliases
    AppDetail.StaticData -> AppRoute.StaticData
    AppDetail.Profiles -> AppRoute.Profiles
    AppDetail.BackendAuth -> AppRoute.BackendAuth
    AppDetail.DivingFishImport -> AppRoute.DivingFishImport
    AppDetail.LxnsImport -> AppRoute.LxnsImport
    AppDetail.SgwcmaidImport -> AppRoute.SgwcmaidImport
    AppDetail.SdgaImport -> AppRoute.SdgaImport
    AppDetail.AstroDxImport -> AppRoute.AstroDxImport
    AppDetail.OtogameImport -> AppRoute.OtogameImport
    AppDetail.OtogameLogin -> AppRoute.OtogameLogin
    AppDetail.Appearance -> AppRoute.Appearance
    AppDetail.About -> AppRoute.About
    AppDetail.Song -> AppRoute.Song(songId.orEmpty())
    AppDetail.ChartPreview -> AppRoute.ChartPreview(songId.orEmpty(), chartSheetKey.orEmpty())
    AppDetail.Collections -> AppRoute.SongCollections
    AppDetail.CollectionDetail -> AppRoute.CollectionDetail(collectionId.orEmpty())
}

val AppRoute.appDetail: AppDetail?
    get() = when (this) {
        AppRoute.Home -> null
        AppRoute.BestTable -> AppDetail.BestTable
        AppRoute.Collectibles -> AppDetail.Collectibles
        is AppRoute.CollectibleDetail -> AppDetail.CollectibleDetail
        is AppRoute.UnlistedSong -> AppDetail.UnlistedSong
        AppRoute.RandomSong -> AppDetail.RandomSong
        AppRoute.Recommendations -> AppDetail.Recommendations
        AppRoute.ScoreQuery -> AppDetail.ScoreQuery
        AppRoute.ConstantTable -> AppDetail.ConstantTable
        AppRoute.PlateProgress -> AppDetail.PlateProgress
        AppRoute.Dan -> AppDetail.Dan
        is AppRoute.DanDetail -> AppDetail.DanDetail
        AppRoute.CommunityAliases -> AppDetail.CommunityAliases
        AppRoute.StaticData -> AppDetail.StaticData
        AppRoute.Profiles -> AppDetail.Profiles
        AppRoute.BackendAuth -> AppDetail.BackendAuth
        AppRoute.DivingFishImport -> AppDetail.DivingFishImport
        AppRoute.LxnsImport -> AppDetail.LxnsImport
        AppRoute.SgwcmaidImport -> AppDetail.SgwcmaidImport
        AppRoute.SdgaImport -> AppDetail.SdgaImport
        AppRoute.AstroDxImport -> AppDetail.AstroDxImport
        AppRoute.OtogameImport -> AppDetail.OtogameImport
        AppRoute.OtogameLogin -> AppDetail.OtogameLogin
        AppRoute.Appearance -> AppDetail.Appearance
        AppRoute.About -> AppDetail.About
        AppRoute.SongCollections -> AppDetail.Collections
        is AppRoute.CollectionDetail -> AppDetail.CollectionDetail
        is AppRoute.Song, is AppRoute.CatalogSong -> AppDetail.Song
        is AppRoute.ChartPreview -> AppDetail.ChartPreview
    }

val AppRoute.chartSheetKey: String?
    get() = (this as? AppRoute.ChartPreview)?.sheetKey

val AppRoute.songId: String?
    get() = when (this) {
        is AppRoute.Song -> songId
        is AppRoute.CatalogSong -> songId
        else -> null
    }

val AppRoute.danCategoryId: String?
    get() = (this as? AppRoute.DanDetail)?.categoryId

val AppRoute.danCategoryTitle: String?
    get() = (this as? AppRoute.DanDetail)?.title

val AppRoute.collectionId: String?
    get() = (this as? AppRoute.CollectionDetail)?.collectionId
