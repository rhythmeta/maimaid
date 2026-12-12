package org.rhythmeta.maimaid.core.database

import androidx.room.TypeConverter
import kotlinx.serialization.json.Json

object DatabaseConverters {
    @TypeConverter
    fun encodeTranslations(value: Map<String, CollectibleTranslation>): String = Json.encodeToString(value)

    @TypeConverter
    fun decodeTranslations(value: String): Map<String, CollectibleTranslation> = Json.decodeFromString(value)

    @TypeConverter
    fun encodeSongs(value: List<CollectibleSong>): String = Json.encodeToString(value)

    @TypeConverter
    fun decodeSongs(value: String): List<CollectibleSong> = Json.decodeFromString(value)

    @TypeConverter
    fun encodeStringDoubleMap(value: Map<String, Double>?): String? =
        value?.let { Json.encodeToString(it) }

    @TypeConverter
    fun decodeStringDoubleMap(value: String?): Map<String, Double>? =
        value?.let { Json.decodeFromString(it) }
}
