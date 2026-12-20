package org.rhythmeta.maimaid.widget

import org.rhythmeta.maimaid.core.data.Best50State
import org.rhythmeta.maimaid.core.database.UserProfileEntity

data class WidgetSnapshot(
    val profileId: String? = null,
    val profileName: String? = null,
    val server: String? = null,
    val avatarPath: String? = null,
    val avatarUrl: String? = null,
    val rating: Int? = null,
)

object WidgetSnapshotBuilder {
    // Room emits active profile and Best 50 independently during profile switches.
    fun build(profile: UserProfileEntity?, best50: Best50State): WidgetSnapshot? {
        if (profile == null) return WidgetSnapshot()
        if (profile.id != best50.profileId) return null
        return fromProfile(profile, best50.total.takeIf { best50.b35.isNotEmpty() || best50.b15.isNotEmpty() })
    }

    fun fromProfile(profile: UserProfileEntity, rating: Int?) = WidgetSnapshot(
        profileId = profile.id,
        profileName = profile.name.trim().ifBlank { null },
        server = profile.server,
        avatarPath = profile.avatarPath?.takeIf(String::isNotBlank),
        avatarUrl = profile.avatarUrl?.takeIf(String::isNotBlank),
        rating = rating,
    )
}
