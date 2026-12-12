package org.rhythmeta.maimaid.ui.collectibles

import java.text.Normalizer
import org.rhythmeta.maimaid.core.database.SheetEntity
import org.rhythmeta.maimaid.core.database.SongEntity

internal fun songTitleKey(title: String): String =
    Normalizer.normalize(title, Normalizer.Form.NFKC).lowercase().filterNot(Char::isWhitespace)

internal class SongLookup(songs: List<SongEntity>, sheets: List<SheetEntity>) {
    private val byTitle = songs.groupBy { songTitleKey(it.title) }
    private val byIdentifier = songs.associateBy { it.songIdentifier }
    private val byProvider = sheets.filter { it.providerSongId > 0 }.groupBy { it.providerSongId }
    val bySong = sheets.groupBy { it.songIdentifier }

    fun resolve(ref: RelatedSong): Pair<SongEntity, String?>? {
        val key = songTitleKey(ref.title)
        val candidates = if (key.isEmpty()) emptyList() else byTitle[key].orEmpty()
        val exact = candidates.filter { it.title == ref.title }
        val named = exact.ifEmpty { candidates }
        val matchingSheets = byProvider[ref.id].orEmpty()
        val identified = matchingSheets.mapNotNull { byIdentifier[it.songIdentifier] }.distinct()
        val song = named.singleOrNull()
            ?: named.intersect(identified.toSet()).singleOrNull()
            ?: named.singleOrNull { candidate ->
                bySong[candidate.songIdentifier].orEmpty().any { it.type == ref.chartType }
            }
            ?: identified.singleOrNull()?.takeIf { named.isEmpty() }
            ?: return null
        val type = matchingSheets.firstOrNull { it.songIdentifier == song.songIdentifier }?.type
            ?: ref.chartType
        return song to type
    }
}
