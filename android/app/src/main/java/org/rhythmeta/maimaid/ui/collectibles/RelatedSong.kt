package org.rhythmeta.maimaid.ui.collectibles

import org.rhythmeta.maimaid.core.database.Collectible

internal data class RelatedSong(val id: Int?, val title: String, val chartType: String?)

// Group conditions enumerate tracks by chart marker. A slash alone can be part of a title.
private val chartMarker = Regex("""\[(でらっくす|スタンダード)](?:/|$)""")

internal fun Collectible.relatedSongs(): List<RelatedSong> {
    if (songs.isNotEmpty()) return songs.map { RelatedSong(it.id, it.title, null) }
    val source = condition ?: return emptyList()
    var start = 0
    return chartMarker.findAll(source).mapNotNull { marker ->
        val title = source.substring(start, marker.range.first).trim()
        start = marker.range.last + 1
        if (title.isEmpty()) null
        else RelatedSong(null, title, if (marker.groupValues[1] == "でらっくす") "dx" else "std")
    }.distinct().toList()
}
