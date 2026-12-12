package org.rhythmeta.maimaid.core.database

import kotlinx.serialization.Serializable

@Serializable
data class CollectibleTranslation(
    val name: String? = null,
    val description: String? = null,
    val genre: String? = null,
    val condition: String? = null,
)
