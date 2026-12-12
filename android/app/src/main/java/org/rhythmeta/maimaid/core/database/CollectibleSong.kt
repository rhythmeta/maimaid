package org.rhythmeta.maimaid.core.database

import kotlinx.serialization.Serializable

@Serializable
data class CollectibleSong(val id: Int, val title: String)
