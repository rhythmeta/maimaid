package org.rhythmeta.maimaid.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
enum class RootDestination {
    Home,
    Scanner,
    Catalog,
    Settings,
}

@Serializable
enum class AppDetail {
    BestTable,
    Collectibles,
    CollectibleDetail,
    UnlistedSong,
    RandomSong,
    Recommendations,
    ScoreQuery,
    ConstantTable,
    PlateProgress,
    Dan,
    DanDetail,
    CommunityAliases,
    StaticData,
    Profiles,
    BackendAuth,
    DivingFishImport,
    LxnsImport,
    SgwcmaidImport,
    SdgaImport,
    AstroDxImport,
    OtogameImport,
    OtogameLogin,
    Appearance,
    About,
    Song,
    ChartPreview,
    Collections,
    CollectionDetail,
}
