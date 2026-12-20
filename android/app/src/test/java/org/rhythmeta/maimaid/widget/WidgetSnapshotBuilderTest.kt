package org.rhythmeta.maimaid.widget

import org.junit.Assert.assertEquals
import org.junit.Test
import org.rhythmeta.maimaid.core.data.Best50State
import org.rhythmeta.maimaid.core.database.UserProfileEntity
import org.rhythmeta.maimaid.core.data.RatingUtils

class WidgetSnapshotBuilderTest {
    @Test
    fun usesStandardBest50InsteadOfImportedRating() {
        val profile = UserProfileEntity(
            id = "profile-1",
            name = "Player",
            server = "jp",
            isActive = true,
            createdAt = 1L,
            playerRating = 1_200,
        )
        val old = score("Old", 700)
        val recent = score("Recent", 900, difficulty = "MASTER")
        val highest = score("Highest", 1_500)
        val fourth = score("Fourth", 100)
        val state = Best50State(
            b35 = listOf(old, highest, fourth),
            b15 = listOf(recent),
            total = 3_200,
            isEmpty = false,
            profileId = profile.id,
        )

        val snapshot = checkNotNull(WidgetSnapshotBuilder.build(profile, state))
        assertEquals("profile-1", snapshot.profileId)
        assertEquals(3_200, snapshot.rating)
        assertEquals(null, WidgetSnapshotBuilder.build(profile.copy(id = "other"), state))
        assertEquals(WidgetSnapshot(), WidgetSnapshotBuilder.build(null, state))
    }

    @Test
    fun keepsProfileWithoutScoresAndRemovesBlankAvatarAndName() {
        val profile = UserProfileEntity(
            "id", "  ", "cn", avatarPath = " ", avatarUrl = "", isActive = true, createdAt = 1L,
        )
        val state = Best50State(profileId = profile.id)
        assertEquals(WidgetSnapshot(profileId = "id", server = "cn"), WidgetSnapshotBuilder.build(profile, state))
        val edited = profile.copy(name = " New ", avatarPath = "/avatar.png")
        val snapshot = checkNotNull(WidgetSnapshotBuilder.build(edited, state))
        assertEquals("New", snapshot.profileName)
        assertEquals("/avatar.png", snapshot.avatarPath)
        assertEquals(null, snapshot.rating)
    }

    private fun score(
        title: String,
        rating: Int,
        difficulty: String = "EXPERT",
    ) = RatingUtils.Entry(
        sheetKey = title,
        songIdentifier = title,
        songId = 1,
        title = title,
        imageName = "",
        achievement = 100.0,
        rating = rating,
        level = 13.0,
        difficulty = difficulty,
        type = "standard",
        dxScore = 0,
        maxDxScore = 0,
        fc = null,
        fs = null,
        isNew = false,
    )
}
