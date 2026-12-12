package org.rhythmeta.maimaid.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "collectibles", primaryKeys = ["kind", "id"])
data class Collectible(
    val kind: String,
    val id: Int,
    val name: String,
    val rare: String? = null,
    val image: String? = null,
    val condition: String? = null,
    val genre: String? = null,
    val description: String? = null,
    @ColumnInfo(defaultValue = "'{}'")
    val translations: Map<String, CollectibleTranslation> = emptyMap(),
    val songs: List<CollectibleSong> = emptyList(),
)
