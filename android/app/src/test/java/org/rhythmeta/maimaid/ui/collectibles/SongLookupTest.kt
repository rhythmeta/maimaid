package org.rhythmeta.maimaid.ui.collectibles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.rhythmeta.maimaid.core.database.SongEntity

class SongLookupTest {
    private val song = SongEntity(
        songIdentifier = "local", category = "", title = "ホントノ", artist = "",
        imageName = "", version = null, releaseDate = null, sortOrder = 0, bpm = null,
        isNew = false, isLocked = false, comment = null,
    )

    @Test
    fun resolvesByNameEvenWithoutProviderIdInCatalog() {
        val index = SongLookup(listOf(song), emptyList())
        assertEquals(song, index.resolve(RelatedSong(12090, " ﾎﾝﾄﾉ ", null))?.first)
        assertEquals(songTitleKey("What's Up?"), songTitleKey("ＷＨＡＴ'Ｓ　ＵＰ？"))
    }

    @Test
    fun exactNameWinsBeforeRemovingSpaces() {
        val other = song.copy(songIdentifier = "other", title = "ホン トノ")
        val index = SongLookup(listOf(song, other), emptyList())
        assertEquals(song, index.resolve(RelatedSong(null, song.title, null))?.first)
        assertNull(index.resolve(RelatedSong(null, "ﾎﾝﾄﾉ", null)))
        assertNull(index.resolve(RelatedSong(null, "ホント", null)))
    }
}
