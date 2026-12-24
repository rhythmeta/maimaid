package org.rhythmeta.maimaid.ui.collectibles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.rhythmeta.maimaid.core.data.CollectibleIndex
import org.rhythmeta.maimaid.core.database.Collectible
import org.rhythmeta.maimaid.ui.navigation.AppDetail
import org.rhythmeta.maimaid.ui.navigation.AppRoute
import org.rhythmeta.maimaid.ui.navigation.appDetail
import org.rhythmeta.maimaid.ui.navigation.toRoute

class CollectibleQueryTest {
    private val sample = listOf(
        Collectible("title", 101, "ＭＡＩ", rare = "Gold"),
        Collectible("title", 1, "mai", rare = "Silver"),
        Collectible("icon", 1, "", image = "icon/1.png"),
        Collectible("plate", 1, "plate", image = "plate/1.webp"),
        Collectible("frame", 1, "missing"),
        Collectible("partner", 1, "partner", image = "partner/1.webp"),
        Collectible("chara", 101, "でらっくま", image = "chara/101.webp"),
    )
    private val index = CollectibleIndex(1, "test", sample)

    @Test
    fun searchNormalizesWidthAndCombinesWithRarity() {
        assertEquals(sample.take(1), CollectibleQuery("title", " mai ", "Gold").filter(sample))
        assertEquals(sample.takeLast(1), CollectibleQuery("chara", "っく", "Gold").filter(sample))
        assertEquals(emptyList<Collectible>(), CollectibleQuery("title", "mai", "Rainbow").filter(sample))
    }

    @Test
    fun blankNameIsSearchableBySpaceAndPlaceholder() {
        val items = sample + Collectible("title", 258147, "　", rare = "Gold")
        for (query in listOf(" ", "　", "空白称号", "blank")) {
            assertEquals(listOf(258147), CollectibleQuery("title", query).filter(items).map { it.id })
        }
    }

    @Test
    fun whitespaceTitleUsesItsCatalogName() {
        val title = Collectible("title", 258147, "　", rare = "Gold")
        assertEquals("　", title.displayName("未命名"))
        assertEquals("未命名", Collectible("icon", 1, "　").displayName("未命名"))
    }

    @Test
    fun exactIdIsFirstAndIdsAreScopedToCategory() {
        assertEquals(listOf(1, 101), CollectibleQuery("title", "1").filter(sample).map { it.id })
        assertEquals(listOf(sample[2]), CollectibleQuery("icon", "000001").filter(sample))
    }

    @Test
    fun sortUsesNumericIdsAndNormalizedNamesInBothDirections() {
        val items = listOf(
            Collectible("icon", 2, "Ｚoo"),
            Collectible("icon", 10, "apple"),
            Collectible("icon", 8, "APPLE"),
            Collectible("icon", 4, ""),
        )
        val query = CollectibleQuery(kind = "icon")
        fun ids(q: CollectibleQuery) = q.filter(items).map { it.id }
        assertEquals(listOf(10, 8, 4, 2), ids(query))
        assertEquals(listOf(2, 4, 8, 10), ids(query.copy(ascending = true)))
        val names = query.copy(sort = CollectibleSort.Name)
        assertEquals(listOf(2, 10, 8, 4), ids(names))
        assertEquals(listOf(8, 10, 2, 4), ids(names.copy(ascending = true)))
        assertEquals(listOf(10, 8), ids(names.copy(text = "app")))
    }

    @Test
    fun validatesBeforeReplacingLocalCatalog() {
        index.validate()
        index.copy(items = sample + Collectible("title", 258147, "　", rare = "Gold")).validate()
        for (invalid in listOf(
            index.copy(schemaVersion = 2),
            index.copy(items = sample.dropLast(1)),
            index.copy(items = sample + sample.last()),
            index.copy(items = sample + Collectible("title", 22, "invalid")),
            index.copy(items = sample + Collectible("icon", 12, "wrong", image = "../12.png")),
        )) {
            assertThrows(IllegalArgumentException::class.java) { invalid.validate() }
        }
    }

    @Test
    fun groupedSongsUseExplicitChartMarkersAndPreserveSlashes() {
        val item = sample.first().copy(condition = "A/B[でらっくす]/HERA[スタンダード]/MASTER/ALL PERFECT")
        assertEquals(
            listOf(RelatedSong(null, "A/B", "dx"), RelatedSong(null, "HERA", "std")),
            item.relatedSongs(),
        )
        assertEquals(emptyList<RelatedSong>(), item.copy(condition = "MASTER/ALL PERFECT").relatedSongs())
        val route = AppRoute.CollectibleDetail(item.kind, item.id)
        assertEquals(route, route.appDetail?.toRoute(collectible = route))
    }

    @Test
    fun searchIsSeparateFromSongCollections() {
        assertEquals(AppRoute.Collectibles, AppDetail.Collectibles.toRoute())
        assertEquals(AppDetail.Collectibles, AppRoute.Collectibles.appDetail)
        assertEquals(AppDetail.Collections, AppRoute.SongCollections.appDetail)
    }
}
