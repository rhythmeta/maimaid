package org.rhythmeta.maimaid.core.data

import java.io.File

/** Both profile cards and widgets must resolve a selected preset through the same caches. */
internal fun resolveProfileAvatar(
    path: String?,
    url: String?,
    presetFile: (Int) -> File?,
    collectibleFile: (String) -> File?,
): Any? {
    path?.takeIf(String::isNotBlank)?.let(::File)?.takeIf(File::isFile)?.let { return it }
    val source = url?.takeIf(String::isNotBlank) ?: return null
    val id = PresetAvatarUrl.iconId(source) ?: return source
    val currentUrl = PresetAvatarUrl.forIcon(id)
    return presetFile(id) ?: collectibleFile(currentUrl) ?: currentUrl
}
