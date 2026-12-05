package org.rhythmeta.maimaid.core.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.rhythmeta.backup.proto.BackupProtocol as Proto
import org.rhythmeta.maimaid.core.database.ScoreEntity

class BackupScoreMappingTest {
    private val profileId = "00000000-0000-0000-0000-000000000001"

    @Test
    fun `play count survives a manual backup round trip`() {
        val score = ScoreEntity(
            profileId = profileId,
            sheetKey = "song-dx-master",
            achievement = 100.5,
            rank = "SSS+",
            dxScore = 900,
            fc = "ap",
            fs = null,
            achievedAt = 1_700_000_000_000,
            playCount = 7,
        )
        val snapshot = Proto.Snapshot.newBuilder()
            .setMagic("RHYTHMETA_BACKUP").setFormatVersion(1).setGame("maimaid")
            .addProfiles(profile())
            .addScores(backupScore(score))
            .build()

        val decoded = BackupCodec.decode(BackupCodec.encode(snapshot))

        assertEquals(7, decoded.scoresList.single().playCount)
        assertEquals(score, scoreEntity(decoded.scoresList.single()))
    }

    @Test
    fun `a score without a play count is exported as absent and restored as null`() {
        val score = ScoreEntity(
            profileId = profileId,
            sheetKey = "song-dx-master",
            achievement = 99.0,
            rank = "SS",
            dxScore = 100,
            fc = null,
            fs = null,
            achievedAt = 1,
        )

        assertEquals(0, backupScore(score).playCount)
        assertNull(scoreEntity(backupScore(score)).playCount)
    }

    private fun profile() = Proto.Profile.newBuilder()
        .setId(profileId).setName("Player").setServer("cn").setActive(true).setCreatedAt(1)
        .build()
}
