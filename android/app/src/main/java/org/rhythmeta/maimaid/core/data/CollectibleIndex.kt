package org.rhythmeta.maimaid.core.data

import kotlinx.serialization.Serializable
import org.rhythmeta.maimaid.core.database.Collectible

@Serializable
data class CollectibleIndex(
    val schemaVersion: Int,
    val revision: String,
    val items: List<Collectible>,
) {
    fun validate() {
        require(schemaVersion == 1 && revision.isNotBlank())
        require(items.map { it.kind }.toSet() == kinds)
        val keys = mutableSetOf<Pair<String, Int>>()
        for (item in items) {
            require(item.id > 0 && keys.add(item.kind to item.id))
            require(item.name.isNotEmpty() || item.image != null)
            if (item.kind == "title") require(item.rare in rarities)
            val extension = if (item.kind == "icon") "png" else "webp"
            if (item.image != null) require(item.image == "${item.kind}/${item.id}.$extension")
            if (item.kind in imageKinds) require(item.image != null)
        }
    }

    companion object {
        val kinds = setOf("title", "icon", "plate", "frame", "chara", "partner")
        val rarities = setOf("Normal", "Bronze", "Silver", "Gold", "Rainbow")
        private val imageKinds = setOf("icon", "plate", "partner", "chara")
    }
}
